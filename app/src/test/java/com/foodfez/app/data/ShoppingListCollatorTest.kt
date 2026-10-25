package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingListCollatorTest {

    @Test
    fun mergesMatchingChickenBreasts() {
        val items = ShoppingListCollator.collate(
            listOf("1 chicken breast", "1 chicken breast")
        )
        assertEquals(1, items.size)
        assertEquals("2 chicken breasts", items[0].label)
    }

    @Test
    fun mergesWeightsWithSameUnitAndName() {
        val items = ShoppingListCollator.collate(
            listOf("100g plain flour", "50g plain flour")
        )
        assertEquals(1, items.size)
        assertTrue(items[0].label.contains("150"))
        assertTrue(items[0].label.contains("plain flour"))
    }

    @Test
    fun keepsDistinctIngredientsSeparate() {
        val items = ShoppingListCollator.collate(
            listOf("1 onion", "2 cloves garlic", "1 onion")
        )
        assertEquals(2, items.size)
        assertEquals("2 onions", items[0].label)
        assertTrue(items[1].label.contains("garlic"))
    }

    @Test
    fun stableKeysSurvivePluralForm() {
        val a = ShoppingListCollator.collate(listOf("1 chicken breast")).single()
        val b = ShoppingListCollator.collate(listOf("2 chicken breasts")).single()
        assertEquals(a.key, b.key)
    }
}
