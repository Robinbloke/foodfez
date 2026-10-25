package com.foodfez.app.data

import java.util.regex.Pattern

/**
 * Turns OCR text into recipe fields:
 * - dish title via [RecipeTitleParser] (top-third layout when boxes available)
 * - trailing bare page number (or "| 109") -> reference (page number only)
 * - sourceHint -> source (book / blog / free text)
 * - ingredient tags from the common-tag list (matched against the ingredients
 *   list only — not the method / intro prose)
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

    fun parse(
        ocrText: String,
        commonTags: List<String>,
        sourceHint: String = "",
        ingredients: List<String> = emptyList()
    ): ParsedRecipe {
        val lines = ocrText
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val name = RecipeTitleParser.parsePlainText(ocrText).ifBlank {
            lines.firstOrNull() ?: "Untitled recipe"
        }
        val page = findPageNumber(lines).orEmpty()
        val timeTag = findTimeTag(ocrText)
        val ingredientLines = ingredients.ifEmpty {
            IngredientsParser.parsePlainText(ocrText)
        }
        val ingredientTags = findIngredientTags(ingredientLines, commonTags)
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
     * Prefer layout-aware title + page parsers when OCR boxes are available;
     * fall back to plain-text heuristics.
     */
    fun parse(
        ocrText: String,
        lines: List<OcrLine>,
        commonTags: List<String>,
        sourceHint: String = "",
        pageNumberOverride: String? = null,
        ingredients: List<String> = emptyList()
    ): ParsedRecipe {
        val layoutIngredients = ingredients.ifEmpty {
            IngredientsParser.parse(lines)
        }
        val base = parse(ocrText, commonTags, sourceHint, ingredients = layoutIngredients)
        val layoutName = RecipeTitleParser.parse(lines).ifBlank { base.name }
        val page = pageNumberOverride?.takeIf { it.isNotBlank() }
            ?: PageNumberParser.parse(lines).ifBlank { base.reference }
        return base.copy(name = layoutName, reference = page)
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

    private fun findIngredientTags(
        ingredientLines: List<String>,
        commonTags: List<String>
    ): List<String> {
        if (ingredientLines.isEmpty()) return emptyList()
        val haystack = ingredientLines.joinToString("\n")
        return commonTags.filter { tag -> TagUtils.textContainsTag(haystack, tag) }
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
