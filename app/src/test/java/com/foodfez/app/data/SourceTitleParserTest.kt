package com.foodfez.app.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Layout fixtures approximate ML Kit line boxes from the books/ covers.
 * Expected titles are the image filenames (without extension).
 */
class SourceTitleParserTest {

    private data class Case(val expected: String, val lines: List<OcrLine>)

    private fun line(
        text: String,
        height: Int,
        y: Float,
        x: Float = 0.5f,
        width: Int = text.length * height / 2
    ): OcrLine {
        val half = (height.toFloat() / 2000f).coerceIn(0.01f, 0.08f)
        return OcrLine(
            text = text,
            height = height,
            width = width,
            centerXNorm = x,
            centerYNorm = y,
            topNorm = (y - half).coerceAtLeast(0f),
            bottomNorm = (y + half).coerceAtMost(1f)
        )
    }

    private val cases = listOf(
        Case(
            "7 ways",
            listOf(
                line("JAMIE OLIVER", 40, 0.08f),
                line("7 WAYS", 120, 0.28f),
                line("EASY IDEAS FOR EVERY DAY OF THE WEEK", 22, 0.92f)
            )
        ),
        Case(
            "Curry Nation",
            listOf(
                line("KASHMIR", 16, 0.08f),
                line("MADHUR JAFFREY'S", 48, 0.42f),
                line("CURRY NATION", 90, 0.52f),
                line("BRITAIN'S 100 FAVOURITE CURRIES", 28, 0.60f),
                line("GOA", 16, 0.88f)
            )
        ),
        Case(
            "Eat Green",
            listOf(
                line("MELISSA HEMSLEY", 42, 0.06f),
                line("EAT GREEN", 78, 0.14f),
                line("Delicious flexitarian recipes for planet-friendly eating", 24, 0.45f),
                line("HUGH FEARNLEY-WHITTINGSTALL", 18, 0.94f)
            )
        ),
        Case(
            "Food for life",
            listOf(
                line("GUT-HEALTH EXPERT AND NO. 1 BESTSELLER", 16, 0.04f),
                line("TIM SPECTOR", 50, 0.10f),
                line("Food", 95, 0.40f, x = 0.32f),
                line("for", 40, 0.48f, x = 0.50f),
                line("Life", 95, 0.55f, x = 0.68f),
                line("Your Guide to the New Science of Eating Well", 30, 0.78f)
            )
        ),
        Case(
            "Fresh India",
            listOf(
                line("BESTSELLING AUTHOR OF MADE IN INDIA", 16, 0.03f),
                line("MEERA SODHA", 36, 0.10f),
                line("FRESH", 88, 0.28f),
                line("INDIA", 88, 0.62f),
                line("130 QUICK, EASY AND DELICIOUS VEGETARIAN RECIPES FOR EVERY DAY", 20, 0.78f)
            )
        ),
        Case(
            "India Express",
            listOf(
                line("INDIA", 90, 0.28f),
                line("EXPRESS", 90, 0.40f),
                line("SIMPLE AND DELICIOUS", 24, 0.52f),
                line("RECIPES FOR EVERY DAY", 24, 0.58f),
                line("RUKMINI IYER", 40, 0.90f)
            )
        ),
        Case(
            "Mary 90",
            listOf(
                line("MARY", 100, 0.10f),
                line("90", 70, 0.16f, x = 0.78f),
                line("My Very Best Recipes", 28, 0.24f),
                line("Brand-New and Timeless Recipes from my new BBC Series", 16, 0.48f)
            )
        ),
        Case(
            "Pinch of Nom Slow Cooker",
            listOf(
                line("THE 5-MILLION-COPY BESTSELLING AUTHORS", 16, 0.05f),
                line("Pinch of Nom", 55, 0.22f),
                line("SLOW COOKER", 100, 0.38f),
                line("NO-FUSS, SLIMMING MEALS", 24, 0.72f),
                line("Kate and Kay Allinson", 26, 0.90f)
            )
        ),
        Case(
            "Rick Stein's Christmas",
            listOf(
                line("RICK STEIN'S", 70, 0.06f),
                line("Recipes, Memories & Stories for the Festive Season", 22, 0.28f),
                line("CHRISTMAS", 70, 0.94f)
            )
        ),
        Case(
            "Simple",
            listOf(
                line("OTTOLENGHI", 85, 0.08f),
                line("SIMPLE", 75, 0.16f),
                line("YOTAM OTTOLENGHI", 22, 0.92f)
            )
        ),
        Case(
            "the fast 800 keto recipe book",
            listOf(
                line("COMPANION TO THE INTERNATIONAL NO.1 BESTSELLER", 14, 0.03f),
                line("the", 35, 0.12f, x = 0.28f),
                line("fast", 70, 0.18f, x = 0.30f),
                line("800", 95, 0.18f, x = 0.70f),
                line("keto", 95, 0.32f),
                line("recipe book", 45, 0.42f),
                line("Delicious low-carb recipes, for rapid weight loss", 22, 0.70f),
                line("DR CLARE BAILEY", 30, 0.82f)
            )
        ),
        Case(
            "Time to Eat",
            listOf(
                line("Nadiya Hussain", 42, 0.06f),
                line("TIME", 90, 0.35f, x = 0.70f),
                line("TO", 90, 0.48f, x = 0.70f),
                line("EAT", 90, 0.60f, x = 0.70f),
                line("Rijke recepten voor drukke dagen", 22, 0.72f, x = 0.70f)
            )
        ),
        Case(
            "Tonight",
            listOf(
                line("FOOLPROOF RECIPES for 150+ easy dinners", 24, 0.12f, x = 0.82f),
                line("RECIPETIN EATS", 36, 0.40f),
                line("TONIGHT", 110, 0.52f),
                line("NAGI MAEHASHI", 40, 0.78f),
                line("THE SUNDAY TIMES BESTSELLING AUTHOR", 16, 0.92f)
            )
        )
    )

    @Test
    fun sourceTitlesHitAtLeast80Percent() {
        val results = cases.map { case ->
            val got = SourceTitleParser.parse(case.lines)
            val ok = SourceTitleParser.titlesMatch(case.expected, got)
            Triple(case.expected, got, ok)
        }
        val hits = results.count { it.third }
        val report = results.joinToString("\n") { (exp, got, ok) ->
            val mark = if (ok) "OK" else "MISS"
            "$mark expected=[$exp] got=[$got]"
        }
        val rate = hits * 100 / cases.size
        assertTrue(
            "Hit rate $rate% ($hits/${cases.size}), need >= 80%.\n$report",
            rate >= 80
        )
    }

    @Test
    fun plainTextFallbackStillFindsDominantTitle() {
        val text = """
            JAMIE OLIVER
            7 WAYS
            EASY IDEAS FOR EVERY DAY OF THE WEEK
        """.trimIndent()
        val got = SourceTitleParser.parsePlainText(text)
        assertTrue(SourceTitleParser.titlesMatch("7 ways", got))
    }
}
