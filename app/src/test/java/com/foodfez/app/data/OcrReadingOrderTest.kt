package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrReadingOrderTest {

    private fun line(
        text: String,
        x: Float,
        y: Float,
        span: Float = 0.012f
    ): OcrLine {
        return OcrLine(
            text = text,
            height = 24,
            width = text.length * 10,
            centerXNorm = x,
            centerYNorm = y,
            topNorm = y - span / 2f,
            bottomNorm = y + span / 2f
        )
    }

    @Test
    fun twoColumnCookbookReadsLeftColumnBeforeRight() {
        // Simulate ML Kit emitting lines in a zigzag / mixed order.
        val lines = listOf(
            line("THICC CHICKEN", 0.65f, 0.12f),
            line("15 cherry tomatoes,", 0.18f, 0.20f),
            line("It seems like Paul is determined", 0.62f, 0.22f),
            line("halved", 0.18f, 0.23f),
            line("in each of our books", 0.62f, 0.26f),
            line("4 chicken breasts", 0.18f, 0.28f),
            line("70g (2oz) plain flour", 0.18f, 0.33f),
            line("Preheat the oven to 140°C", 0.62f, 0.55f),
            line("4 cloves of garlic, crushed", 0.18f, 0.38f),
            line("150ml (5fl oz) vegetable stock", 0.18f, 0.43f),
            line("150g natural yoghurt", 0.18f, 0.48f),
            line("1 teaspoon tomato purée", 0.18f, 0.53f),
            line("1 tablespoon mixed herbs", 0.18f, 0.58f),
            line("1 teaspoon dried chilli flakes", 0.18f, 0.63f),
            line("100g sun-dried tomatoes, drained and chopped", 0.18f, 0.68f),
            line("fresh basil leaves", 0.18f, 0.73f),
            line("30g (1oz) Parmesan cheese, grated", 0.18f, 0.78f)
        ).shuffled()

        val fullText = OcrReadingOrder.toFullText(lines)
        val yoghurtAt = fullText.indexOf("yoghurt")
        val preheatAt = fullText.indexOf("Preheat")
        assertTrue("ingredients should appear before method:\n$fullText", yoghurtAt >= 0 && preheatAt > yoghurtAt)

        val items = IngredientsParser.parsePlainText(fullText)
        assertEquals(
            "expected 12 ingredients from column-ordered text, got ${items.size}:\n" +
                items.mapIndexed { i, s -> "  ${i + 1}. $s" }.joinToString("\n"),
            12,
            items.size
        )
    }

    @Test
    fun singleColumnUnchangedOrderByY() {
        val lines = listOf(
            line("1 onion", 0.3f, 0.2f),
            line("2 eggs", 0.3f, 0.3f),
            line("Mix well", 0.3f, 0.5f)
        )
        val text = OcrReadingOrder.toFullText(lines)
        assertEquals("1 onion\n2 eggs\nMix well", text)
    }
}
