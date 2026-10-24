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

    @Test
    fun thiccChickenLayoutFixtureYieldsTwelveIngredients() {
        val lines = loadThiccLayoutLines()
        val left = OcrReadingOrder.ingredientColumnLines(lines)
        assertTrue("left column should have ingredient lines, got ${left.size}", left.size >= 12)

        val items = IngredientsParser.parse(left)
        assertEquals(
            "expected ~12 ingredients from left column, got ${items.size}:\n" +
                items.mapIndexed { i, s -> "  ${i + 1}. $s" }.joinToString("\n"),
            12,
            items.size
        )
        assertTrue(items.any { it.contains("cherry", ignoreCase = true) })
        assertTrue(items.any { it.contains("Parmesan", ignoreCase = true) })
        assertTrue(items.any { it.contains("yoghurt", ignoreCase = true) })
    }

    private fun loadThiccLayoutLines(): List<OcrLine> {
        val stream = javaClass.classLoader!!.getResourceAsStream("thicc_layout_lines.json")
            ?: error("missing test resource thicc_layout_lines.json")
        val json = stream.bufferedReader().use { it.readText() }
        // Lightweight parse — avoid pulling Gson into unit tests.
        val objects = Regex("""\{[^{}]+\}""").findAll(json).map { it.value }.toList()
        return objects.map { obj ->
            fun num(key: String): Float {
                val m = Regex("\"$key\"\\s*:\\s*(-?[0-9.]+)").find(obj)
                    ?: error("missing $key in $obj")
                return m.groupValues[1].toFloat()
            }
            fun str(key: String): String {
                val m = Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(obj)
                    ?: error("missing $key in $obj")
                return m.groupValues[1]
                    .replace("\\\"", "\"")
                    .replace("\\n", "\n")
            }
            OcrLine(
                text = str("text"),
                height = num("height").toInt(),
                width = num("width").toInt(),
                centerXNorm = num("centerXNorm"),
                centerYNorm = num("centerYNorm"),
                topNorm = num("topNorm"),
                bottomNorm = num("bottomNorm")
            )
        }
    }
}
