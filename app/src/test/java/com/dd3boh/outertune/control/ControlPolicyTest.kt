/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import com.dd3boh.outertune.control.ControlModels.Notification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure rules behind FCM reception, token registration, deduplication and Android compatibility. */
class ControlPolicyTest {
    private val time = "2026-11-18T19:00:00.000Z"

    private fun item(
        id: String? = null,
        title: String = "Manual",
        message: String? = "Read the notes",
        category: String? = "info",
        publishedAt: String? = time,
    ): Notification = Notification(
        id = id,
        title = title,
        message = message,
        category = category,
        publishedAt = publishedAt,
        localKey = id ?: listOfNotNull(publishedAt, title, message).joinToString("\u0000"),
    )

    @Test
    fun `account deletion clears every stored ReVibe Control key`() {
        assertEquals(
            setOf(
                "revibe_control_notifications",
                "revibe_control_releases",
                "revibe_control_latest",
                "revibe_control_device_token",
                "revibe_control_registered_version",
                "revibe_control_enabled",
            ),
            ControlPolicy.CONTROL_STORED_KEYS.toSet(),
        )
        assertEquals(ControlPolicy.CONTROL_STORED_KEYS.size, ControlPolicy.CONTROL_STORED_KEYS.distinct().size)
    }

    @Test
    fun `a valid data message is accepted`() {
        val item = ControlModels.parsePush(
            mapOf("title" to "Welcome", "message" to "Hello", "category" to "announcements"),
        )!!
        assertEquals("Welcome", item.title)
        assertEquals("Hello", item.message)
        assertEquals("announcements", item.category)
    }

    @Test
    fun `a message with missing optional fields is still usable`() {
        val item = ControlModels.parsePush(mapOf("title" to "Only a title"))!!
        assertEquals("Only a title", item.title)
        assertNull(item.message)
        assertNull(item.publishedAt)
        assertNull(item.id)
    }

    @Test
    fun `invalid content is rejected or cleaned rather than shown raw`() {
        assertNull(ControlModels.parsePush(mapOf("title" to "   ", "message" to "nothing")))
        assertNull(ControlModels.parsePush(mapOf("title" to "\u0000\u0001", "message" to "control only")))
        val cleaned = ControlModels.parsePush(
            mapOf("title" to "\u0000Welcome\u0001", "message" to "Line one\u0002Line two"),
        )!!
        assertEquals("Welcome", cleaned.title)
        assertEquals("Line oneLine two", cleaned.message)
        val longTitle = ControlModels.parsePush(mapOf("title" to "x".repeat(500)))!!
        assertEquals(256, longTitle.title.length)
    }

    @Test
    fun `a display only FCM payload is not dropped and data keys win`() {
        val fromDisplay = ControlModels.fcmData(emptyMap(), "  Display title  ", "  Display body  ")
        assertEquals("Display title", fromDisplay["title"])
        assertEquals("Display body", fromDisplay["message"])
        assertNotNull(ControlModels.parsePush(fromDisplay))
        val mixed = ControlModels.fcmData(
            mapOf("title" to "Data title", "message" to null),
            "Display title",
            "Display body",
        )
        assertEquals("Data title", mixed["title"])
        assertEquals("Display body", mixed["message"])
    }

    @Test
    fun `the token is registered only on opt in and on a real change`() {
        assertTrue(ControlPolicy.shouldRegisterToken(true, null, null, "token-1", "0.12.12"))
        assertTrue(ControlPolicy.shouldRegisterToken(true, "token-1", "0.12.11", "token-1", "0.12.12"))
        assertTrue(ControlPolicy.shouldRegisterToken(true, "token-1", "0.12.12", "token-2", "0.12.12"))
        assertFalse(ControlPolicy.shouldRegisterToken(true, "token-1", "0.12.12", "token-1", "0.12.12"))
        assertFalse(ControlPolicy.shouldRegisterToken(true, "token-1", "0.12.12", "  ", "0.12.12"))
    }

    @Test
    fun `a blank token and disabled notifications both stop registration`() {
        assertFalse(ControlPolicy.shouldRegisterToken(true, null, null, null, "0.12.12"))
        assertFalse(ControlPolicy.shouldRegisterToken(false, null, null, "token-1", "0.12.12"))
        assertFalse(ControlPolicy.shouldRegisterToken(false, "old", "old", "new", "new"))
    }

    @Test
    fun `the same message from FCM and from the server is a duplicate`() {
        val pushed = item() // no id, key derived from publishedAt/title/message
        val fromServer = item(id = "srv_1") // same content, server id wins as local key
        assertTrue(ControlPolicy.isSameMessage(pushed, fromServer))
        assertEquals("srv_1", fromServer.localKey)
        assertNotEquals(pushed.localKey, fromServer.localKey)
    }

    @Test
    fun `history is newest first without duplicates and stays bounded`() {
        val first = item(title = "First")
        val second = item(title = "Second")
        val history = ControlPolicy.addNotification(
            ControlPolicy.addNotification(emptyList(), first),
            second,
        )
        assertEquals(listOf("Second", "First"), history.map { it.title })
        val duplicate = ControlPolicy.addNotification(history, item(title = "Second"))
        assertEquals(2, duplicate.size)
        assertEquals("Second", duplicate.first().title)
        val many = (1..ControlPolicy.MAX_HISTORY + 5).fold(emptyList<Notification>()) { acc, i ->
            ControlPolicy.addNotification(acc, item(title = "Msg $i"))
        }
        assertEquals(ControlPolicy.MAX_HISTORY, many.size)
        assertEquals("Msg ${ControlPolicy.MAX_HISTORY + 5}", many.first().title)
    }

    @Test
    fun `the inbox survives a cache write and read`() {
        val history = listOf(item(id = "srv_1"), item(title = "Local push"))
        val cached = ControlModels.encodeHistory(history)
        val restored = ControlModels.parseHistory(cached)
        assertEquals(history.map { it.localKey }, restored.map { it.localKey })
        assertEquals(history.map { it.title }, restored.map { it.title })
        assertTrue(ControlModels.parseHistory(null).isEmpty())
    }

    @Test
    fun `the runtime permission is only required on Android 13 and above`() {
        assertFalse(ControlPolicy.requiresRuntimePermission(24))
        assertFalse(ControlPolicy.requiresRuntimePermission(32))
        assertTrue(ControlPolicy.requiresRuntimePermission(33))
        assertTrue(ControlPolicy.requiresRuntimePermission(34))
        assertTrue(ControlPolicy.requiresRuntimePermission(36))
    }

    @Test
    fun `each message gets a positive distinct notification id`() {
        val first = ControlPolicy.notificationId("a")
        val second = ControlPolicy.notificationId("b")
        assertTrue(first > 0)
        assertTrue(second > 0)
        assertNotEquals(first, second)
    }
}
