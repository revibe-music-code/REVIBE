/*
 * Copyright (C) 2026 REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dd3boh.outertune.db.ChartPlay
import com.dd3boh.outertune.db.MusicDatabase
import com.dd3boh.outertune.db.entities.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.inject.Inject

/** The three windows a local chart can be read over. */
enum class ChartRange(val days: Long) {
    TODAY(1), WEEK(7), MONTH(30)
}

/** A half-open window plus the window before it, so movement can be measured. */
data class ChartWindow(
    val from: Long,
    val to: Long,
    val previousFrom: Long,
)

fun ChartRange.window(now: Long = System.currentTimeMillis()): ChartWindow {
    // event stores the wall clock as if it were UTC (see StatPeriod.toTimeMillis), so the same
    // convention is used here to stay on exactly the rows the rest of the app counts.
    val midnight = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneOffset.UTC)
        .toLocalDate()
        .atStartOfDay()
    val to = midnight.plusDays(1)
    val from = to.minusDays(days)
    val previousFrom = from.minusDays(days)
    return ChartWindow(
        from = from.toInstant(ZoneOffset.UTC).toEpochMilli(),
        to = to.toInstant(ZoneOffset.UTC).toEpochMilli(),
        previousFrom = previousFrom.toInstant(ZoneOffset.UTC).toEpochMilli(),
    )
}

/** One row of a chart: a real song, its real counted plays, and its movement. */
data class ChartEntry(
    val position: Int,
    val song: Song,
    val plays: Int,
    /** Positive when the song climbed since the previous window; null means it was not there. */
    val movement: Int?,
) {
    val isNew: Boolean get() = movement == null
}

/**
 * ReVibe Charts over this device's own counted plays.
 *
 * Every number comes from the `event` table, which MusicService writes only after the play
 * threshold is met. Nothing here is seeded, rounded up, inferred from an external chart or cached
 * as a guess. The window rolls at local midnight and the view model nudges itself hourly, so a
 * daily chart is new the next day without a restart.
 *
 * Aggregated global/national charts are a different problem: they need counts from other devices.
 * This view model deliberately does not pretend to have them; ChartsScreen shows an empty,
 * explained state for those scopes until a real aggregation service is configured.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChartsViewModel @Inject constructor(
    val database: MusicDatabase,
) : ViewModel() {

    val range = MutableStateFlow(ChartRange.TODAY)

    private val tick: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60 * 60 * 1000L)
        }
    }

    private val windows = combine(range, tick) { selected, now -> selected.window(now) }
        .distinctUntilChanged()

    val entries: StateFlow<List<ChartEntry>> = windows.flatMapLatest { window ->
        combine(
            database.chartPlays(window.from, window.to, CHART_SIZE),
            database.chartPlaysInRange(window.previousFrom, window.from),
        ) { current, previous -> current to previous }
            .flatMapLatest { (current, previous) -> entriesFor(current, previous) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun entriesFor(
        current: List<ChartPlay>,
        previous: List<ChartPlay>,
    ): Flow<List<ChartEntry>> {
        if (current.isEmpty()) return flowOf(emptyList())

        val previousRanks = previous
            .sortedWith(compareByDescending<ChartPlay> { it.plays }.thenBy { it.songId })
            .mapIndexed { index, row -> row.songId to index + 1 }
            .toMap()

        return database.chartSongs(current.map { it.songId }).map { songs ->
            val byId = songs.associateBy { it.id }
            current.mapIndexedNotNull { index, row ->
                val song = byId[row.songId] ?: return@mapIndexedNotNull null
                ChartEntry(
                    position = index + 1,
                    song = song,
                    plays = row.plays,
                    movement = previousRanks[row.songId]?.let { index + 1 - it },
                )
            }
        }
    }

    private companion object {
        const val CHART_SIZE = 20
    }
}
