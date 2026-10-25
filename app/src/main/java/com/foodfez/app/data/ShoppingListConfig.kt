package com.foodfez.app.data

/** Persisted checkbox state for the collated shopping list. */
data class ShoppingListConfig(
    val checkedKeys: List<String> = emptyList()
)
