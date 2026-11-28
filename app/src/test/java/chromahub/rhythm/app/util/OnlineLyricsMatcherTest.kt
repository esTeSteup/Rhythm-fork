/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineLyricsMatcherTest {

    @Test
    fun exactMatchScoresHighest() {
        val score = OnlineLyricsMatcher.score(
            candidateTitle = "夜曲",
            candidateArtist = "周杰伦",
            candidateDurationSec = 229,
            candidateInstrumental = false,
            targetTitle = "夜曲",
            targetArtist = "周杰伦",
            targetDurationSec = 229,
        )

        assertEquals(1.0, score, 0.001)
    }

    @Test
    fun featSuffixIsIgnored() {
        val score = OnlineLyricsMatcher.score(
            candidateTitle = "夜曲 (feat. 某某)",
            candidateArtist = "周杰伦",
            candidateDurationSec = 229,
            candidateInstrumental = false,
            targetTitle = "夜曲",
            targetArtist = "周杰伦",
            targetDurationSec = 229,
        )

        assertTrue("feat. suffix should not lower an otherwise exact match: $score", score > 0.95)
    }

    @Test
    fun liveVersionIsPenalized() {
        val studio = OnlineLyricsMatcher.score(
            candidateTitle = "夜曲",
            candidateArtist = "周杰伦",
            candidateDurationSec = 229,
            candidateInstrumental = false,
            targetTitle = "夜曲",
            targetArtist = "周杰伦",
            targetDurationSec = 229,
        )
        val live = OnlineLyricsMatcher.score(
            candidateTitle = "夜曲 (Live)",
            candidateArtist = "周杰伦",
            candidateDurationSec = 229,
            candidateInstrumental = false,
            targetTitle = "夜曲",
            targetArtist = "周杰伦",
            targetDurationSec = 229,
        )

        assertTrue("live version ($live) should rank below studio ($studio)", live < studio)
        assertTrue("live version should still be recognisable: $live", live > 0.5)
    }

    @Test
    fun traditionalAndSimplifiedArtistStillMatches() {
        val score = OnlineLyricsMatcher.score(
            candidateTitle = "夜曲",
            candidateArtist = "周杰倫",
            candidateDurationSec = 229,
            candidateInstrumental = false,
            targetTitle = "夜曲",
            targetArtist = "周杰伦",
            targetDurationSec = 229,
        )

        assertTrue("繁/简 artist variants should still score high: $score", score > 0.8)
    }

    @Test
    fun blankTargetArtistRedistributesWeightToTitle() {
        val score = OnlineLyricsMatcher.score(
            candidateTitle = "Shape of You",
            candidateArtist = "Ed Sheeran",
            candidateDurationSec = 233,
            candidateInstrumental = false,
            targetTitle = "Shape of You",
            targetArtist = "",
            targetDurationSec = 233,
        )

        assertEquals(1.0, score, 0.001)
    }

    @Test
    fun wrongArtistIsPenalized() {
        val correct = OnlineLyricsMatcher.score(
            candidateTitle = "Shape of You",
            candidateArtist = "Ed Sheeran",
            candidateDurationSec = 233,
            candidateInstrumental = false,
            targetTitle = "Shape of You",
            targetArtist = "Ed Sheeran",
            targetDurationSec = 233,
        )
        val wrong = OnlineLyricsMatcher.score(
            candidateTitle = "Shape of You",
            candidateArtist = "Some Cover Band",
            candidateDurationSec = 233,
            candidateInstrumental = false,
            targetTitle = "Shape of You",
            targetArtist = "Ed Sheeran",
            targetDurationSec = 233,
        )

        assertTrue("wrong artist ($wrong) should score lower than correct ($correct)", wrong < correct)
    }

    @Test
    fun instrumentalIsPenalized() {
        val score = OnlineLyricsMatcher.score(
            candidateTitle = "夜曲",
            candidateArtist = "周杰伦",
            candidateDurationSec = 229,
            candidateInstrumental = true,
            targetTitle = "夜曲",
            targetArtist = "周杰伦",
            targetDurationSec = 229,
        )

        assertTrue("instrumental should be strongly penalized: $score", score < 0.4)
    }
}
