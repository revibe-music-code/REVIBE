/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import com.dd3boh.outertune.control.ControlModels.NotificationPage
import com.dd3boh.outertune.control.ControlModels.Release
import com.dd3boh.outertune.control.ControlModels.ReleaseList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** The four public ReVibe Control endpoints. No API key and no administrative credential exists here. */
@Singleton
class ControlApi internal constructor(
    private val client: OkHttpClient,
    private val baseUrl: String,
) {
    @Inject constructor() : this(defaultClient(), BASE_URL)

    sealed interface ControlResult<out T> {
        data class Ok<T>(val value: T) : ControlResult<T>
        data class Err(val reason: String) : ControlResult<Nothing>
    }

    private data class Answer(val status: Int, val body: String?)

    /** 404 is a normal answer here: no release has been published. */
    suspend fun latest(): ControlResult<Release?> = when (val answer = get(LATEST)) {
        is ControlResult.Err -> ControlResult.Err(answer.reason)
        is ControlResult.Ok -> when {
            answer.value.status == 404 -> ControlResult.Ok(null)
            answer.value.status in 200..299 -> ControlResult.Ok(ControlModels.parseLatest(answer.value.body))
            else -> ControlResult.Err("HTTP ${answer.value.status}")
        }
    }

    suspend fun releases(): ControlResult<ReleaseList> = when (val answer = get(RELEASES)) {
        is ControlResult.Err -> ControlResult.Err(answer.reason)
        is ControlResult.Ok -> if (answer.value.status in 200..299) {
            ControlResult.Ok(ControlModels.parseReleases(answer.value.body))
        } else {
            ControlResult.Err("HTTP ${answer.value.status}")
        }
    }

    suspend fun notifications(): ControlResult<NotificationPage> = when (val answer = get(NOTIFICATIONS)) {
        is ControlResult.Err -> ControlResult.Err(answer.reason)
        is ControlResult.Ok -> if (answer.value.status in 200..299) {
            ControlResult.Ok(ControlModels.parseNotifications(answer.value.body))
        } else {
            ControlResult.Err("HTTP ${answer.value.status}")
        }
    }

    /** The only write the app makes: its own FCM registration token and its own app version. */
    suspend fun registerDevice(token: String, appVersion: String): ControlResult<Unit> = withContext(Dispatchers.IO) {
        if (token.isBlank() || appVersion.isBlank()) return@withContext ControlResult.Err("missing fields")
        try {
            val request = Request.Builder()
                .url(baseUrl + DEVICES)
                .post(deviceBody(token, appVersion).toRequestBody(JSON))
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code in 200..299) ControlResult.Ok(Unit) else ControlResult.Err("HTTP ${response.code}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ControlResult.Err(e.javaClass.simpleName)
        }
    }

    private suspend fun get(path: String): ControlResult<Answer> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(baseUrl + path).header("Accept", JSON.toString()).get().build()
            client.newCall(request).execute().use { response ->
                ControlResult.Ok(Answer(response.code, response.body?.string()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ControlResult.Err(e.javaClass.simpleName)
        }
    }

    companion object {
        const val BASE_URL = "https://revibe-control.base44.app"
        private const val LATEST = "/api/android/releases/latest"
        private const val RELEASES = "/api/android/releases"
        private const val NOTIFICATIONS = "/api/android/notifications"
        private const val DEVICES = "/api/android/devices"
        private val JSON = "application/json".toMediaType()

        /** A call timeout as well as connect/read timeouts: a stalled write must not hang sync. */
        internal fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(40, TimeUnit.SECONDS)
            .build()

        /** Kept pure so the exact wire shape can be pinned by a unit test. */
        fun deviceBody(token: String, appVersion: String): String = buildJsonObject {
            put("token", token.trim())
            put("app_version", appVersion.trim())
        }.toString()
    }
}
