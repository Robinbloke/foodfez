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
        assertEquals("4 Hours", TagUtils.normalizeTag("4 hours"))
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
    fun foodFollowedByStockDoesNotMatch() {
        assertFalse(TagUtils.textContainsTag("150ml chicken stock", "chicken"))
        assertFalse(TagUtils.textContainsTag("beef stock cubes", "beef"))
        assertTrue(TagUtils.textContainsTag("4 chicken breasts", "chicken"))
        assertTrue(
            TagUtils.textContainsTag(
                "150ml chicken stock\n4 chicken breasts",
                "chicken"
            )
        )
    }

    @Test
    fun readsTimeTags() {
        assertEquals(60, TagUtils.minutesFromTag("60 Mins"))
        assertEquals(15, TagUtils.minutesFromTag("15 Mins"))
        assertEquals(240, TagUtils.minutesFromTag("4 Hours"))
        assertEquals(30, TagUtils.recipeMinutes(listOf("Rice", "30 Mins", "Chicken")))
        assertEquals(null, TagUtils.recipeMinutes(listOf("Rice", "Chicken")))
    }

    @Test
    fun snapsCookingMinutesToBuckets() {
        assertEquals(15, TagUtils.snapCookingMinutes(1))
        assertEquals(15, TagUtils.snapCookingMinutes(15))
        assertEquals(30, TagUtils.snapCookingMinutes(16))
        assertEquals(45, TagUtils.snapCookingMinutes(33))
        assertEquals(60, TagUtils.snapCookingMinutes(60))
        assertEquals(90, TagUtils.snapCookingMinutes(61))
        assertEquals(180, TagUtils.snapCookingMinutes(180))
        assertEquals(240, TagUtils.snapCookingMinutes(181))
        assertEquals(360, TagUtils.snapCookingMinutes(400))
    }

    @Test
    fun formatsHourLabels() {
        assertEquals("45 Mins", TagUtils.formatCookingTimeLabel(45))
        assertEquals("4 Hours", TagUtils.formatCookingTimeLabel(240))
        assertEquals("4 Hours", TagUtils.formatTimeTag(240))
    }

    @Test
    fun replacesCookingTimeInTagSet() {
        assertEquals(
            listOf("45 Mins", "Chicken", "Rice"),
            TagUtils.withCookingTimeMinutes(listOf("Chicken", "60 Mins", "Rice"), 45)
        )
        assertEquals(
            listOf("Chicken", "Rice"),
            TagUtils.withCookingTimeMinutes(listOf("Chicken", "60 Mins", "Rice"), null)
        )
    }

    @Test
    fun listsTimeTagsFirst() {
        assertEquals(
            listOf("30 Mins", "60 Mins", "Chicken", "Rice"),
            TagUtils.withTimeTagsFirst(listOf("Chicken", "60 Mins", "Rice", "30 Mins"))
        )
    }
}
