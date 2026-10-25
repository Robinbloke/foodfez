package com.foodfez.app.data

data class Recipe(
    val id: String,
    val name: String,
    /** Book, blog, or free-text origin. */
    val source: String = "",
    /** Page number only. */
    val reference: String = "",
    val fullText: String = "",
    /**
     * Ingredient lines from layout-aware OCR (left column). Preferred on the
     * details screen when non-empty; otherwise [fullText] is parsed live.
     */
    val ingredients: List<String> = emptyList(),
    /** Tags detected from OCR / common-tag matching. Refreshed by rescan. */
    val tags: List<String> = emptyList(),
    /** User-added tags. Kept across rescans. */
    val customTags: List<String> = emptyList(),
    /** Auto tags the user removed. Kept across rescans so they are not reapplied. */
    val excludedTags: List<String> = emptyList(),
    val imageFileName: String,
    /** Optional picture of the finished dish for list thumbnails (`food-pic/`). */
    val foodPicFileName: String? = null,
    val favourite: Boolean = false,
    /** When true, this recipe contributes ingredients to the shopping list. */
    val shopping: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    /** Prefer stored layout ingredients; otherwise parse [fullText]. */
    fun ingredientLines(): List<String> {
        if (ingredients.isNotEmpty()) return ingredients
        return IngredientsParser.parsePlainText(fullText)
    }

    fun effectiveTags(): List<String> {
        val keptAuto = tags.filterNot { TagUtils.containsTag(excludedTags, it) }
        return TagUtils.withTimeTagsFirst(TagUtils.normalizeTags(keptAuto + customTags))
    }

    fun withSelectedTags(selected: Iterable<String>): Recipe {
        val selectedNorm = TagUtils.normalizeTags(selected)
        val custom = selectedNorm.filterNot { TagUtils.containsTag(tags, it) }
        val excluded = tags.filterNot { TagUtils.containsTag(selectedNorm, it) }
        return copy(
            customTags = TagUtils.normalizeTags(custom),
            excludedTags = TagUtils.normalizeTags(excluded)
        )
    }

    fun displayReferenceLine(titleStyle: TitleDisplayStyle = TitleDisplayStyle.AS_ENTERED): String {
        val shownSource = TitleDisplay.format(source, titleStyle)
        return when {
            shownSource.isNotBlank() && reference.isNotBlank() -> "$shownSource · p. $reference"
            shownSource.isNotBlank() -> shownSource
            reference.isNotBlank() -> "p. $reference"
            else -> ""
        }
    }
}

data class CommonTagsConfig(
    val tags: List<String> = DEFAULT_COMMON_TAGS
)

val DEFAULT_COMMON_TAGS = listOf(
    "Chicken",
    "Beef",
    "Salmon",
    "Rice",
    "Potato",
    "Pasta"
)
