package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CookingMethodsTest {

    @Test
    fun optionsAreAlphabetical() {
        assertTrue(
            CookingMethods.FILTER_OPTIONS == CookingMethods.FILTER_OPTIONS.sorted()
        )
    }

    @Test
    fun compactStripsSpacesAndHyphens() {
        assertTrue(CookingMethods.compact("Air Fryer") == "airfryer")
        assertTrue(CookingMethods.compact("air-fryer") == "airfryer")
        assertTrue(CookingMethods.compact("airfryer") == "airfryer")
        assertTrue(CookingMethods.compact("Sauce pan") == "saucepan")
    }

    @Test
    fun matchesAirFryerVariants() {
        assertTrue(CookingMethods.textMentionsMethod("Cook in the air fryer for 12 mins", "Air Fryer"))
        assertTrue(CookingMethods.textMentionsMethod("Use an air-fryer basket", "Air Fryer"))
        assertTrue(CookingMethods.textMentionsMethod("Preheat airfryer to 180C", "Air Fryer"))
        assertFalse(CookingMethods.textMentionsMethod("Bake in the oven", "Air Fryer"))
    }

    @Test
    fun matchesSaucePanAndFryingPan() {
        assertTrue(CookingMethods.textMentionsMethod("Heat oil in a saucepan", "Sauce pan"))
        assertTrue(CookingMethods.textMentionsMethod("sauce-pan over medium heat", "Sauce pan"))
        assertTrue(CookingMethods.textMentionsMethod("Fry in a frying pan", "Frying Pan"))
        assertTrue(CookingMethods.textMentionsMethod("use a frypan", "Frying Pan"))
    }

    @Test
    fun matchesGrillSteamingOvenMicrowave() {
        assertTrue(CookingMethods.textMentionsMethod("Finish under the grill", "Grill"))
        assertTrue(CookingMethods.textMentionsMethod("Grilling for 5 minutes", "Grill"))
        assertTrue(CookingMethods.textMentionsMethod("Steam the vegetables", "Steaming"))
        assertTrue(CookingMethods.textMentionsMethod("Steaming works well", "Steaming"))
        assertTrue(CookingMethods.textMentionsMethod("Bake in a hot oven", "Oven"))
        assertTrue(CookingMethods.textMentionsMethod("Microwave on high", "Microwave"))
    }

    @Test
    fun matchesSlowCookerVariants() {
        assertTrue(CookingMethods.textMentionsMethod("Cook in a slow cooker for 6 hours", "Slow Cooker"))
        assertTrue(CookingMethods.textMentionsMethod("Use a slow-cooker liner", "Slow Cooker"))
        assertTrue(CookingMethods.textMentionsMethod("Crock pot on low", "Slow Cooker"))
        assertTrue(CookingMethods.isMethodTag("Slow Cooker"))
        assertTrue(CookingMethods.FILTER_MENU_OPTIONS.contains("Slow Cooker"))
        assertTrue(CookingMethods.EDIT_OPTIONS.contains("Slow Cooker"))
        assertEquals("Slow Cooker", CookingMethods.canonicalMethod("crockpot"))
    }

    @Test
    fun matchesPressureCookerVariants() {
        assertTrue(
            CookingMethods.textMentionsMethod("Cook in a pressure cooker for 20 mins", "Pressure Cooker")
        )
        assertTrue(CookingMethods.textMentionsMethod("Use a pressure-cooker lid", "Pressure Cooker"))
        assertTrue(CookingMethods.textMentionsMethod("Instant Pot on high", "Pressure Cooker"))
        assertTrue(CookingMethods.isMethodTag("Pressure Cooker"))
        assertTrue(CookingMethods.FILTER_MENU_OPTIONS.contains("Pressure Cooker"))
        assertTrue(CookingMethods.EDIT_OPTIONS.contains("Pressure Cooker"))
        assertEquals("Pressure Cooker", CookingMethods.canonicalMethod("instantpot"))
    }

    @Test
    fun noneMeansNoMethodTag() {
        val recipe = Recipe(
            id = "1",
            name = "Salad",
            fullText = "Toss leaves with dressing and serve cold.",
            imageFileName = "1.jpg"
        )
        assertTrue(CookingMethods.recipeMatchesFilter(recipe, "None"))
        assertTrue(CookingMethods.recipeMatchesFilter(recipe, "Other"))
        assertFalse(CookingMethods.recipeMatchesFilter(recipe, "Oven"))
        assertTrue(CookingMethods.FILTER_MENU_OPTIONS.contains("None"))
        assertFalse(CookingMethods.FILTER_MENU_OPTIONS.contains("Other"))

        val ovenTagged = recipe.copy(customTags = listOf("Oven"))
        assertFalse(CookingMethods.recipeMatchesFilter(ovenTagged, "None"))
        assertTrue(CookingMethods.recipeMatchesFilter(ovenTagged, "Oven"))
    }

    @Test
    fun storesAndReplacesMethodTags() {
        assertTrue(CookingMethods.isMethodTag("Air Fryer"))
        assertFalse(CookingMethods.isMethodTag("Chicken"))
        assertEquals(
            listOf("Oven", "Chicken"),
            CookingMethods.withCookingMethod(listOf("Chicken", "Grill"), "Oven")
        )
        assertEquals(
            listOf("Chicken"),
            CookingMethods.withCookingMethod(listOf("Chicken", "Oven"), null)
        )
        assertEquals(
            "Oven",
            CookingMethods.methodFromTags(listOf("Chicken", "Oven", "60 Mins"))
        )
    }

    @Test
    fun filterIgnoresBodyTextWithoutMethodTag() {
        val recipe = Recipe(
            id = "1",
            name = "Cajun style prawns",
            fullText = "Cook in the microwave for 2 minutes.",
            imageFileName = "1.jpg"
        )
        assertFalse(CookingMethods.recipeMatchesFilter(recipe, "Microwave"))
        assertTrue(CookingMethods.recipeMatchesFilter(recipe, "None"))
        assertTrue(CookingMethods.recipeMatchesFilter(recipe, setOf("Microwave", "None")))
    }

    @Test
    fun filterUsesOnlyExplicitMethodTag() {
        val recipe = Recipe(
            id = "1",
            name = "Dish",
            fullText = "Cook in the microwave for 2 minutes.",
            imageFileName = "1.jpg",
            customTags = listOf("Oven")
        )
        assertTrue(CookingMethods.recipeMatchesFilter(recipe, "Oven"))
        assertFalse(CookingMethods.recipeMatchesFilter(recipe, "Microwave"))
        assertFalse(CookingMethods.recipeMatchesFilter(recipe, "None"))
    }
}
