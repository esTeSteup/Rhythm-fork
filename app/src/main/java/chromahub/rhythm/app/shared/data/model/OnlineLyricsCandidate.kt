/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.shared.data.model

import androidx.compose.runtime.Immutable

/**
 * A single result in the manual "search lyrics online" sheet.
 */
@Immutable
data class OnlineLyricsCandidate(
    val id: Int,
    val title: String,
    val artist: String,
    val album: String?,
    val durationSec: Int?,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val instrumental: Boolean,
    val score: Double,
) {
    val hasSyncedLyrics: Boolean get() = !syncedLyrics.isNullOrBlank()
    val hasPlainLyrics: Boolean get() = !plainLyrics.isNullOrBlank()
    val hasAnyLyrics: Boolean get() = hasSyncedLyrics || hasPlainLyrics

    /**
     * Builds the app's lyrics model. Synced lyrics are preferred; plain text is
     * kept as a fallback so songs that only have unsynced lyrics still work.
     */
    fun toLyricsData(): LyricsData = LyricsData(
        plainLyrics = plainLyrics?.takeIf { it.isNotBlank() },
        syncedLyrics = syncedLyrics?.takeIf { it.isNotBlank() },
        wordByWordLyrics = null,
        source = "LRCLib",
    )
}
