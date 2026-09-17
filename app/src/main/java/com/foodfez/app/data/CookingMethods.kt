package com.foodfez.app.data

import java.util.Locale

/**
 * Cooking-method filter values and fuzzy text matching
 * (spaces / hyphens / compacted forms, e.g. air fryer, air-fryer, airfryer).
 * Selected methods are stored as recipe tags (same display names).
 */
object CookingMethods {

    const val OTHER = "Other"

    /** Dropdown / filter options, alphabetical. */
    val FILTER_OPTIONS = listOf(
        "Air Fryer",
        "Frying Pan",
        "Grill",
        "Microwave",
        "Other",
        "Oven",
        "Sauce pan",
        "Steaming"
    )

    /** Methods that can be saved on a recipe (excludes filter-only Other). */
    val EDIT_OPTIONS = FILTER_OPTIONS.filterNot { it.equals(OTHER, ignoreCase = true) }

    private val knownWithoutOther = EDIT_OPTIONS

    /** Search terms per method. */
    private val aliases: Map<String, List<String>> = mapOf(
        "Air Fryer" to listOf("air fryer", "air-fryer", "airfryer"),
        "Frying Pan" to listOf(
            "frying pan", "frying-pan", "fryingpan", "fry pan", "fry-pan", "frypan"
        ),
        "Grill" to listOf("grill", "grilled", "grilling"),
        "Microwave" to listOf("microwave", "microwaved", "microwaving"),
        "Oven" to listOf("oven", "ovens"),
        "Sauce pan" to listOf("sauce pan", "sauce-pan", "saucepan"),
        "Steaming" to listOf("steaming", "steamed", "steam")
    )

    /** Lowercase with spaces and hyphens removed. */
    fun compact(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(Regex("""[\s\-_]+"""), "")
    }

    fun canonicalMethod(raw: String): String? {
        val key = raw.trim().lowercase(Locale.ROOT)
        return EDIT_OPTIONS.find { it.lowercase(Locale.ROOT) == key }
    }

    fun isMethodTag(tag: String): Boolean = canonicalMethod(tag) != null

    fun withoutMethodTags(tags: Iterable<String>): List<String> {
        return tags.filterNot { isMethodTag(it) }
    }

    /** Explicit method tag on the recipe, if any. */
    fun methodFromTags(tags: Iterable<String>): String? {
        return tags.firstNotNullOfOrNull { canonicalMethod(it) }
    }

    /** Replace any method tag with [method], or drop method tags when null. */
    fun withCookingMethod(tags: Iterable<String>, method: String?): List<String> {
        val rest = withoutMethodTags(tags)
        val canonical = method?.let { canonicalMethod(it) }
        return if (canonical == null) {
            TagUtils.normalizeTags(rest)
        } else {
            TagUtils.normalizeTags(listOf(canonical) + rest)
        }
    }

    fun textMentionsMethod(text: String, method: String): Boolean {
        if (method.equals(OTHER, ignoreCase = true)) return false
        val haystack = compact(text)
        if (haystack.isEmpty()) return false
        val needles = aliases[method] ?: listOf(method)
        return needles.any { needle ->
            val key = compact(needle)
            key.isNotEmpty() && haystack.contains(key)
        }
    }

    fun recipeSearchBlob(recipe: Recipe): String {
        return buildString {
            append(recipe.fullText)
            append('\n')
            append(recipe.name)
            append('\n')
            recipe.effectiveTags().forEach { tag ->
                append(tag)
                append('\n')
            }
        }
    }

    fun recipeMentionsMethod(recipe: Recipe, method: String): Boolean {
        methodFromTags(recipe.effectiveTags())?.let { stored ->
            return stored.equals(method, ignoreCase = true)
        }
        return textMentionsMethod(recipeSearchBlob(recipe), method)
    }

    /** null selected = any method. */
    fun recipeMatchesFilter(recipe: Recipe, selectedMethod: String?): Boolean {
        if (selectedMethod.isNullOrBlank()) return true
        if (selectedMethod.equals(OTHER, ignoreCase = true)) {
            methodFromTags(recipe.effectiveTags())?.let { return false }
            return knownWithoutOther.none { textMentionsMethod(recipeSearchBlob(recipe), it) }
        }
        return recipeMentionsMethod(recipe, selectedMethod)
    }
}
