package com.foodfez.app.data

data class TagGroup(
    val id: String,
    val name: String,
    val tags: List<String> = emptyList()
)

data class TagGroupsConfig(
    val groups: List<TagGroup> = emptyList()
)

object TagGroups {
    val DEFAULT: List<TagGroup> = listOf(
        TagGroup(
            id = "meat",
            name = "Meat",
            tags = listOf("Chicken", "Beef", "Salmon")
        ),
        TagGroup(
            id = "sides",
            name = "Sides",
            tags = listOf("Rice", "Potato", "Pasta")
        )
    )

    fun normalize(groups: List<TagGroup>): List<TagGroup> {
        val seenIds = linkedSetOf<String>()
        val usedTags = linkedSetOf<String>()
        val result = mutableListOf<TagGroup>()
        for (group in groups) {
            val name = TagUtils.normalizeTag(group.name)
            if (name.isEmpty()) continue
            val id = group.id.trim().ifBlank { name.lowercase() }
            if (!seenIds.add(id.lowercase())) continue
            val members = TagUtils.normalizeTags(group.tags).filter { tag ->
                usedTags.add(tag.lowercase())
            }
            result.add(TagGroup(id = id, name = name, tags = members))
        }
        return result.sortedBy { it.name.lowercase() }
    }

    /** Common tags not assigned to any group. */
    fun ungrouped(commonTags: List<String>, groups: List<TagGroup>): List<String> {
        val grouped = groups.flatMap { it.tags }.map { it.lowercase() }.toSet()
        return TagUtils.normalizeTags(commonTags).filter { it.lowercase() !in grouped }
    }

    /**
     * Recipe matches if every selected leaf tag is present, and every selected
     * group has at least one of its member tags on the recipe.
     */
    fun matchesFilters(
        recipeTags: Iterable<String>,
        selectedTags: Iterable<String>,
        selectedGroups: Iterable<TagGroup>
    ): Boolean {
        val leavesOk = selectedTags.none() ||
            selectedTags.all { TagUtils.containsTag(recipeTags, it) }
        if (!leavesOk) return false
        return selectedGroups.all { group ->
            group.tags.any { TagUtils.containsTag(recipeTags, it) }
        }
    }
}
