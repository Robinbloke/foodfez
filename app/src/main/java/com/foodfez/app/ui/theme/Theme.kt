package com.foodfez.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val FezRed = Color(0xFFC23B22)
private val FezLeaf = Color(0xFF2F6B4F)
private val FezCream = Color(0xFFFFF8F0)
private val FezInk = Color(0xFF1F1A17)
private val FezGold = Color(0xFFF4C430)

private val FoodFezColors = lightColorScheme(
    primary = FezRed,
    onPrimary = Color.White,
    secondary = FezLeaf,
    onSecondary = Color.White,
    tertiary = FezGold,
    background = FezCream,
    onBackground = FezInk,
    surface = Color.White,
    onSurface = FezInk,
    surfaceVariant = Color(0xFFF0E6DA),
    onSurfaceVariant = FezInk
)

@Composable
fun FoodFezTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FoodFezColors,
        content = content
    )
}
