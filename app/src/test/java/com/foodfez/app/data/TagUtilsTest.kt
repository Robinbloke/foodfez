package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagUtilsTest {

    @Test
    fun capitalisesTags() {
        assertEquals("Chicken", TagUtils.normalizeTag("chicken"))
        assertEquals("60 Mins", TagUtils.normalizeTag("60 mins"))
        assertEquals("Sweet Potato", TagUtils.normalizeTag("sweet potato"))
    }

    @Test
    fun dedupesCaseInsensitively() {
        assertEquals(
            listOf("Chicken", "Rice"),
            TagUtils.normalizeTags(listOf("chicken", "Chicken", "RICE"))
        )
    }

    @Test
    fun textMatchIsCaseInsensitive() {
        assertTrue(TagUtils.textContainsTag("Cajun STYLE prawns & spicy RICE", "rice"))
        assertFalse(TagUtils.textContainsTag("price list", "rice"))
    }

    @Test
    fun readsTimeTags() {
        assertEquals(60, TagUtils.minutesFromTag("60 Mins"))
        assertEquals(30, TagUtils.recipeMinutes(listOf("Rice", "30 Mins", "Chicken")))
        assertEquals(null, TagUtils.recipeMinutes(listOf("Rice", "Chicken")))
    }

    @Test
    fun listsTimeTagsFirst() {
        assertEquals(
            listOf("30 Mins", "60 Mins", "Chicken", "Rice"),
            TagUtils.withTimeTagsFirst(listOf("Chicken", "60 Mins", "Rice", "30 Mins"))
        )
    }
}
