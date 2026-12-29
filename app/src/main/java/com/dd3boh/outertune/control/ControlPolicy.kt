/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import com.dd3boh.outertune.control.ControlModels.Notification

/**
 * Pure rules shared by the FCM service, the sync worker, the repository and the notifier.
 *
 * Keeping them free of Android and network dependencies is what lets the message tests run on the
 * JVM: the same decision a device makes is the decision asserted here.
 */
object ControlPolicy {
    const val MAX_HISTORY = 100
    private const val MAX_TITLE = 256
    private const val MAX_TEXT = 4096
    private const val MAX_ID = 128

    /**
     * Every key ReVibe Control writes. Account deletion removes all of them; keeping this list
     * beside the rules makes it testable instead of relying on a half-forgotten preference name.
     */
    val CONTROL_STORED_KEYS = listOf(
        "revibe_control_notifications",
        "revibe_control_releases",
        "revibe_control_latest",
        "revibe_control_device_token",
        "revibe_control_registered_version",
        "revibe_control_enabled",
    )

    /** Android 13 (API 33) is the first version with a runtime notification permission. */
    fun requiresRuntimePermission(sdkInt: Int): Boolean = sdkInt >= 33

    /**
     * Trims and strips control characters from text the server or FCM supplied, then caps its size.
     * A blank or invalid value is dropped rather than shown as an empty notification.
     */
    fun clean(value: String?, limit: Int): String? {
        val trimmed = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val printable = trimmed.filter { it >= ' ' || it == '\t' || it == '\n' }.trim()
        if (printable.isEmpty()) return null
        return printable.take(limit).trim().takeIf { it.isNotEmpty() }
    }

    fun cleanTitle(value: String?): String? = clean(value, MAX_TITLE)
    fun cleanText(value: String?): String? = clean(value, MAX_TEXT)
    fun cleanId(value: String?): String? = clean(value, MAX_ID)

    /**
     * A token is only sent when the person opted in and something actually changed. This is used by
     * the FCM callback and by the worker, so disabling ReVibe Control stops new registrations on
     * both paths.
     */
    fun shouldRegisterToken(
        enabled: Boolean,
        currentToken: String?,
        currentVersion: String?,
        newToken: String?,
        appVersion: String,
    ): Boolean {
        if (!enabled) return false
        val token = newToken?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        if (currentToken == token && currentVersion == appVersion) return false
        return true
    }

    /**
     * The server may send an `id` while the FCM payload omits it. Comparing only the local key then
     * lets the same message appear twice, so identity also accepts an equal server id or an equal
     * content signature (title/message/time/category).
     */
    fun isSameMessage(a: Notification, b: Notification): Boolean {
        if (a.localKey == b.localKey) return true
        if (a.id != null && a.id == b.id) return true
        if (a.id != null && a.id == b.localKey) return true
        if (b.id != null && b.id == a.localKey) return true
        return contentKey(a) == contentKey(b)
    }

    private fun contentKey(item: Notification): String = listOf(
        item.title,
        item.message,
        item.publishedAt,
        item.category,
    ).joinToString("\u0001")

    /** Newest first, no duplicates, bounded history. */
    fun addNotification(
        existing: List<Notification>,
        incoming: Notification,
        max: Int = MAX_HISTORY,
    ): List<Notification> {
        val kept = existing.filterNot { isSameMessage(it, incoming) }
        return (listOf(incoming) + kept).take(max.coerceAtLeast(1))
    }

    /**
     * A stable, distinct notification id per message. The notifier posts with a tag as well, so this
     * can never replace an unrelated notification that happens to use the same integer.
     */
    fun notificationId(localKey: String): Int = localKey.hashCode() and 0x7fffffff
}
