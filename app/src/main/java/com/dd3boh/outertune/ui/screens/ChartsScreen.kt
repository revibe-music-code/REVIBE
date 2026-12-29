/*
 * Copyright (C) 2026 REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.dd3boh.outertune.LocalMenuState
import com.dd3boh.outertune.LocalPlayerAwareWindowInsets
import com.dd3boh.outertune.LocalPlayerConnection
import com.dd3boh.outertune.R
import com.dd3boh.outertune.constants.PlayOrigin
import com.dd3boh.outertune.models.toMediaMetadata
import com.dd3boh.outertune.playback.queues.ListQueue
import com.dd3boh.outertune.ui.component.EmptyPlaceholder
import com.dd3boh.outertune.ui.component.FloatingTopBar
import com.dd3boh.outertune.ui.component.LazyColumnScrollbar
import com.dd3boh.outertune.ui.component.RevibeMark
import com.dd3boh.outertune.ui.menu.SongMenu
import com.dd3boh.outertune.ui.theme.RevibeTokens
import com.dd3boh.outertune.ui.theme.RevibeTypography
import com.dd3boh.outertune.viewmodels.ChartEntry
import com.dd3boh.outertune.viewmodels.ChartRange
import com.dd3boh.outertune.viewmodels.ChartsViewModel

/** Which ranking the page is showing. */
enum class ChartScope { LOCAL, NATIONAL, GLOBAL }

/**
 * The contract for charts that span users.
 *
 * [ReVibeChartAggregation] returns null because this build has no aggregation service: counting
 * plays on other people's devices would require an opt-in, authenticated, privacy-preserving
 * backend. The screen says so instead of showing numbers it does not have. A build that configures
 * such a service only has to return a real [AggregatedChart] here; nothing else in the UI changes.
 */
data class AggregatedChart(
    val entries: List<ChartEntry>,
    val updatedAt: Long,
)

interface ChartAggregation {
    suspend fun chart(scope: ChartScope, range: ChartRange): AggregatedChart?
}

object ReVibeChartAggregation : ChartAggregation {
    const val CONFIGURED = false
    override suspend fun chart(scope: ChartScope, range: ChartRange): AggregatedChart? = null
}

/**
 * ReVibe Charts: an honest ranking.
 *
 * "Seu ReVibe" is real: every number comes from counted plays written on this device. The global
 * and national tabs are real empty states, not substitutes filled with outside rankings.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChartsScreen(
    navController: NavController,
    viewModel: ChartsViewModel = hiltViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current
    val entries by viewModel.entries.collectAsState()
    val range by viewModel.range.collectAsState()

    var scope by remember { mutableStateOf(ChartScope.LOCAL) }
    val listState = rememberLazyListState()

    val isPlaying by playerConnection.isPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    // Resolved here, in composition: a lambda that starts playback is not itself composable.
    val chartsTitle = stringResource(R.string.revibe_charts)

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)
            ),
        contentPadding = LocalPlayerAwareWindowInsets.current
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            .asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(key = "brand") {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RevibeMark(size = 34.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.revibe_charts),
                    style = RevibeTypography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = RevibeTokens.TextPrimary,
                )
            }
        }

        item(key = "scopes") {
            ChartTabRow(
                selected = scope,
                onSelect = { scope = it },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (scope == ChartScope.LOCAL) {
            item(key = "ranges") {
                ChartRangeRow(
                    selected = range,
                    onSelect = { viewModel.range.value = it },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            item(key = "local_note") {
                Text(
                    text = stringResource(R.string.revibe_charts_scope_local) +
                        stringResource(R.string.revibe_charts_local_note),
                    style = RevibeTypography.bodySmall,
                    color = RevibeTokens.TextMuted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }

            if (entries.isEmpty()) {
                item(key = "local_empty") {
                    EmptyPlaceholder(
                        icon = Icons.Rounded.MusicNote,
                        text = stringResource(R.string.revibe_charts_empty),
                    )
                }
            } else {
                items(entries, key = { "local-${it.song.id}" }) { entry ->
                    ChartSongRow(
                        entry = entry,
                        isPlaying = entry.song.id == mediaMetadata?.id && isPlaying,
                        onPlay = {
                            playerConnection.playQueue(
                                ListQueue(
                                    title = chartsTitle,
                                    items = entries.map { it.song.toMediaMetadata() },
                                    startIndex = entry.position - 1,
                                ),
                                origin = PlayOrigin.CHARTS,
                            )
                        },
                        onMenu = {
                            menuState.show {
                                SongMenu(
                                    originalSong = entry.song,
                                    navController = navController,
                                    onDismiss = menuState::dismiss,
                                )
                            }
                        },
                    )
                }
            }
        } else {
            item(key = "aggregated_empty") {
                AggregatedEmptyState(
                    scope = scope,
                    onLocal = { scope = ChartScope.LOCAL },
                )
            }
        }
    }

    LazyColumnScrollbar(state = listState)
    FloatingTopBar(title = stringResource(R.string.revibe_charts), navController = navController)
}

@Composable
private fun ChartTabRow(
    selected: ChartScope,
    onSelect: (ChartScope) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChartScope.entries.forEach { option ->
            val active = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RevibeTokens.Shapes.Small)
                    .background(
                        if (active) RevibeTokens.Accent.copy(alpha = 0.18f)
                        else RevibeTokens.SurfaceRaised
                    )
                    .border(
                        1.dp,
                        if (active) RevibeTokens.Accent.copy(alpha = 0.45f)
                        else Color.White.copy(alpha = 0.06f),
                        RevibeTokens.Shapes.Small,
                    )
                    .clickable { onSelect(option) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(
                        when (option) {
                            ChartScope.LOCAL -> R.string.revibe_charts_scope_local
                            ChartScope.NATIONAL -> R.string.revibe_charts_scope_national
                            ChartScope.GLOBAL -> R.string.revibe_charts_scope_global
                        }
                    ),
                    style = RevibeTypography.labelMedium,
                    color = if (active) RevibeTokens.AccentBright else RevibeTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ChartRangeRow(
    selected: ChartRange,
    onSelect: (ChartRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChartRange.entries.forEach { option ->
            val active = option == selected
            Box(
                modifier = Modifier
                    .clip(RevibeTokens.Shapes.Chip)
                    .background(
                        if (active) RevibeTokens.Accent.copy(alpha = 0.16f)
                        else RevibeTokens.Surface
                    )
                    .border(
                        1.dp,
                        if (active) RevibeTokens.Accent.copy(alpha = 0.40f)
                        else Color.White.copy(alpha = 0.06f),
                        RevibeTokens.Shapes.Chip,
                    )
                    .clickable { onSelect(option) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(
                        when (option) {
                            ChartRange.TODAY -> R.string.revibe_charts_range_today
                            ChartRange.WEEK -> R.string.revibe_charts_range_week
                            ChartRange.MONTH -> R.string.revibe_charts_range_month
                        }
                    ),
                    style = RevibeTypography.labelMedium,
                    color = if (active) RevibeTokens.AccentBright else RevibeTokens.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun ChartSongRow(
    entry: ChartEntry,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onMenu: () -> Unit,
) {
    val first = entry.position == 1
    val rowShape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(rowShape)
            .background(
                if (first) RevibeTokens.AccentDeep.copy(alpha = 0.20f)
                else RevibeTokens.SurfaceRaised.copy(alpha = 0.62f)
            )
            .border(
                1.dp,
                if (first) RevibeTokens.Accent.copy(alpha = 0.36f)
                else Color.White.copy(alpha = 0.05f),
                rowShape,
            )
            .clickable { onPlay() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = entry.position.toString().padStart(2, '0'),
            style = RevibeTypography.titleMedium,
            fontWeight = if (first) FontWeight.Bold else FontWeight.Medium,
            color = if (first) RevibeTokens.AccentBright else RevibeTokens.TextMuted,
            modifier = Modifier.width(32.dp),
        )

        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(RevibeTokens.SurfaceOverlay),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = entry.song.song.getThumbnailModel(128, 128),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.song.song.title,
                style = RevibeTypography.titleSmall,
                color = if (isPlaying) RevibeTokens.AccentBright else RevibeTokens.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.song.artists.joinToString(", ") { it.name }
                    .ifBlank { entry.song.song.albumName.orEmpty() },
                style = RevibeTypography.bodySmall,
                color = RevibeTokens.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.revibe_charts_plays, entry.plays),
                    style = RevibeTypography.labelSmall,
                    color = RevibeTokens.TextMuted,
                )
                when {
                    entry.isNew -> Text(
                        text = stringResource(R.string.revibe_charts_new),
                        style = RevibeTypography.labelSmall,
                        color = RevibeTokens.AccentBright,
                    )
                    entry.movement != null && entry.movement!! > 0 -> Text(
                        text = stringResource(R.string.revibe_charts_up, entry.movement!!),
                        style = RevibeTypography.labelSmall,
                        color = RevibeTokens.Success,
                    )
                    entry.movement != null && entry.movement!! < 0 -> Text(
                        text = stringResource(R.string.revibe_charts_down, -entry.movement!!),
                        style = RevibeTypography.labelSmall,
                        color = RevibeTokens.Danger,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = RevibeTokens.TextMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun AggregatedEmptyState(
    scope: ChartScope,
    onLocal: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RevibeMark(size = 52.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(
                if (scope == ChartScope.GLOBAL) R.string.revibe_charts_scope_global
                else R.string.revibe_charts_scope_national
            ),
            style = RevibeTypography.titleLarge,
            color = RevibeTokens.TextPrimary,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.revibe_charts_aggregated_empty),
            style = RevibeTypography.bodyMedium,
            color = RevibeTokens.TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .clip(RevibeTokens.Shapes.Chip)
                .background(RevibeTokens.Accent.copy(alpha = 0.16f))
                .border(1.dp, RevibeTokens.Accent.copy(alpha = 0.36f), RevibeTokens.Shapes.Chip)
                .clickable(onClick = onLocal)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(
                text = stringResource(R.string.revibe_charts_see_local),
                style = RevibeTypography.labelLarge,
                color = RevibeTokens.AccentBright,
            )
        }
    }
}
