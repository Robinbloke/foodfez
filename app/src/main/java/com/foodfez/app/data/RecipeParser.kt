package com.foodfez.app.data

import java.util.Locale
import java.util.regex.Pattern

/**
 * Turns OCR text into recipe fields:
 * - title line (prefers all-caps / non-ingredient headers) -> name
 * - trailing bare page number (or "| 109") -> reference (page number only)
 * - sourceHint -> source (book / blog / free text)
 * - ingredient tags from the common-tag list
 * - cook time snapped to cooking-time buckets (15/30 min then hours)
 */
object RecipeParser {

    private val pageOnly = Pattern.compile("^\\s*(\\d{1,4})\\s*$")
    private val pageLabeled = Pattern.compile(
        "(?i)\\b(?:page|p\\.?|pg\\.?)\\s*(\\d{1,4})\\b"
    )
    private val pagePipe = Pattern.compile("\\|\\s*(\\d{1,4})\\s*$")
    private val timePattern = Pattern.compile(
        "(?i)\\b(\\d{1,3})\\s*(?:minutes?|mins?|m)\\b|\\b(\\d{1,2})\\s*(?:hours?|hrs?|h)\\b"
    )
    private val prepCookPattern = Pattern.compile(
        "(?i)\\b(?:prep|cook|total)\\s*:?\\s*(\\d{1,3})\\s*(?:minutes?|mins?|m)?\\b"
    )
    // "1 onion, chopped" / "100g rice" / "2 tablespoons oil" / "spray oil"
    private val ingredientLine = Pattern.compile(
        "(?i)^(?:\\d+[\\d\\s./]*\\s*(?:g|kg|ml|l|oz|fl\\s*oz|tbsp|tsp|tablespoons?|teaspoons?|cups?|cloves?|slices?|x)?\\b|spray\\s+oil|salt|pepper|oil)\\b"
    )
    private val instructionStart = Pattern.compile(
        "(?i)^(?:preheat|put|place|mix|add|stir|cook|serve|remove|toss|pour|heat|combine|whisk|bake|fry|boil)\\b"
    )
    private val skipNameHints = listOf(
        "serves", "prep", "cook", "calories", "protein", "ingredients", "method",
        "nutrition", "the main event"
    )

    fun parse(ocrText: String, commonTags: List<String>, sourceHint: String = ""): ParsedRecipe {
        val lines = ocrText
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val name = findName(lines)
        val page = findPageNumber(lines).orEmpty()
        val timeTag = findTimeTag(ocrText)
        val ingredientTags = findIngredientTags(ocrText, commonTags)
        val tags = TagUtils.normalizeTags(ingredientTags + listOfNotNull(timeTag))

        return ParsedRecipe(
            name = name,
            source = sourceHint.trim(),
            reference = page,
            fullText = ocrText.trim(),
            tags = tags
        )
    }

    /**
     * Prefer layout-aware [PageNumberParser] when OCR boxes are available;
     * fall back to the plain-text footer heuristics.
     */
    fun parse(
        ocrText: String,
        lines: List<OcrLine>,
        commonTags: List<String>,
        sourceHint: String = "",
        pageNumberOverride: String? = null
    ): ParsedRecipe {
        val base = parse(ocrText, commonTags, sourceHint)
        val page = pageNumberOverride?.takeIf { it.isNotBlank() }
            ?: PageNumberParser.parse(lines).ifBlank { base.reference }
        return base.copy(reference = page)
    }

    private fun findName(lines: List<String>): String {
        if (lines.isEmpty()) return "Untitled recipe"

        val candidates = lines.mapIndexedNotNull { index, line ->
            val score = titleScore(line) ?: return@mapIndexedNotNull null
            Triple(index, line, score)
        }
        if (candidates.isEmpty()) return lines.first()

        // Prefer strongest title signal; if tied, prefer earlier on the page.
        return candidates.maxWith(
            compareBy<Triple<Int, String, Int>> { it.third }.thenByDescending { -it.first }
        ).second
    }

    private fun titleScore(line: String): Int? {
        val lower = line.lowercase(Locale.getDefault())
        if (pageOnly.matcher(line).matches()) return null
        if (skipNameHints.any { hint -> lower.startsWith(hint) || lower.contains("$hint:") }) return null
        if (ingredientLine.matcher(line).find()) return null
        if (instructionStart.matcher(line).find()) return null
        if (pagePipe.matcher(line).find()) return null

        val letters = line.filter { it.isLetter() }
        if (letters.length < 8) return null

        var score = letters.length
        val upperRatio = letters.count { it.isUpperCase() }.toFloat() / letters.length
        if (upperRatio >= 0.85f && letters.length >= 10) score += 100
        if (line.contains('&') || line.contains(" and ", ignoreCase = true)) score += 10
        if (line.split(Regex("\\s+")).size >= 3) score += 15
        // Short body sentences are weaker title candidates.
        if (line.endsWith('.') && upperRatio < 0.7f) score -= 40
        return score
    }

    private fun findPageNumber(lines: List<String>): String? {
        if (lines.isEmpty()) return null
        val footCandidates = lines.takeLast(minOf(6, lines.size)).asReversed()
        for (line in footCandidates) {
            val pipe = pagePipe.matcher(line)
            if (pipe.find()) return pipe.group(1)
            val labeled = pageLabeled.matcher(line)
            if (labeled.find()) return labeled.group(1)
            val bare = pageOnly.matcher(line)
            if (bare.matches()) return bare.group(1)
        }
        val joined = lines.joinToString("\n")
        val anyPipe = pagePipe.matcher(joined)
        if (anyPipe.find()) return anyPipe.group(1)
        val anyLabeled = pageLabeled.matcher(joined)
        if (anyLabeled.find()) return anyLabeled.group(1)
        return null
    }

    private fun findTimeTag(text: String): String? {
        var minutes = 0

        val prepCook = prepCookPattern.matcher(text)
        while (prepCook.find()) {
            minutes += prepCook.group(1)?.toIntOrNull() ?: 0
        }

        if (minutes == 0) {
            val matcher = timePattern.matcher(text)
            while (matcher.find()) {
                val minGroup = matcher.group(1)
                val hourGroup = matcher.group(2)
                val value = when {
                    minGroup != null -> minGroup.toInt()
                    hourGroup != null -> hourGroup.toInt() * 60
                    else -> null
                }
                if (value != null && value > 0) {
                    minutes = maxOf(minutes, value)
                }
            }
        }

        if (minutes <= 0) return null
        return TagUtils.formatTimeTag(TagUtils.snapCookingMinutes(minutes))
    }

    private fun findIngredientTags(text: String, commonTags: List<String>): List<String> {
        return commonTags.filter { tag -> TagUtils.textContainsTag(text, tag) }
            .map { TagUtils.normalizeTag(it) }
    }

    /** Best-effort source name from a cover / title-page photo. */
    fun parseSourceName(ocrText: String): String {
        return SourceTitleParser.parsePlainText(ocrText)
    }

    fun parseSourceName(lines: List<OcrLine>): String {
        return SourceTitleParser.parse(lines)
    }
}

data class ParsedRecipe(
    val name: String,
    val source: String = "",
    val reference: String,
    val fullText: String,
    val tags: List<String>
)
