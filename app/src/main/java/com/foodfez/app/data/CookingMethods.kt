package com.foodfez.app.data

import java.util.Locale

/**
 * Cooking-method tags and list filtering.
 * Filter matches only the explicit Method tag on a recipe (not OCR/body text).
 * Alias helpers remain for recognizing method names with spaces/hyphens.
 */
object CookingMethods {

    /** Filter value: recipes with no Method tag. */
    const val NONE = "None"

    /** Legacy filter alias for [NONE]. */
    const val OTHER = "Other"

    /** Methods shown in the list filter menu (order as displayed). */
    val FILTER_MENU_OPTIONS = listOf(
        "Air Fryer",
        "Frying Pan",
        "Grill",
        "Microwave",
        "Oven",
        "Pressure Cooker",
        "Sauce pan",
        "Slow Cooker",
        "Steaming",
        NONE
    )

    /** All methods that can be saved on a recipe. */
    val EDIT_OPTIONS = listOf(
        "Air Fryer",
        "Frying Pan",
        "Grill",
        "Microwave",
        "Oven",
        "Pressure Cooker",
        "Sauce pan",
        "Slow Cooker",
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
        "Pressure Cooker" to listOf(
            "pressure cooker",
            "pressure-cooker",
            "pressurecooker",
            "instant pot",
            "instant-pot",
            "instantpot"
        ),
        "Sauce pan" to listOf("sauce pan", "sauce-pan", "saucepan"),
        "Slow Cooker" to listOf(
            "slow cooker", "slow-cooker", "slowcooker", "crock pot", "crock-pot", "crockpot"
        ),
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

    fun isNoMethodFilter(method: String): Boolean {
        return method.equals(NONE, ignoreCase = true) ||
            method.equals(OTHER, ignoreCase = true)
    }

    fun canonicalMethod(raw: String): String? {
        val key = compact(raw)
        if (key.isEmpty()) return null
        if (isNoMethodFilter(raw)) return null
        EDIT_OPTIONS.find { compact(it) == key }?.let { return it }
        FILTER_MENU_OPTIONS.find {
            !isNoMethodFilter(it) && compact(it) == key
        }?.let { return it }
        for ((canonical, needles) in aliases) {
            if (needles.any { compact(it) == key }) return canonical
        }
        return null
    }

    fun isMethodTag(tag: String): Boolean = canonicalMethod(tag) != null

    fun withoutMethodTags(tags: Iterable<String>): List<String> {
        return tags.filterNot { isMethodTag(it) }
    }

    /** Explicit method tag on the recipe, if any. */
    fun methodFromTags(tags: Iterable<String>): String? {
        return tags.firstNotNullOfOrNull { canonicalMethod(it) }
    }

    /** Replace any method tag with [method], or drop method tags when null / None. */
    fun withCookingMethod(tags: Iterable<String>, method: String?): List<String> {
        val rest = withoutMethodTags(tags)
        if (method == null || isNoMethodFilter(method)) {
            return TagUtils.normalizeTags(rest)
        }
        val canonical = canonicalMethod(method) ?: return TagUtils.normalizeTags(rest)
        return TagUtils.normalizeTags(listOf(canonical) + rest)
    }

    fun textMentionsMethod(text: String, method: String): Boolean {
        if (isNoMethodFilter(method)) return false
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
     * [NONE] / [OTHER] means no Method tag is set. Body/OCR text is ignored.
     */
    fun recipeMatchesFilter(recipe: Recipe, selectedMethod: String?): Boolean {
        if (selectedMethod.isNullOrBlank()) return true
        val stored = methodFromTags(recipe.effectiveTags())
        if (isNoMethodFilter(selectedMethod)) {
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
