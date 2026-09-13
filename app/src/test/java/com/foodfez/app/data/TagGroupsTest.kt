package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagGroupsTest {

    @Test
    fun ungroupedExcludesMembers() {
        val groups = listOf(
            TagGroup(id = "meat", name = "Meat", tags = listOf("Chicken", "Beef"))
        )
        assertEquals(
            listOf("Rice"),
            TagGroups.ungrouped(listOf("Chicken", "Beef", "Rice"), groups)
        )
    }

    @Test
    fun normalizeDropsDuplicateTagAcrossGroups() {
        val cleaned = TagGroups.normalize(
            listOf(
                TagGroup(id = "a", name = "Meat", tags = listOf("chicken", "beef")),
                TagGroup(id = "b", name = "Other", tags = listOf("Chicken", "Rice"))
            )
        )
        assertEquals(listOf("Chicken", "Beef"), cleaned[0].tags)
        assertEquals(listOf("Rice"), cleaned[1].tags)
    }

    @Test
    fun groupFilterIsOrWithinAndAcross() {
        val meat = TagGroup(id = "meat", name = "Meat", tags = listOf("Chicken", "Beef"))
        val sides = TagGroup(id = "sides", name = "Sides", tags = listOf("Rice", "Pasta"))
        assertTrue(
            TagGroups.matchesFilters(
                recipeTags = listOf("Chicken", "Rice"),
                selectedTags = emptyList(),
                selectedGroups = listOf(meat)
            )
        )
        assertFalse(
            TagGroups.matchesFilters(
                recipeTags = listOf("Chicken"),
                selectedTags = emptyList(),
                selectedGroups = listOf(meat, sides)
            )
        )
        assertTrue(
            TagGroups.matchesFilters(
                recipeTags = listOf("Beef", "Pasta"),
                selectedTags = listOf("Pasta"),
                selectedGroups = listOf(meat)
            )
        )
    }
}
