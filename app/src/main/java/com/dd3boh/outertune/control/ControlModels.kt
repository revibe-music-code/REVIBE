/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Models and parsers for ReVibe Control's public Android endpoints.
 *
 * The backend is the source of truth for every value here. Only fields that actually exist in its
 * responses are represented; anything else (read state, invented links, extra flags) is local and
 * kept out of these models. Parsers are deliberately defensive: a missing or malformed field is
 * ignored, never replaced with a fabricated value.
 *
 * Endpoints:
 *  - GET /api/android/releases/latest  -> 200 { "release": {...} } | 404 { "release": null }
 *  - GET /api/android/releases         -> 200 { "count": n, "releases": [...] }
 *  - GET /api/android/notifications    -> 200 { "count": n, "has_more": bool, "server_time": "...",
 *                                              "notifications": [...] }
 */
object ControlModels {
    private val json = Json { ignoreUnknownKeys = true }
    private val sha256Hex = Regex("^[0-9a-fA-F]{64}$")

    /** A release as published by ReVibe Control. Nullable values are fields the backend may omit. */
    data class Release(
        val id: String?,
        val versionName: String,
        val versionCode: Long?,
        val releaseNotes: String?,
        val isMandatory: Boolean,
        val publishedAt: String?,
        val sha256: String?,
        val downloadUrl: String?,
        val downloadExpiresIn: Long?,
    ) {
        /** True only when a well-formed digest was supplied. Installation must be blocked otherwise. */
        val hasUsableDigest: Boolean get() = sha256?.let(sha256Hex::matches) == true

        /** Normalized for byte-for-byte comparison with the downloaded file. */
        val normalizedDigest: String? get() = sha256?.lowercase()?.takeIf(sha256Hex::matches)
    }

    data class ReleaseList(
        val releases: List<Release>,
        val count: Int?,
    )

    data class Notification(
        val id: String?,
        val title: String,
        val message: String?,
        val category: String?,
        val publishedAt: String?,
        /**
         * Local cache key only. Derived from the response when the backend has no id; it is never
         * sent back and never presented as a server field.
         */
        val localKey: String,
    )

    data class NotificationPage(
        val notifications: List<Notification>,
        val hasMore: Boolean,
        val serverTime: String?,
        val count: Int?,
    )

    /** `latest`: 404 with {"release":null} is a normal "no published release" answer. */
    fun parseLatest(body: String?): Release? {
        val root = asObject(body) ?: return null
        val release = root.fieldObject("release") ?: return null
        return parseRelease(release)
    }

    fun parseReleases(body: String?): ReleaseList {
        val root = asObject(body) ?: return ReleaseList(emptyList(), null)
        return ReleaseList(root.asObjectArray("releases").mapNotNull(::parseRelease), root.int("count"))
    }

    /** An FCM data message carries the same field names as the notifications endpoint. */
    fun parsePush(data: Map<String, String>): Notification? =
        parseNotification(JsonObject(data.filterValues { it.isNotBlank() }.mapValues { JsonPrimitive(it.value) }))

    /**
     * FCM may deliver a data message, a display notification, or both. Data keys win; the display
     * title/body only fill what is missing, so a notification-only push is not dropped.
     */
    fun fcmData(
        data: Map<String, String?>,
        notificationTitle: String?,
        notificationBody: String?,
    ): Map<String, String> {
        val merged = data.filterValues { !it.isNullOrBlank() }
            .mapValues { (_, value) -> value!!.trim() }
            .toMutableMap()
        if (merged["title"].isNullOrBlank() && !notificationTitle.isNullOrBlank()) {
            merged["title"] = notificationTitle.trim()
        }
        if (merged["message"].isNullOrBlank() && !notificationBody.isNullOrBlank()) {
            merged["message"] = notificationBody.trim()
        }
        return merged
    }

    /** The inbox cache is a JSON array of the same notifications, with their local keys kept. */
    fun encodeHistory(items: List<Notification>): String = buildJsonArray {
        items.forEach { item ->
            add(buildJsonObject {
                item.id?.let { put("id", it) }
                put("title", item.title)
                item.message?.let { put("message", it) }
                item.category?.let { put("category", it) }
                item.publishedAt?.let { put("published_at", it) }
                put("local_key", item.localKey)
            })
        }
    }.toString()

    fun parseHistory(cached: String?): List<Notification> =
        parseNotifications("""{"notifications":$cached}""").notifications

    fun parseNotifications(body: String?): NotificationPage {
        val root = asObject(body) ?: return NotificationPage(emptyList(), false, null, null)
        val notifications = root.asObjectArray("notifications").mapNotNull(::parseNotification)
        return NotificationPage(
            notifications = notifications,
            hasMore = root.bool("has_more"),
            serverTime = root.str("server_time"),
            count = root.int("count"),
        )
    }

    private fun asObject(body: String?): JsonObject? =
        body?.takeIf { it.isNotBlank() }?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() }

    private fun parseRelease(obj: JsonObject): Release? {
        val versionName = obj.str("version_name") ?: return null
        val versionCode = obj.long("version_code") ?: obj.str("version_code")?.toLongOrNull()
        return Release(
            id = obj.str("id"),
            versionName = versionName,
            versionCode = versionCode,
            releaseNotes = obj.str("release_notes"),
            isMandatory = obj.bool("is_mandatory"),
            publishedAt = obj.str("published_at"),
            sha256 = obj.str("sha256")?.lowercase(),
            downloadUrl = obj.str("download_url"),
            downloadExpiresIn = obj.long("download_expires_in"),
        )
    }

    private fun parseNotification(obj: JsonObject): Notification? {
        val title = ControlPolicy.cleanTitle(obj.str("title")) ?: return null
        val message = ControlPolicy.cleanText(obj.str("message"))
        val publishedAt = ControlPolicy.cleanId(obj.str("published_at"))
        val id = ControlPolicy.cleanId(obj.str("id"))
        val category = ControlPolicy.clean(obj.str("category"), 128)
        // local_key is written by our own cache, never by ReVibe Control. Accepting it here lets a
        // cached push keep the key it was stored with.
        // local_key is an opaque key written by our own cache. Its derived form uses NUL
        // separators, so it must be read back byte for byte rather than run through text cleaning.
        val key = obj.str("local_key")
            ?: id
            ?: listOfNotNull(publishedAt, title, message).joinToString("\u0000")
        return Notification(
            id = id,
            title = title,
            message = message,
            category = category,
            publishedAt = publishedAt,
            localKey = key,
        )
    }

    private fun JsonObject.fieldObject(key: String): JsonObject? =
        this[key]?.takeIf { it !is JsonNull }?.let { runCatching { it.jsonObject }.getOrNull() }

    private fun JsonObject.primitive(key: String): JsonPrimitive? = this[key] as? JsonPrimitive

    private fun JsonObject.str(key: String): String? =
        primitive(key)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.bool(key: String): Boolean =
        primitive(key)?.booleanOrNull ?: false

    private fun JsonObject.int(key: String): Int? =
        primitive(key)?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() }

    private fun JsonObject.long(key: String): Long? =
        primitive(key)?.let { it.longOrNull ?: it.contentOrNull?.toLongOrNull() }

    private fun JsonObject.asObjectArray(key: String): List<JsonObject> {
        val element = this[key] ?: return emptyList()
        val array = element as? JsonArray ?: return emptyList()
        return array.mapNotNull { it as? JsonObject }
    }
}
