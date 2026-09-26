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
 * Does not pull in the headnote / description under the title.
 */
object RecipeTitleParser {

    /** Prefer lines whose vertical centre is in the top third. */
    const val TOP_THIRD = 1f / 3f

    /** Allow a little spill so wrapped titles that start in the top third still join. */
    private const val CLUSTER_Y_MAX = 0.40f

    /** Wrapped title lines must be nearly as tall as the seed (excludes blurbs). */
    private const val CLUSTER_HEIGHT_RATIO = 0.70f

    private val pageOnly = Pattern.compile("^\\s*(\\d{1,4})\\s*$")
    private val metaLine = Pattern.compile(
        "(?i)^(?:serves?|prep|cook|total|calories?|protein|carbs?|fat|syns?|" +
            "ready\\s+in|per\\s+serving|mins?|hours?|" +
            "ingredients?|method|nutrition|notes?|options?|" +
            "the\\s+main\\s+event|lighter\\s+lunches|chapter|speedy)\\b.*"
    )
    private val metaToken = Pattern.compile(
        "(?i)\\b(?:serves?|prep|cook|calories?|protein|syns?)\\s*:?"
    )
    private val ingredientLine = Pattern.compile(
        "(?i)^(?:\\d+[\\d\\s./]*\\s*(?:g|kg|ml|l|oz|fl\\s*oz|tbsp|tsp|tablespoons?|" +
            "teaspoons?|cups?|cloves?|slices?|x)?\\b|spray\\s+oil|salt|pepper|oil|" +
            "juice\\s+of|handful\\s+of)\\b"
    )
    private val blurbStart = Pattern.compile(
        "(?i)^(?:we(?:'re| are)|we\\s+ve|this\\b|these\\b|whoever|long\\s+time|" +
            "if\\s+you|when\\s+you|for\\s+a\\b|perfect\\s+for|try\\s+this|" +
            "here(?:'s| is)|a\\s+simple|our\\s+|i\\s+|you\\s+can|" +
            "preheat|put\\b|place\\b|mix\\b|add\\b|stir\\b|cook\\b|serve\\b|" +
            "remove|toss|pour|heat\\b|combine|whisk|bake|fry|boil)\\b"
    )

    fun parse(lines: List<OcrLine>): String {
        if (lines.isEmpty()) return ""
        val usable = lines.mapNotNull { line ->
            // Peel headnote prose glued onto an ALL-CAPS title before reject checks.
            val text = stripGluedProse(normalizeSpaces(line.text))
            if (text.length < 2) return@mapNotNull null
            if (isRejected(text)) return@mapNotNull null
            line.copy(text = text)
        }
        if (usable.isEmpty()) {
            val fallback = stripGluedProse(normalizeSpaces(lines.first().text))
            return finishTitle(fallback)
        }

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

        val seedCaps = isMostlyCaps(seed.text)
        val cluster = usable.filter { line ->
            line.height >= seed.height * CLUSTER_HEIGHT_RATIO &&
                line.centerYNorm <= CLUSTER_Y_MAX &&
                abs(line.centerYNorm - seed.centerYNorm) <= 0.12f &&
                !isRejected(line.text) &&
                !isBlurb(line.text) &&
                similarColumn(line, seed) &&
                // ALL-CAPS titles must not pick up sentence-case headnotes.
                (!seedCaps || isMostlyCaps(line.text) || isShortConnector(line.text))
        }.ifEmpty { listOf(seed) }

        val ordered = contiguousTitleLines(cluster, seed)
            .distinctBy { compact(it.text) }
            .sortedWith(compareBy<OcrLine> { it.centerYNorm }.thenBy { it.centerXNorm })

        return finishTitle(ordered.joinToString(" ") { it.text })
    }

    /** Plain-text fallback when layout boxes are unavailable. */
    fun parsePlainText(ocrText: String): String {
        val rawLines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (rawLines.isEmpty()) return ""
        val n = rawLines.size.coerceAtLeast(1)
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
                isBlurb(text) -> 18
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
        if (isBlurb(text)) return -100f
        var score = (line.height / maxH) * 100f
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
        if (upperRatio >= 0.85f && letters.length >= 8) score += 22f
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size in 2..8) score += 14f
        if (text.contains('&') || text.contains(" and ", ignoreCase = true) ||
            text.contains("'n'", ignoreCase = true)
        ) {
            score += 8f
        }
        if (metaToken.matcher(text).find()) score -= 50f
        if (words.size >= 10) score -= 40f
        if (text.endsWith('.') && upperRatio < 0.7f) score -= 40f
        return score
    }

    private fun similarColumn(line: OcrLine, seed: OcrLine): Boolean {
        val dx = abs(line.centerXNorm - seed.centerXNorm)
        if (dx <= 0.28f) return true
        return line.height >= seed.height * 0.75f && dx <= 0.45f
    }

    /**
     * Keep only the seed and lines stacked tightly above/below it (wrapped title),
     * stopping before a vertical gap that usually separates title from headnote.
     */
    private fun contiguousTitleLines(candidates: List<OcrLine>, seed: OcrLine): List<OcrLine> {
        val ordered = candidates.sortedBy { it.centerYNorm }
        val seedIndex = ordered.indexOfFirst {
            it.text.equals(seed.text, ignoreCase = true) &&
                abs(it.centerYNorm - seed.centerYNorm) < 0.01f
        }.let { if (it >= 0) it else ordered.indexOf(seed).coerceAtLeast(0) }

        val kept = mutableListOf(ordered[seedIndex])
        // Expand upward.
        for (i in seedIndex - 1 downTo 0) {
            val prev = kept.first()
            if (prev.centerYNorm - ordered[i].centerYNorm > 0.08f) break
            if (isBlurb(ordered[i].text)) break
            kept.add(0, ordered[i])
        }
        // Expand downward.
        for (i in seedIndex + 1 until ordered.size) {
            val prev = kept.last()
            if (ordered[i].centerYNorm - prev.centerYNorm > 0.08f) break
            if (isBlurb(ordered[i].text)) break
            kept.add(ordered[i])
        }
        return kept
    }

    private fun isRejected(text: String): Boolean {
        if (pageOnly.matcher(text).matches()) return true
        if (metaLine.matcher(text).matches()) return true
        if (ingredientLine.matcher(text).find()) return true
        if (isBlurb(text)) return true
        val letters = text.filter { it.isLetter() }
        if (letters.length < 6 && !text.contains('&') && !text.contains("'n'", true)) {
            return true
        }
        if (metaToken.matcher(text).find() && text.count { it == '|' } >= 1) return true
        if (metaToken.matcher(text).find() && letters.length < 24) return true
        return false
    }

    /** Headnote / intro paragraph under the dish title. */
    private fun isBlurb(text: String): Boolean {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size >= 10) return true
        if (text.endsWith('.') || text.endsWith('!') || text.endsWith('?')) {
            if (!isMostlyCaps(text)) return true
        }
        if (blurbStart.matcher(text).find()) return true
        val letters = text.filter { it.isLetter() }
        if (letters.length >= 28) {
            val lower = letters.count { it.isLowerCase() }
            if (lower * 100 / letters.length >= 55) return true
        }
        return false
    }

    private fun isMostlyCaps(text: String): Boolean {
        val letters = text.filter { it.isLetter() }
        if (letters.length < 4) return false
        return letters.count { it.isUpperCase() } * 100 / letters.length >= 80
    }

    private fun isShortConnector(text: String): Boolean {
        val t = text.trim().lowercase(Locale.ROOT)
        return t in setOf("and", "&", "with", "n", "'n'", "’n’")
    }

    private fun finishTitle(raw: String): String {
        var title = normalizeSpaces(raw)
        title = title.replace(
            Regex("(?i)^(serves?\\s*\\d+\\s*\\|?\\s*)+"),
            ""
        ).trim()
        title = stripGluedProse(title)
        return normalizeSpaces(title).take(100)
    }

    /**
     * When ML Kit glues an ALL-CAPS title onto the following sentence on one line,
     * keep only the caps prefix (e.g. "LAMB 'N' MINT BURGERS We're all…").
     */
    private fun stripGluedProse(text: String): String {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size < 4) return text

        fun lettersOf(w: String) = w.filter { it.isLetter() }
        fun isCapsToken(w: String): Boolean {
            val compact = w.replace("'", "").replace("’", "")
            if (compact.equals("&") || compact.equals("n", true)) return true
            val letters = lettersOf(w)
            if (letters.isEmpty()) return false
            return letters.all { it.isUpperCase() }
        }

        var i = 0
        while (i < words.size && isCapsToken(words[i])) i++
        if (i in 2 until words.size) {
            val rest = words.drop(i).joinToString(" ")
            if (isBlurb(rest) || rest.length >= 18) {
                return words.take(i).joinToString(" ")
            }
        }
        return text
    }

    private fun normalizeSpaces(text: String): String =
        text.replace(Regex("\\s+"), " ").trim()

    internal fun compact(text: String): String {
        val folded = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)
            .replace("&", "and")
            .replace("'n'", "and")
            .replace("’n’", "and")
        return folded.replace(Regex("[^a-z0-9]+"), "")
    }
}
