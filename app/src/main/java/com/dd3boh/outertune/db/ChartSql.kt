/*
 * Copyright (C) 2026 REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.db

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo

/**
 * Played songs and how many times, for the ReVibe Charts.
 *
 * Charts are built from the same `event` rows that feed Most played and Stats: an event is written
 * only after the listener's play threshold is met, so the counts here are real counted plays and
 * never inferred or invented.
 */
@Immutable
data class ChartPlay(
    val songId: String,
    @ColumnInfo(name = "plays") val plays: Int,
)

/**
 * The SQL behind the local chart, kept as constants so it can be read and tested on its own.
 *
 * The window is half-open: [from] inclusive, [to] exclusive. The caller asks twice, for the
 * selected window and for the one before it, which is how movement and new entries are worked out
 * without storing a second ranking anywhere.
 */
object ChartSql {

    /**
     * Counted plays per song inside the window, most played first.
     *
     * `GROUP BY +songId` is deliberate: it keeps SQLite walking the event table's order instead of
     * building a temporary index for the group, the same trick the Stats queries use. Ties fall
     * back to the id so the ranking is stable between two reads of the same data.
     */
    const val PLAYS_IN_WINDOW = """
        SELECT songId, COUNT(*) AS plays
        FROM event
        WHERE timestamp >= :from AND timestamp < :to
        GROUP BY +songId
        ORDER BY plays DESC, songId ASC
        LIMIT :limit
    """

    /**
     * The same count for the window before, used only to compare positions. No LIMIT: a song that
     * fell out of the top N still has a previous position, and calling it "new" would be wrong.
     */
    const val PLAYS_BEFORE_WINDOW = """
        SELECT songId, COUNT(*) AS plays
        FROM event
        WHERE timestamp >= :from AND timestamp < :to
        GROUP BY +songId
    """
}
