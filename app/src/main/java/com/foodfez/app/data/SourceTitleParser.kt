package com.foodfez.app.data

import java.util.Locale
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Picks a cookbook / source title from OCR lines using relative font size,
 * vertical position, and noise-word filtering (e.g. "recipe", "cookbook").
 */
object SourceTitleParser {

    private val noiseOnly = Pattern.compile(
        "(?i)^(?:recipes?|cookbooks?|cook\\s*books?|bestseller|best\\s*selling|" +
            "bestselling\\s+author|author|foreword|companion|edition|netflix|" +
            "good\\s*food|as\\s+seen\\s+on.*|winner\\s+of.*|award.*|" +
            "no\\.?\\s*1|number\\s+one|sunday\\s+times.*|the\\s+guardian|" +
            "fig\\s*tree.*|london|bbc|series)$"
    )

    private val stripWords = Pattern.compile(
        "(?i)\\b(?:recipes?|cookbooks?|cook\\s*books?|bestseller|bestselling|" +
            "foolproof|delicious|easy|quick|vegetarian|flexitarian|" +
            "for\\s+every\\s+day(?:\\s+of\\s+the\\s+week)?|" +
            "no-?fuss|slimming\\s+meals|brand-?new|timeless|" +
            "from\\s+my\\s+new\\s+bbc\\s+series|my\\s+very\\s+best)\\b"
    )

    private val authorCue = Pattern.compile(
        "(?i)^(?:dr\\.?\\s+|with\\s+|foreword\\s+by\\s+|by\\s+)"
    )

    private val blurbCue = Pattern.compile(
        "(?i)(?:bestsell|award|netflix|guardian|sunday\\s+times|as\\s+seen|" +
            "companion\\s+to|million-?copy|gut-health|founder\\s+of|" +
            "recepten|recipes\\s+for|memories\\s*&|stories\\s+for|" +
            "guide\\s+to\\s+the\\s+new|planet-friendly|weight\\s+loss|" +
            "favourite\\s+curries|flexitarian)"
    )

    fun parse(lines: List<OcrLine>): String {
        if (lines.isEmpty()) return ""
        val usable = lines.mapNotNull { line ->
            val text = normalizeSpaces(line.text)
            if (text.length < 2) return@mapNotNull null
            if (isNoiseOnly(text)) return@mapNotNull null
            line.copy(text = text)
        }
        if (usable.isEmpty()) return normalizeSpaces(lines.first().text).take(80)

        val maxH = usable.maxOf { it.height }.coerceAtLeast(1).toFloat()
        val seed = usable.maxWith(
            compareBy<OcrLine> { it.height }
                .thenByDescending { score(it, maxH) }
        )

        val primary = usable.filter { line ->
            line.height >= maxH * 0.55f &&
                !isAuthorBesideTitle(line, seed, maxH)
        }
        if (primary.isEmpty()) {
            return finishTitle(seed.text)
        }

        val bandTop = primary.minOf { it.topNorm }
        val bandBottom = primary.maxOf { it.bottomNorm }
        val bridges = usable.filter { line ->
            line.height >= maxH * 0.28f &&
                line.centerYNorm in (bandTop - 0.02f)..(bandBottom + 0.02f) &&
                primary.none { it.text.equals(line.text, ignoreCase = true) } &&
                !isAuthorBesideTitle(line, seed, maxH) &&
                !blurbCue.matcher(line.text).find()
        }

        val cluster = (primary + bridges)
            .distinctBy { it.text.lowercase(Locale.ROOT) }
            .sortedWith(compareBy<OcrLine> { it.centerYNorm }.thenBy { it.centerXNorm })
            .let { ordered ->
                if (ordered.size <= 6) ordered else listOf(seed)
            }

        return finishTitle(cluster.joinToString(" ") { it.text })
    }

    /** Fallback when only plain OCR text is available (no boxes). */
    fun parsePlainText(ocrText: String): String {
        val rawLines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (rawLines.isEmpty()) return ""
        val n = rawLines.size.coerceAtLeast(1)
        val synthetic = rawLines.mapIndexed { index, text ->
            val letters = text.filter { it.isLetter() }
            val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
            val upperRatio = if (letters.isEmpty()) {
                0f
            } else {
                letters.count { it.isUpperCase() }.toFloat() / letters.length
            }
            val height = when {
                upperRatio >= 0.85f && words.size in 1..3 && text.length <= 24 ->
                    90 - words.size * 4
                upperRatio >= 0.7f && words.size in 1..4 ->
                    55
                else ->
                    (16 + text.length / 4).coerceIn(12, 40)
            }
            OcrLine(
                text = text,
                height = height,
                width = text.length * 10,
                centerXNorm = 0.5f,
                centerYNorm = (index + 0.5f) / n,
                topNorm = index.toFloat() / n,
                bottomNorm = (index + 1f) / n
            )
        }
        return parse(synthetic)
    }

    fun titlesMatch(expected: String, actual: String): Boolean {
        val e = compact(expected)
        val a = compact(actual)
        if (e.isEmpty() || a.isEmpty()) return false
        if (e == a) return true
        val shorter = min(e.length, a.length)
        val longer = max(e.length, a.length)
        if (shorter * 100 / longer < 30) return false
        return e in a || a in e
    }

    private fun score(line: OcrLine, maxH: Float): Float {
        val text = line.text
        if (blurbCue.matcher(text).find() && line.height < maxH * 0.7f) {
            return 0f
        }
        var score = (line.height / maxH) * 100f
        score += when {
            line.centerYNorm <= 0.35f -> 28f
            line.centerYNorm <= 0.55f -> 22f
            line.centerYNorm <= 0.72f -> 8f
            else -> 18f
        }
        score += (1f - abs(line.centerXNorm - 0.5f) * 2f).coerceIn(0f, 1f) * 12f
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size in 1..4) score += 10f
        if (words.size >= 8) score -= 20f
        if (stripWords.matcher(text).find() && line.height < maxH * 0.75f) {
            score -= 35f
        }
        return score
    }

    private fun isAuthorBesideTitle(candidate: OcrLine, seed: OcrLine, maxH: Float): Boolean {
        if (candidate.text.equals(seed.text, ignoreCase = true)) return false
        val authorLike = isLikelyPersonName(candidate.text) || authorCue.matcher(candidate.text).find()
        if (!authorLike) return false
        // Author sitting above a larger title.
        if (candidate.centerYNorm < seed.centerYNorm - 0.03f &&
            candidate.height <= seed.height * 0.85f
        ) {
            return true
        }
        // Author near the bottom, smaller than the title.
        if (candidate.centerYNorm > 0.62f && candidate.height < maxH * 0.7f) {
            return true
        }
        return false
    }

    private fun isLikelyPersonName(text: String): Boolean {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size !in 2..4) return false
        if (authorCue.matcher(text).find()) return true
        val caps = words.count { w -> w.length >= 2 && w.first().isUpperCase() }
        return caps == words.size && text.length <= 32 && !text.any { it.isDigit() }
    }

    private fun isNoiseOnly(text: String): Boolean {
        val trimmed = text.trim()
        if (noiseOnly.matcher(trimmed).matches()) return true
        val stripped = stripWords.matcher(trimmed).replaceAll(" ")
        return normalizeSpaces(stripped).length < 2 && stripWords.matcher(trimmed).find()
    }

    private fun finishTitle(raw: String): String {
        var title = normalizeSpaces(raw)
        val withoutTail = title.replace(
            Regex("(?i)[,:]?\\s+(?:\\d+\\s+)?(?:quick[, ]*)?(?:easy[, ]*)?(?:and\\s+)?(?:delicious\\s+)?(?:vegetarian\\s+)?recipes?\\b.*$"),
            ""
        ).trim()
        if (withoutTail.length >= 3) title = withoutTail
        return normalizeSpaces(title).take(80)
    }

    private fun normalizeSpaces(text: String): String =
        text.replace(Regex("\\s+"), " ").trim()

    private fun compact(text: String): String =
        text.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "")
}
