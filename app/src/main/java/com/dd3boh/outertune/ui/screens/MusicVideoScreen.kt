/*
 * Copyright (C) 2026 HYO / REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.ui.screens

import android.app.Activity
import android.content.Context
import android.view.SurfaceView
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.navigation.NavController
import com.dd3boh.outertune.R
import com.dd3boh.outertune.utils.YTPlayerUtils

/**
 * The state of the video a screen got for a track id: not yet asked, the source offered
 * none for that id, or a url that passed the source's stream check.
 */
sealed interface VideoState {
    data object Loading : VideoState

    data object Unavailable : VideoState

    data class Ready(val url: String) : VideoState
}

/**
 * The music video for a track id (2.0 stage 2): a destination reached from the player's
 * menu ("Vídeo musical"). The url comes from [YTPlayerUtils.findVideoStreamUrl], which
 * takes a real source format — a muxed one from `streamingData.formats` when the source
 * offers one, otherwise the tallest adaptive video format at or under 1080p. Nothing
 * here invents a video for a track that has none; the source's answer is the only one
 * that is presented, and a null url shows the unavailable state.
 *
 * The screen plays the url with an ExoPlayer over a SurfaceView: if the chosen format
 * was muxed it carries audio as well, if it was video-only there is no audio track to
 * mute or to sync with the main player — the video is the whole of that screen.
 *
 * If the source gives no url the loading state shows while the source is asked, then
 * the unavailable state: neither holds the screen, and the player underneath is not
 * touched.
 */
@Composable
fun MusicVideoScreen(
    navController: NavController,
    videoId: String?,
) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<VideoState>(VideoState.Loading) }

    LaunchedEffect(videoId) {
        if (videoId == null || videoId.isBlank()) {
            state = VideoState.Unavailable
            return@LaunchedEffect
        }
        val url = YTPlayerUtils.findVideoStreamUrl(videoId)
        state = if (url == null) VideoState.Unavailable else VideoState.Ready(url)
    }

    when (val resolution = state) {
        VideoState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.revibe_video_loading),
                    color = Color.White,
                )
            }
        }
        VideoState.Unavailable -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.revibe_video_unavailable),
                    color = Color.White,
                )
            }
        }
        is VideoState.Ready -> {
            MusicVideoPlayer(
                context = context,
                videoUrl = resolution.url,
                navController = navController,
            )
        }
    }
}

/**
 * The video: an ExoPlayer on a SurfaceView, with the two exits the strings give —
 * back to the audio (the screen pops, leaving the main player as it was) and the
 * fullscreen toggle. Ending the playback also pops back.
 */
@Composable
private fun MusicVideoPlayer(
    context: Context,
    videoUrl: String,
    navController: NavController,
) {
    val player = remember(videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.Builder().setUri(videoUrl).build())
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) navController.popBackStack()
            }

            // A stream that fails to play after passing the source's check just stops;
            // the screen stays with the exits instead of crashing.
            override fun onPlayerError(error: PlaybackException) {
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // The fullscreen toggle works on the window: flag it and stop fitting the
    // system bars, and undo both when it is left.
    var fullscreen by remember { mutableStateOf(false) }
    val activity = remember(context) { (context as? Activity) }
    DisposableEffect(activity, fullscreen) {
        val window = activity?.window
        if (window != null) {
            if (fullscreen) {
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }
            window.setDecorFitsSystemWindows(!fullscreen)
        }
        onDispose {
            window?.let {
                it.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                it.setDecorFitsSystemWindows(true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx -> SurfaceView(ctx) },
            update = { surfaceView -> player.setVideoSurfaceView(surfaceView) },
            modifier = Modifier.fillMaxSize(),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            TextButton(onClick = { navController.popBackStack() }) {
                Text(stringResource(R.string.revibe_video_back_to_audio))
            }
            IconButton(onClick = { fullscreen = !fullscreen }) {
                Icon(
                    imageVector = if (fullscreen) {
                        Icons.Rounded.FullscreenExit
                    } else {
                        Icons.Rounded.Fullscreen
                    },
                    contentDescription = stringResource(R.string.revibe_video_fullscreen),
                )
            }
        }
    }
}
