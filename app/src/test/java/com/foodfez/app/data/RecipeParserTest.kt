package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeParserTest {

    @Test
    fun parsesSampleCookbookPage() {
        val ocr = """
            SERVES: 4
            PREP: 15 MINS
            COOK: 18 MINS
            CALORIES: 226
            PROTEIN: 11G
            CAJUN STYLE PRAWNS & SPICY RICE
            1 onion, chopped
            300g long-grain rice
            150g cooked king prawns
            Preheat the air fryer to 180°C.
            Serve immediately.
            THE MAIN EVENT: MEAT AND FISH | 109
        """.trimIndent()

        val parsed = RecipeParser.parse(
            ocrText = ocr,
            commonTags = listOf("Chicken", "Beef", "Salmon", "Rice", "Potato", "Pasta"),
            sourceHint = "Air Fryer Cookbook"
        )

        assertEquals("CAJUN STYLE PRAWNS & SPICY RICE", parsed.name)
        assertEquals("Air Fryer Cookbook", parsed.source)
        assertEquals("109", parsed.reference)
        assertTrue(parsed.tags.contains("Rice"))
        assertTrue(parsed.tags.contains("45 Mins"))
    }

    @Test
    fun tagsComeFromIngredientsNotMethodProse() {
        val ocr = """
            CHICKEN SURPRISE
            150ml chicken stock
            1 onion, chopped
            Preheat and serve with leftover chicken from yesterday.
            page 12
        """.trimIndent()

        val parsed = RecipeParser.parse(
            ocrText = ocr,
            commonTags = listOf("Chicken", "Beef", "Salmon", "Rice"),
            ingredients = listOf("150ml chicken stock", "1 onion, chopped")
        )

        assertTrue("Chicken must not tag from stock alone: ${parsed.tags}", "Chicken" !in parsed.tags)
    }

    @Test
    fun tagsChickenFromBreastNotStock() {
        val parsed = RecipeParser.parse(
            ocrText = "CHICKEN PIE\nmethod mentions chicken\npage 1",
            commonTags = listOf("Chicken", "Beef"),
            ingredients = listOf("150ml chicken stock", "4 chicken breasts")
        )
        assertTrue(parsed.tags.contains("Chicken"))
    }

    @Test
    fun prefersTitleWhenIngredientsAppearFirst() {
        val ocr = """
            SERVES: 4 PREP: 15 MINS COOK: 18 MINS
            1 onion, chopped
            1 green pepper, chopped
            100g frozen sweetcorn, defrosted
            1 green chilli, finely chopped
            2 cloves of garlic, finely chopped
            spray oil
            2 tablespoons Cajun seasoning
            300g long-grain rice
            CAJUN STYLE PRAWNS & SPICY RICE
            Long time readers will know we've been on quite the journey with prawns.
            Preheat the air fryer to 180°C.
            THE MAIN EVENT: MEAT AND FISH | 109
        """.trimIndent()

        val parsed = RecipeParser.parse(
            ocrText = ocr,
            commonTags = listOf("Chicken", "Beef", "Salmon", "Rice", "Potato", "Pasta")
        )

        assertEquals("CAJUN STYLE PRAWNS & SPICY RICE", parsed.name)
        assertEquals("109", parsed.reference)
        assertEquals("", parsed.source)
    }
}
