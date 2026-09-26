package com.foodfez.app.data

import java.text.Normalizer
import java.util.Locale
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Picks a dish title from recipe-page OCR lines.
 * Concentrates on the top third of the page (largest nearby lines clustered).
 */
object RecipeTitleParser {

    /** Prefer lines whose vertical centre is in the top third. */
    const val TOP_THIRD = 1f / 3f

    /** Allow a little spill so wrapped titles that start in the top third still join. */
    private const val CLUSTER_Y_MAX = 0.42f

    private val pageOnly = Pattern.compile("^\\s*(\\d{1,4})\\s*$")
    private val metaLine = Pattern.compile(
        "(?i)^(?:serves?|prep|cook|total|calories?|protein|carbs?|fat|syns?|" +
            "ready\\s+in|per\\s+serving|mins?|hours?|" +
            "ingredients?|method|nutrition|notes?|options?|" +
            "the\\s+main\\s+event|lighter\\s+lunches|chapter)\\b.*"
    )
    private val metaToken = Pattern.compile(
        "(?i)\\b(?:serves?|prep|cook|calories?|protein|syns?)\\s*:?"
    )
    private val ingredientLine = Pattern.compile(
        "(?i)^(?:\\d+[\\d\\s./]*\\s*(?:g|kg|ml|l|oz|fl\\s*oz|tbsp|tsp|tablespoons?|" +
            "teaspoons?|cups?|cloves?|slices?|x)?\\b|spray\\s+oil|salt|pepper|oil|" +
            "juice\\s+of|handful\\s+of)\\b"
    )
    private val instructionStart = Pattern.compile(
        "(?i)^(?:preheat|put|place|mix|add|stir|cook|serve|remove|toss|pour|heat|" +
            "combine|whisk|bake|fry|boil|whoever|these\\s+low|long\\s+time)\\b"
    )

    fun parse(lines: List<OcrLine>): String {
        if (lines.isEmpty()) return ""
        val usable = lines.mapNotNull { line ->
            val text = normalizeSpaces(line.text)
            if (text.length < 2) return@mapNotNull null
            if (isRejected(text)) return@mapNotNull null
            line.copy(text = text)
        }
        if (usable.isEmpty()) return normalizeSpaces(lines.first().text).take(100)

        val topBand = usable.filter { it.centerYNorm <= TOP_THIRD }
        val pool = if (topBand.isNotEmpty()) topBand else usable.filter {
            it.centerYNorm <= CLUSTER_Y_MAX
        }
        if (pool.isEmpty()) {
            return finishTitle(usable.minBy { it.centerYNorm }.text)
        }

        val maxH = pool.maxOf { it.height }.coerceAtLeast(1).toFloat()
        val seed = pool.maxWith(
            compareBy<OcrLine> { score(it, maxH) }
                .thenBy { it.height }
                .thenByDescending { -it.centerYNorm }
        )

        val cluster = usable.filter { line ->
            line.height >= seed.height * 0.55f &&
                line.centerYNorm <= CLUSTER_Y_MAX &&
                abs(line.centerYNorm - seed.centerYNorm) <= 0.14f &&
                !isRejected(line.text) &&
                similarColumn(line, seed)
        }.ifEmpty { listOf(seed) }

        val ordered = cluster
            .distinctBy { compact(it.text) }
            .sortedWith(compareBy<OcrLine> { it.centerYNorm }.thenBy { it.centerXNorm })

        return finishTitle(ordered.joinToString(" ") { it.text })
    }

    /** Plain-text fallback when layout boxes are unavailable. */
    fun parsePlainText(ocrText: String): String {
        val rawLines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (rawLines.isEmpty()) return ""
        val n = rawLines.size.coerceAtLeast(1)
        // Emphasize early lines as the "top third" of the text stream.
        val topCount = max(1, (n + 2) / 3)
        val synthetic = rawLines.mapIndexed { index, text ->
            val letters = text.filter { it.isLetter() }
            val upperRatio = if (letters.isEmpty()) {
                0f
            } else {
                letters.count { it.isUpperCase() }.toFloat() / letters.length
            }
            val height = when {
                upperRatio >= 0.85f && letters.length >= 10 -> 56
                index < topCount && letters.length >= 8 -> 44
                else -> 22
            }
            val y = (index + 0.5f) / n
            OcrLine(
                text = text,
                height = height,
                width = text.length * 10,
                centerXNorm = 0.5f,
                centerYNorm = y,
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
        if (shorter * 100 / longer < 55) return false
        return e in a || a in e
    }

    private fun score(line: OcrLine, maxH: Float): Float {
        val text = line.text
        var score = (line.height / maxH) * 100f
        // Strong preference for true top-third placement.
        score += when {
            line.centerYNorm <= 0.12f -> 40f
            line.centerYNorm <= TOP_THIRD -> 55f
            line.centerYNorm <= CLUSTER_Y_MAX -> 15f
            else -> -40f
        }
        val letters = text.filter { it.isLetter() }
        if (letters.length >= 8) score += 12f
        if (letters.length >= 16) score += 8f
        val upperRatio = if (letters.isEmpty()) {
            0f
        } else {
            letters.count { it.isUpperCase() }.toFloat() / letters.length
        }
        if (upperRatio >= 0.85f && letters.length >= 8) score += 18f
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size in 2..8) score += 14f
        if (text.contains('&') || text.contains(" and ", ignoreCase = true)) score += 8f
        if (metaToken.matcher(text).find()) score -= 50f
        if (words.size >= 14) score -= 25f
        if (text.endsWith('.') && upperRatio < 0.7f) score -= 30f
        return score
    }

    private fun similarColumn(line: OcrLine, seed: OcrLine): Boolean {
        // Wrapped title lines share a similar horizontal band; ingredients are
        // often in a narrow left column while the title sits mid/right.
        val dx = abs(line.centerXNorm - seed.centerXNorm)
        if (dx <= 0.28f) return true
        // Wide title lines can still overlap a left ingredient column in x-range;
        // keep them if they are roughly as tall as the seed.
        return line.height >= seed.height * 0.75f && dx <= 0.45f
    }

    private fun isRejected(text: String): Boolean {
        if (pageOnly.matcher(text).matches()) return true
        if (metaLine.matcher(text).matches()) return true
        if (ingredientLine.matcher(text).find()) return true
        if (instructionStart.matcher(text).find()) return true
        val letters = text.filter { it.isLetter() }
        if (letters.length < 6 && !text.contains('&')) return true
        // Pure metadata pipes: "SERVES: 4 | PREP: 15 MINS | ..."
        if (metaToken.matcher(text).find() && text.count { it == '|' } >= 1) return true
        if (metaToken.matcher(text).find() && letters.length < 24) return true
        return false
    }

    private fun finishTitle(raw: String): String {
        var title = normalizeSpaces(raw)
        // Drop a leading metadata fragment if OCR glued it on.
        title = title.replace(
            Regex("(?i)^(serves?\\s*\\d+\\s*\\|?\\s*)+"),
            ""
        ).trim()
        return normalizeSpaces(title).take(100)
    }

    private fun normalizeSpaces(text: String): String =
        text.replace(Regex("\\s+"), " ").trim()

    internal fun compact(text: String): String {
        val folded = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)
            .replace("&", "and")
        return folded.replace(Regex("[^a-z0-9]+"), "")
    }
}
