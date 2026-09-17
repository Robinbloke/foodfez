package com.foodfez.app.data

import java.util.Locale

/**
 * Cooking-method tags and list filtering.
 * Filter matches only the explicit Method tag on a recipe (not OCR/body text).
 * Alias helpers remain for recognizing method names with spaces/hyphens.
 */
object CookingMethods {

    const val OTHER = "Other"

    /** Methods shown in the list filter menu (order as displayed). */
    val FILTER_MENU_OPTIONS = listOf(
        "Air Fryer",
        "Grill",
        "Microwave",
        "Oven",
        "Sauce pan",
        "Steaming",
        "Other"
    )

    /** All methods that can be saved on a recipe (includes Frying Pan for edit). */
    val EDIT_OPTIONS = listOf(
        "Air Fryer",
        "Frying Pan",
        "Grill",
        "Microwave",
        "Oven",
        "Sauce pan",
        "Steaming"
    )

    /** @deprecated Use FILTER_MENU_OPTIONS; kept for older alphabetical lists. */
    val FILTER_OPTIONS = (FILTER_MENU_OPTIONS).sorted()

    /** Search terms per method (for compact/alias recognition). */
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

    fun displayLabel(method: String): String {
        return if (method.equals("Sauce pan", ignoreCase = true)) "Saucepan" else method
    }

    fun canonicalMethod(raw: String): String? {
        val key = compact(raw)
        return EDIT_OPTIONS.find { compact(it) == key }
            ?: FILTER_MENU_OPTIONS.find {
                !it.equals(OTHER, ignoreCase = true) && compact(it) == key
            }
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

    /**
     * List filter: only the Method tag counts.
     * "Other" means no Method tag is set. Body/OCR text is ignored.
     */
    fun recipeMatchesFilter(recipe: Recipe, selectedMethod: String?): Boolean {
        if (selectedMethod.isNullOrBlank()) return true
        val stored = methodFromTags(recipe.effectiveTags())
        if (selectedMethod.equals(OTHER, ignoreCase = true)) {
            return stored == null
        }
        return stored != null && stored.equals(selectedMethod, ignoreCase = true)
    }

    /** Empty set = any method. Otherwise match if any selected method matches. */
    fun recipeMatchesFilter(recipe: Recipe, selectedMethods: Set<String>): Boolean {
        if (selectedMethods.isEmpty()) return true
        return selectedMethods.any { recipeMatchesFilter(recipe, it) }
    }
}
