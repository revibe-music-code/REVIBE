/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** The device registration is the app's only write. Its wire shape must stay exactly as documented. */
class ControlApiTest {
    private val baseUrl = "https://control.invalid"

    private fun api(interceptor: Interceptor): ControlApi = ControlApi(
        OkHttpClient.Builder().addInterceptor(interceptor).build(),
        baseUrl,
    )

    private fun fakeResponse(code: Int, body: String = "{}"): Response = Response.Builder()
        .request(Request.Builder().url("$baseUrl/api/android/notifications").build())
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("test response")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()

    @Test
    fun `the device body carries only the token and the app version`() {
        assertEquals(
            """{"token":"fcm-token","app_version":"2.5.0"}""",
            ControlApi.deviceBody("fcm-token", "2.5.0"),
        )
    }

    @Test
    fun `the device body trims its fields and invents no credential`() {
        val body = ControlApi.deviceBody("  fcm-token  ", "  2.5.0  ")
        assertEquals("""{"token":"fcm-token","app_version":"2.5.0"}""", body)
        listOf("api_key", "apiKey", "ANDROID_API_KEY", "secret", "password", "admin").forEach { forbidden ->
            assertFalse("$forbidden leaked into $body", body.contains(forbidden, ignoreCase = true))
        }
    }

    @Test
    fun `the public base url is the Control backend`() {
        assertEquals("https://revibe-control.base44.app", ControlApi.BASE_URL)
    }

    @Test
    fun `a successful read is parsed into an inbox page`() = runBlocking {
        val result = api(Interceptor { fakeResponse(200, """{"count":1,"notifications":[{"title":"Hi"}]}""") })
            .notifications()
        assertTrue(result is ControlApi.ControlResult.Ok)
        assertEquals(1, (result as ControlApi.ControlResult.Ok).value.notifications.size)
    }

    @Test
    fun `an http error is reported and never thrown`() = runBlocking {
        val result = api(Interceptor { fakeResponse(500, """{"error":"boom"}""") }).notifications()
        assertTrue(result is ControlApi.ControlResult.Err)
        assertEquals("HTTP 500", (result as ControlApi.ControlResult.Err).reason)
        val registration = api(Interceptor { fakeResponse(503) }).registerDevice("token", "0.12.12")
        assertTrue(registration is ControlApi.ControlResult.Err)
        assertEquals("HTTP 503", (registration as ControlApi.ControlResult.Err).reason)
    }

    @Test
    fun `a connection failure is reported and never crashes the caller`() = runBlocking {
        val result = api(Interceptor { throw IOException("offline") }).notifications()
        assertTrue(result is ControlApi.ControlResult.Err)
        assertEquals("IOException", (result as ControlApi.ControlResult.Err).reason)
        val registration = api(Interceptor { throw IOException("offline") }).registerDevice("token", "0.12.12")
        assertTrue(registration is ControlApi.ControlResult.Err)
    }

    @Test
    fun `a 404 latest release is the normal no release answer`() = runBlocking {
        val result = api(Interceptor { fakeResponse(404, """{"release":null}""") }).latest()
        assertTrue(result is ControlApi.ControlResult.Ok)
        assertEquals(null, (result as ControlApi.ControlResult.Ok).value)
    }
}
