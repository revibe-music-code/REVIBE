/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The parsers must accept exactly what ReVibe Control answers, and invent nothing. */
class ControlModelsTest {
    private val digest = "a".repeat(64)

    @Test
    fun `a published release is read field by field`() {
        val body = """{"release":{
            "id":"rel_1",
            "version_name":"2.5.0",
            "version_code":105,
            "release_notes":"First official build",
            "is_mandatory":true,
            "published_at":"2026-11-18T19:00:00.000Z",
            "sha256":"${digest.uppercase()}",
            "download_url":"https://revibe-control.base44.app/api/android/releases/file.apk",
            "download_expires_in":3600,
            "unknown_from_the_future":"ignored"
        }}"""
        val release = ControlModels.parseLatest(body)!!
        assertEquals("rel_1", release.id)
        assertEquals("2.5.0", release.versionName)
        assertEquals(105L, release.versionCode)
        assertEquals("First official build", release.releaseNotes)
        assertTrue(release.isMandatory)
        assertEquals("2026-11-18T19:00:00.000Z", release.publishedAt)
        assertEquals("https://revibe-control.base44.app/api/android/releases/file.apk", release.downloadUrl)
        assertEquals(3600L, release.downloadExpiresIn)
        assertTrue(release.hasUsableDigest)
        assertEquals(digest, release.normalizedDigest)
    }

    @Test
    fun `a 404 empty release is not a release`() {
        assertNull(ControlModels.parseLatest("""{"release":null}"""))
        assertNull(ControlModels.parseLatest(""))
        assertNull(ControlModels.parseLatest("not json"))
    }

    @Test
    fun `an unusable digest blocks installation`() {
        val short = ControlModels.parseLatest("""{"release":{"version_name":"2.5.0","sha256":"abc"}}""")!!
        assertFalse(short.hasUsableDigest)
        assertNull(short.normalizedDigest)
        val missing = ControlModels.parseLatest("""{"release":{"version_name":"2.5.0"}}""")!!
        assertFalse(missing.hasUsableDigest)
        assertNull(missing.downloadUrl)
        assertFalse(missing.isMandatory)
    }

    @Test
    fun `a release without a version name is not shown`() {
        assertNull(ControlModels.parseLatest("""{"release":{"version_code":105}}"""))
        assertNull(ControlModels.parseLatest("""{"release":{"version_name":"   "}}"""))
    }

    @Test
    fun `the live empty history stays empty`() {
        val page = ControlModels.parseReleases("""{"count":0,"releases":[]}""")
        assertTrue(page.releases.isEmpty())
        assertEquals(0, page.count)
    }

    @Test
    fun `version code may arrive as a string and unknown fields are ignored`() {
        val page = ControlModels.parseReleases(
            """{"count":1,"releases":[{"version_name":"2.4.0","version_code":"104","sha256":"$digest"}]}""",
        )
        assertEquals(1, page.releases.size)
        assertEquals(104L, page.releases.single().versionCode)
    }

    @Test
    fun `the live empty inbox stays empty`() {
        val page = ControlModels.parseNotifications(
            """{"count":0,"has_more":false,"server_time":"2026-11-18T19:55:36.588Z","notifications":[]}""",
        )
        assertTrue(page.notifications.isEmpty())
        assertFalse(page.hasMore)
        assertEquals("2026-11-18T19:55:36.588Z", page.serverTime)
        assertEquals(0, page.count)
    }

    @Test
    fun `notifications use only real fields and derive a local key without an id`() {
        val page = ControlModels.parseNotifications(
            """{"count":1,"has_more":true,"notifications":[{
                "title":"Manual","message":"Read the notes","category":"info",
                "published_at":"2026-11-18T19:00:00.000Z","read":true,"url":"https://example.invalid"
            }]}""",
        )
        val item = page.notifications.single()
        assertTrue(page.hasMore)
        assertNull(item.id)
        assertEquals("Manual", item.title)
        assertEquals("Read the notes", item.message)
        assertEquals("info", item.category)
        assertEquals("2026-11-18T19:00:00.000Z", item.publishedAt)
        assertEquals("2026-11-18T19:00:00.000Z\u0000Manual\u0000Read the notes", item.localKey)
    }

    @Test
    fun `a notification without a title is skipped`() {
        val page = ControlModels.parseNotifications(
            """{"notifications":[{"message":"no title"},{"id":"n2","message":"only a message"}]}""",
        )
        assertTrue(page.notifications.isEmpty())
    }

    @Test
    fun `the server id wins as the local key when present`() {
        val page = ControlModels.parseNotifications(
            """{"notifications":[{"id":"n9","title":"Hello","message":"World"}]}""",
        )
        assertEquals("n9", page.notifications.single().localKey)
    }

    @Test
    fun `an FCM data message uses the published fields only`() {
        val item = ControlModels.parsePush(
            mapOf(
                "title" to "Manual",
                "message" to "Read the notes",
                "category" to "info",
                "published_at" to "2026-11-18T19:00:00.000Z",
                "read" to "true",
                "url" to "https://example.invalid",
            ),
        )!!
        assertEquals("Manual", item.title)
        assertEquals("Read the notes", item.message)
        assertEquals("info", item.category)
        assertEquals("2026-11-18T19:00:00.000Z", item.publishedAt)
        assertEquals("2026-11-18T19:00:00.000Z\u0000Manual\u0000Read the notes", item.localKey)
    }

    @Test
    fun `a push without a title is ignored`() {
        assertNull(ControlModels.parsePush(mapOf("message" to "no title")))
        assertNull(ControlModels.parsePush(emptyMap()))
    }
}
