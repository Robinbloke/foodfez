package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeTagPersistenceTest {

    @Test
    fun customTagsSurviveAutoRefresh() {
        val recipe = Recipe(
            id = "1",
            name = "Curry",
            tags = listOf("Chicken", "Rice", "60 Mins"),
            customTags = listOf("Favourite"),
            excludedTags = listOf("Rice"),
            imageFileName = "1.jpg"
        )

        assertEquals(listOf("Chicken", "60 Mins", "Favourite"), recipe.effectiveTags())

        val rescanned = recipe.copy(tags = listOf("Chicken", "Rice", "Curry", "60 Mins"))
        assertEquals(listOf("Chicken", "Curry", "60 Mins", "Favourite"), rescanned.effectiveTags())
        assertTrue(TagUtils.containsTag(rescanned.customTags, "Favourite"))
        assertFalse(TagUtils.containsTag(rescanned.effectiveTags(), "Rice"))
    }

    @Test
    fun withSelectedTagsSplitsCustomAndExcluded() {
        val recipe = Recipe(
            id = "1",
            name = "Curry",
            tags = listOf("Chicken", "Rice"),
            imageFileName = "1.jpg"
        ).withSelectedTags(listOf("Chicken", "Favourite"))

        assertEquals(listOf("Chicken", "Rice"), recipe.tags)
        assertEquals(listOf("Favourite"), recipe.customTags)
        assertEquals(listOf("Rice"), recipe.excludedTags)
        assertEquals(listOf("Chicken", "Favourite"), recipe.effectiveTags())
    }
}
