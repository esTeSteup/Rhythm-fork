/*
 * SPDX-FileCopyrightText: 2024-2026 Anjishnu Nandi <https://github.com/cromaguy>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package chromahub.rhythm.app.util

import java.text.Normalizer

/**
 * Scores online lyrics candidates against the current track.
 *
 * Ported from the compact matcher in the standalone lyrics component:
 *  - full-width/half-width and case normalization
 *  - removes feat./version suffixes before comparing
 *  - character-bigram Dice similarity (works better for CJK than word splitting)
 *  - duration proximity bonus
 *  - multiplicative penalty for Live/Remix/Instrumental mismatches
 *
 * Manual search must never blindly pick the first result, especially for
 * Chinese tracks where 繁/简 and "feat." variants produce many near-duplicates.
 */
object OnlineLyricsMatcher {

    private val RE_FEAT = listOf(
        Regex("""\s*[(\[（【]\s*(feat|ft|with)\b[^)\]）】]*[)\]）】]""", RegexOption.IGNORE_CASE),
        Regex("""\s+(feat|ft)\.?\s+.*$""", RegexOption.IGNORE_CASE),
    )

    private val RE_VERSION = listOf(
        Regex(
            """\s*[(\[（【]\s*(live|remaster(ed)?|remix|cover|inst(rumental)?|karaoke|demo|acoustic|edit)\b[^)\]）】]*[)\]）】]""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\s*[-–—]\s*(live|remaster(ed)?|remix|cover|instrumental|karaoke|demo|acoustic|edit)\b.*$""",
            RegexOption.IGNORE_CASE
        ),
    )

    private val NON_WORD = Regex("""[^\p{L}\p{N}]+""")

    private val VERSION_WORDS = listOf(
        "live", "cover", "翻唱", "伴奏", "instrumental", "karaoke", "remix", "demo",
        "acoustic", "现场", "演唱会"
    )

    /** Lowercases, unifies full-width characters and strips collaboration/version noise. */
    fun normalize(input: String?): String {
        if (input.isNullOrEmpty()) return ""
        var text = Normalizer.normalize(input, Normalizer.Form.NFKC).lowercase()
        for (regex in RE_FEAT) text = regex.replace(text, " ")
        for (regex in RE_VERSION) text = regex.replace(text, " ")
        return NON_WORD.replace(text, "")
    }

    /** Character-bigram Dice similarity in the 0..1 range. */
    fun similarity(a: String?, b: String?): Double {
        val x = a ?: ""
        val y = b ?: ""
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        if (x.contains(y) || y.contains(x)) {
            val short = minOf(x.length, y.length).toDouble()
            val long = maxOf(x.length, y.length).toDouble()
            return 0.85 + 0.15 * (short / long)
        }

        fun grams(s: String): Map<String, Int> {
            val padded = " $s "
            val map = HashMap<String, Int>()
            for (i in 0 until padded.length - 1) {
                val gram = padded.substring(i, i + 2)
                map[gram] = (map[gram] ?: 0) + 1
            }
            return map
        }

        val aGrams = grams(x)
        val bGrams = grams(y)
        var overlap = 0
        for ((gram, count) in aGrams) overlap += minOf(count, bGrams[gram] ?: 0)
        val total = aGrams.values.sum() + bGrams.values.sum()
        return if (total == 0) 0.0 else 2.0 * overlap / total
    }

    private fun versionFlags(title: String?): Set<String> {
        val text = (title ?: "").lowercase()
        return VERSION_WORDS.filter { text.contains(it) }.toSet()
    }

    /**
     * 0..1 confidence that [candidateTitle]/[candidateArtist] matches the wanted track.
     * When the wanted artist is blank the artist weight is redistributed to the title,
     * so files with missing tags are not unfairly punished.
     */
    fun score(
        candidateTitle: String?,
        candidateArtist: String?,
        candidateDurationSec: Int?,
        candidateInstrumental: Boolean,
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int?,
    ): Double {
        val titleSimilarity = similarity(normalize(candidateTitle), normalize(targetTitle))
        val hasArtist = targetArtist.isNotBlank()
        val artistSimilarity = if (hasArtist) {
            similarity(normalize(candidateArtist), normalize(targetArtist))
        } else {
            0.0
        }

        var durationSimilarity = 0.5
        if (candidateDurationSec != null && targetDurationSec != null) {
            val diff = kotlin.math.abs(candidateDurationSec - targetDurationSec)
            durationSimilarity = when {
                diff <= 2 -> 1.0
                diff <= 5 -> 0.85
                diff <= 10 -> 0.5
                else -> 0.0
            }
        }

        var score = if (hasArtist) {
            titleSimilarity * 0.55 + artistSimilarity * 0.30 + durationSimilarity * 0.15
        } else {
            titleSimilarity * 0.75 + durationSimilarity * 0.25
        }

        // Multiplicative penalty keeps a "perfect title" match from hiding a
        // Live/Remix/Instrumental mismatch.
        val wantedFlags = versionFlags(targetTitle)
        val candidateFlags = versionFlags(candidateTitle)
        for (flag in candidateFlags) if (flag !in wantedFlags) score *= 0.55
        for (flag in wantedFlags) if (flag in candidateFlags) score = minOf(1.0, score + 0.04)

        if (candidateInstrumental && !targetTitle.contains("伴奏")) score *= 0.3

        return score.coerceIn(0.0, 1.0)
    }
}
