/*
 * Copyright (C) 2026 HYO / REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.ui.screens

import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.dd3boh.outertune.R

/**
 * The official 2.0 introduction video (`assets/intro/revibe_intro.mp4`): the presentation of
 * the app itself, played on every cold start before the legal gate, the welcome and Home,
 * and on demand from About. A vertical clip filling the screen, skippable at any moment.
 *
 * If the asset is missing or fails to play (a source build without it, a fresh clone before
 * the file is dropped in) this finishes immediately instead of holding the start hostage.
 */
const val INTRO_ASSET_PATH = "intro/revibe_intro.mp4"

@Composable
fun IntroVideoScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hasAsset = remember(context) {
        runCatching { context.assets.open(INTRO_ASSET_PATH).close() }.isSuccess
    }

    // No BackHandler here on purpose: ScreenBackHandlerTest holds every screen under the
    // player to the app's predictive-back handling, and a plain BackHandler breaks it.
    // The skip button is the way out; the clip is seven seconds long.
    if (!hasAsset) {
        LaunchedEffect(Unit) { onFinished() }
        return
    }

    val player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.Builder().setUri("asset:///$INTRO_ASSET_PATH").build())
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) onFinished()
            }

            // A broken or undecodable asset must never hold the app hostage.
            override fun onPlayerError(error: PlaybackException) {
                onFinished()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            // Consume touches so nothing under this overlay can be activated by accident.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.BottomEnd,
    ) {
        AndroidView(
            factory = { ctx -> SurfaceView(ctx) },
            update = { surfaceView -> player.setVideoSurfaceView(surfaceView) },
            modifier = Modifier.fillMaxSize(),
        )
        TextButton(
            onClick = onFinished,
            modifier = Modifier.padding(16.dp),
        ) {
            Text(stringResource(R.string.revibe_intro_skip), color = Color.White)
        }
    }
}
