package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Layout fixtures approximate ML Kit line boxes from recipes/pages samples.
 * Expected page numbers are the image filenames (without extension).
 */
class PageNumberParserTest {

    private fun line(
        text: String,
        y: Float,
        x: Float = 0.5f,
        height: Int = 28
    ): OcrLine {
        val half = 0.015f
        return OcrLine(
            text = text,
            height = height,
            width = text.length * 12,
            centerXNorm = x,
            centerYNorm = y,
            topNorm = (y - half).coerceAtLeast(0f),
            bottomNorm = (y + half).coerceAtMost(1f)
        )
    }

    @Test
    fun page42_footerLeftAlone() {
        val lines = listOf(
            line("korean pork and rice bowls", 0.08f, 0.45f, 48),
            line("serves 4", 0.14f, 0.12f),
            line("300g lean pork mince", 0.35f, 0.12f),
            line("2 tbsp soy sauce", 0.40f, 0.12f),
            line("42", 0.96f, 0.06f, 22),
            line("Slimming World's eat more for less", 0.96f, 0.55f, 18)
        )
        assertEquals("42", PageNumberParser.parse(lines))
    }

    @Test
    fun page70_footerLeftAlone() {
        val lines = listOf(
            line("GREEK SUMMER SALAD", 0.12f, 0.55f, 50),
            line("4", 0.10f, 0.08f, 20),
            line("70g feta", 0.55f, 0.10f),
            line("70", 0.96f, 0.05f, 24),
            line("LIGHTER LUNCHES", 0.96f, 0.50f, 16)
        )
        assertEquals("70", PageNumberParser.parse(lines))
    }

    @Test
    fun page111_sidewaysRightMargin() {
        val upright = listOf(
            line("The Best Pasta Salad", 0.18f, 0.50f, 44),
            line("SERVES 4", 0.28f, 0.50f),
            line("200g pasta", 0.40f, 0.45f)
        )
        // After -90/270 OCR of the right band, ML Kit returns upright text.
        val sidePass = PageNumberParser.asSidePassLines(
            listOf(line("111 • More Simple Salads", 0.85f, 0.50f, 20)),
            PageNumberParser.Side.RIGHT
        )
        assertEquals(
            "111",
            PageNumberParser.parseWithSidePasses(upright, sidePass)
        )
    }

    @Test
    fun page214_footerLeftAlone() {
        val lines = listOf(
            line("Serves 4", 0.06f, 0.85f),
            line("Sautéed Brussels sprouts", 0.12f, 0.45f, 40),
            line("1", 0.50f, 0.55f, 18),
            line("2", 0.58f, 0.55f, 18),
            line("214", 0.96f, 0.07f, 22),
            line("CHAPTER 8", 0.96f, 0.80f, 16)
        )
        assertEquals("214", PageNumberParser.parse(lines))
    }

    @Test
    fun page232_footerLeadingSep() {
        val lines = listOf(
            line("GET:", 0.20f, 0.25f),
            line("16", 0.30f, 0.12f),
            line("1", 0.55f, 0.55f),
            line("232 | nom nom paleo", 0.97f, 0.18f, 20),
            line("MY KIDDOS CALL 'EM LAMB LOLLIPOPS!", 0.97f, 0.75f, 16)
        )
        assertEquals("232", PageNumberParser.parse(lines))
    }

    @Test
    fun page232_footerAloneAlsoWorks() {
        val lines = listOf(
            line("232", 0.97f, 0.07f, 22),
            line("nom nom paleo", 0.97f, 0.30f, 16)
        )
        assertEquals("232", PageNumberParser.parse(lines))
    }

    @Test
    fun ignoresBodyQuantitiesOutsideMargins() {
        val lines = listOf(
            line("300", 0.45f, 0.50f),
            line("Recipe title", 0.20f, 0.50f, 40),
            line("88", 0.96f, 0.08f, 22)
        )
        assertEquals("88", PageNumberParser.parse(lines))
    }

    @Test
    fun allSampleFixturesHitExpected() {
        val cases = listOf(
            "42" to {
                PageNumberParser.parse(
                    listOf(
                        line("300g", 0.4f, 0.1f),
                        line("42", 0.96f, 0.06f)
                    )
                )
            },
            "70" to {
                PageNumberParser.parse(listOf(line("70", 0.96f, 0.05f)))
            },
            "111" to {
                PageNumberParser.parseWithSidePasses(
                    emptyList(),
                    PageNumberParser.asSidePassLines(
                        listOf(line("111 • More Simple Salads", 0.9f, 0.5f)),
                        PageNumberParser.Side.RIGHT
                    )
                )
            },
            "214" to {
                PageNumberParser.parse(listOf(line("214", 0.96f, 0.07f)))
            },
            "232" to {
                PageNumberParser.parse(listOf(line("232 | nom nom paleo", 0.97f, 0.18f)))
            }
        )
        cases.forEach { (expected, fn) ->
            assertEquals(expected, fn())
        }
    }
}
