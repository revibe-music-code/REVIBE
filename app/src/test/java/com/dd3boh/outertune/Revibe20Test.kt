/*
 * Copyright (C) 2026 HYO / REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune

import androidx.compose.ui.graphics.Color
import com.dd3boh.outertune.constants.DEFAULT_ENABLED_TABS
import com.dd3boh.outertune.constants.RevibeAccent
import com.dd3boh.outertune.ui.screens.INTRO_ASSET_PATH
import com.dd3boh.outertune.ui.screens.LEGAL_VERSION
import com.dd3boh.outertune.ui.screens.Screens
import com.dd3boh.outertune.ui.theme.ramp
import com.dd3boh.outertune.utils.RevibeLocale
import com.zionhuang.innertube.models.SongItem
import com.zionhuang.innertube.models.WatchEndpoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** 2.0 launch invariants: legal version, default bar, red brand, languages, podcast detection. */
class Revibe20Test {

    @Test
    fun `legal version 2 forces re-acceptance with the HYO reissue`() {
        assertEquals(2, LEGAL_VERSION)
    }

    @Test
    fun `default bar is Home Search Library and encodes to HEM`() {
        assertEquals("HEM", DEFAULT_ENABLED_TABS)
        assertEquals(
            listOf(Screens.Home, Screens.Search, Screens.Library),
            Screens.getScreens(DEFAULT_ENABLED_TABS),
        )
        assertEquals("HEM", Screens.encodeScreens(listOf(Screens.Home, Screens.Search, Screens.Library)))
        assertEquals("search", Screens.Search.route)
    }

    @Test
    fun `red is the 2_0 brand ramp`() {
        assertEquals(Color(0xFFFF2E2E), RevibeAccent.RED.ramp().accent)
        assertEquals(Color(0xFFB71C1C), RevibeAccent.RED.ramp().deep)
    }

    @Test
    fun `locale tags normalize to the three supported languages`() {
        assertEquals("pt-BR", RevibeLocale.normalize("pt-BR"))
        assertEquals("pt-BR", RevibeLocale.normalize("pt"))
        assertEquals("es", RevibeLocale.normalize("es-ES"))
        assertEquals("en", RevibeLocale.normalize("en-US"))
        assertEquals(null, RevibeLocale.normalize("de"))
        assertEquals(null, RevibeLocale.normalize(""))
        assertEquals(null, RevibeLocale.normalize(null))
    }

    @Test
    fun `default tag follows the system language`() {
        assertEquals("pt-BR", RevibeLocale.defaultTagFor(Locale.forLanguageTag("pt-PT")))
        assertEquals("es", RevibeLocale.defaultTagFor(Locale.forLanguageTag("es-MX")))
        assertEquals("en", RevibeLocale.defaultTagFor(Locale.GERMAN))
    }

    @Test
    fun `podcast episodes are detected by the source music video type`() {
        val cfg = WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig
        fun item(type: String?) = SongItem(
            id = "x", title = "x", artists = emptyList(), thumbnail = "", musicVideoType = type,
        )
        assertTrue(item(cfg.MUSIC_VIDEO_TYPE_PODCAST_EPISODE).isPodcastEpisode)
        assertFalse(item(cfg.MUSIC_VIDEO_TYPE_ATV).isPodcastEpisode)
        assertFalse(item(null).isPodcastEpisode)
        assertTrue(item(cfg.MUSIC_VIDEO_TYPE_OMV).isVideoSong)
        assertFalse(item(cfg.MUSIC_VIDEO_TYPE_OMV).isPodcastEpisode)
    }

    @Test
    fun `intro video lives in assets`() {
        assertEquals("intro/revibe_intro.mp4", INTRO_ASSET_PATH)
    }
}
