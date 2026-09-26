package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Layout fixtures approximate ML Kit line boxes from recipes/names samples.
 * Expected titles are the image filenames (without extension).
 */
class RecipeTitleParserTest {

    private fun line(
        text: String,
        y: Float,
        x: Float = 0.5f,
        height: Int = 40
    ): OcrLine {
        val half = (height / 3000f).coerceIn(0.01f, 0.04f)
        return OcrLine(
            text = text,
            height = height,
            width = text.length * 14,
            centerXNorm = x,
            centerYNorm = y,
            topNorm = (y - half).coerceAtLeast(0f),
            bottomNorm = (y + half).coerceAtMost(1f)
        )
    }

    private fun assertTitle(expected: String, lines: List<OcrLine>) {
        val got = RecipeTitleParser.parse(lines)
        assertTrue(
            "expected≈'$expected' got='$got'",
            RecipeTitleParser.titlesMatch(expected, got)
        )
    }

    @Test
    fun cajunStylePrawns_topRightWrappedTitle() {
        // recipes/names/Cajun style prawns & spicy rice.jpg
        val lines = listOf(
            line("SERVES: 4 | PREP: 15 MINS | COOK: 18 MINS | CALORIES: 226 | PROTEIN: 11G", 0.05f, 0.50f, 22),
            line("1 onion, chopped", 0.16f, 0.18f, 24),
            line("1 green pepper, chopped", 0.20f, 0.18f, 24),
            line("CAJUN STYLE PRAWNS &", 0.18f, 0.62f, 52),
            line("SPICY RICE", 0.24f, 0.55f, 52),
            line("Long time readers will know we've been on quite the journey with prawns.", 0.32f, 0.62f, 26),
            line("100g frozen sweetcorn, defrosted", 0.28f, 0.18f, 24),
            line("Preheat the air fryer to 180°C.", 0.55f, 0.50f, 24),
            line("THE MAIN EVENT: MEAT AND FISH | 109", 0.95f, 0.70f, 18)
        )
        assertTitle("Cajun style prawns & spicy rice", lines)
    }

    @Test
    fun greekSummerSalad_topMainColumn() {
        // recipes/names/Greek summer salad.jpg
        val lines = listOf(
            line("SERVES: 4", 0.08f, 0.12f, 20),
            line("PREP: 15 MINS", 0.11f, 0.12f, 20),
            line("CALORIES: 230", 0.14f, 0.12f, 20),
            line("GREEK SUMMER SALAD", 0.10f, 0.55f, 56),
            line(
                "This bright salad is perfect for warm days and packed with crunch.",
                0.22f,
                0.55f,
                24
            ),
            line("juice of 1 lemon", 0.35f, 0.12f, 22),
            line("1 tablespoon honey", 0.40f, 0.12f, 22),
            line("70", 0.96f, 0.08f, 22),
            line("LIGHTER LUNCHES", 0.96f, 0.40f, 16)
        )
        assertTitle("Greek summer salad", lines)
    }

    @Test
    fun koreanPorkAndRiceBowls_lowercaseWrapped() {
        // recipes/names/korean pork and rice bowls.jpg
        val lines = listOf(
            line("serves 4", 0.06f, 0.15f, 18),
            line("½ Syn per serving", 0.09f, 0.15f, 18),
            line("ready in 30 minutes", 0.12f, 0.15f, 18),
            line("korean pork and", 0.08f, 0.62f, 48),
            line("rice bowls", 0.14f, 0.55f, 48),
            line(
                "These low-Syn bowls are brimming with flavour and look spectacular.",
                0.22f,
                0.60f,
                22
            ),
            line("300g lean pork mince", 0.40f, 0.18f, 22),
            line("2 tbsp soy sauce", 0.45f, 0.18f, 22),
            line("42", 0.96f, 0.06f, 20)
        )
        assertTitle("korean pork and rice bowls", lines)
    }

    @Test
    fun sauteedBrussels_threeLineTitle() {
        // recipes/names/sauteed brussels sprouts and tenderstem broccoli with pesto and wild rice.jpg
        val lines = listOf(
            line("Serves 4", 0.05f, 0.85f, 18),
            line("Sautéed Brussels sprouts", 0.10f, 0.42f, 46),
            line("and tenderstem broccoli", 0.16f, 0.42f, 46),
            line("with pesto and wild rice", 0.22f, 0.42f, 46),
            line(
                "Whoever thinks 'greens' means boring needs to try this vibrant plate.",
                0.30f,
                0.45f,
                22
            ),
            line("Topper (pesto):", 0.42f, 0.20f, 24),
            line("40g basil, fresh", 0.48f, 0.20f, 20),
            line("1", 0.50f, 0.55f, 18),
            line("214", 0.96f, 0.08f, 20)
        )
        assertTitle(
            "sauteed brussels sprouts and tenderstem broccoli with pesto and wild rice",
            lines
        )
    }

    @Test
    fun theBestPastaSalad_centeredTitle() {
        // recipes/names/the best pasta salad.jpg
        val lines = listOf(
            line("The Best Pasta Salad", 0.12f, 0.50f, 54),
            line("SERVES 4", 0.20f, 0.50f, 24),
            line(
                "310g/11oz small shell-shaped pasta • 3 cloves of garlic • olive oil",
                0.30f,
                0.50f,
                22
            ),
            line("Cook the pasta in boiling water until al dente.", 0.55f, 0.45f, 22),
            line("111 • More Simple Salads", 0.90f, 0.92f, 18)
        )
        assertTitle("the best pasta salad", lines)
    }

    @Test
    fun lambNMintBurgers_ignoresHeadnoteUnderTitle() {
        // recipes/names/Lamb 'n' mint burgers.jpg
        val lines = listOf(
            line("SERVES: 4", 0.06f, 0.12f, 18),
            line("PREP: 5 MINS", 0.09f, 0.12f, 18),
            line("COOK: 15 MINS", 0.12f, 0.12f, 18),
            line("CALORIES: 498", 0.15f, 0.12f, 18),
            line("LAMB 'N' MINT BURGERS", 0.08f, 0.55f, 52),
            line(
                "We're all aware that burgers have had quite the makeover in the last few years: " +
                    "smash burgers, giant burgers, burgers served inside a brioche bun.",
                0.18f,
                0.58f,
                28
            ),
            line("500g (1lb 2oz) lean lamb mince", 0.40f, 0.15f, 22),
            line("2 tablespoons mint sauce", 0.46f, 0.15f, 22),
            line("168", 0.96f, 0.08f, 18),
            line("SPEEDY & SPLENDID", 0.96f, 0.75f, 16)
        )
        val got = RecipeTitleParser.parse(lines)
        assertTitle("Lamb 'n' mint burgers", lines)
        assertTrue(
            "must not include headnote: $got",
            !got.contains("aware", ignoreCase = true) &&
                !got.contains("makeover", ignoreCase = true)
        )
    }

    @Test
    fun bostinBurrito_ignoresLongHeadnote() {
        // recipes/names/Bostin' burrito.jpg
        val lines = listOf(
            line("SERVES: 4", 0.06f, 0.12f, 18),
            line("PREP: 10 MINS", 0.09f, 0.12f, 18),
            line("COOK: 20 MINS", 0.12f, 0.12f, 18),
            line("CALORIES: 495", 0.15f, 0.12f, 18),
            line("BOSTIN' BURRITO", 0.08f, 0.55f, 52),
            line(
                "Paul reliably informs me that 'bostin' means excellent in a Brummie dialect " +
                    "and as a result, this is an 'excellent burrito'.",
                0.18f,
                0.58f,
                26
            ),
            line("1 x 120g (4oz) pouch of golden vegetable rice", 0.40f, 0.15f, 22),
            line("500g (1lb 2oz) lean beef mince", 0.46f, 0.15f, 22),
            line("Cook the rice according to the instructions on the packet.", 0.55f, 0.55f, 22),
            line("170", 0.96f, 0.08f, 18),
            line("SPEEDY & SPLENDID", 0.96f, 0.70f, 16)
        )
        val got = RecipeTitleParser.parse(lines)
        assertTitle("Bostin' burrito", lines)
        assertTrue(
            "must not include headnote: $got",
            !got.contains("Paul", ignoreCase = true) &&
                !got.contains("Brummie", ignoreCase = true) &&
                !got.contains("excellent", ignoreCase = true)
        )
    }

    @Test
    fun stripsProseGluedOntoBostinTitle() {
        val lines = listOf(
            line(
                "BOSTIN' BURRITO Paul reliably informs me that 'bostin' means excellent.",
                0.10f,
                0.55f,
                48
            ),
            line("SERVES: 4", 0.06f, 0.12f, 18)
        )
        val got = RecipeTitleParser.parse(lines)
        assertTitle("Bostin' burrito", lines)
        assertTrue(!got.contains("Paul", ignoreCase = true))
    }

    @Test
    fun allNamesFixturesHitRateIs100Percent() {
        val cases = listOf(
            "Cajun style prawns & spicy rice" to listOf(
                line("SERVES: 4 | PREP: 15 MINS | COOK: 18 MINS", 0.05f, 0.5f, 22),
                line("CAJUN STYLE PRAWNS &", 0.18f, 0.62f, 52),
                line("SPICY RICE", 0.24f, 0.55f, 52),
                line("1 onion, chopped", 0.16f, 0.18f, 24)
            ),
            "Greek summer salad" to listOf(
                line("SERVES: 4", 0.08f, 0.12f, 20),
                line("GREEK SUMMER SALAD", 0.10f, 0.55f, 56),
                line("This bright salad is perfect for warm days.", 0.22f, 0.55f, 24)
            ),
            "korean pork and rice bowls" to listOf(
                line("serves 4", 0.06f, 0.15f, 18),
                line("korean pork and", 0.08f, 0.62f, 48),
                line("rice bowls", 0.14f, 0.55f, 48)
            ),
            "sauteed brussels sprouts and tenderstem broccoli with pesto and wild rice" to listOf(
                line("Serves 4", 0.05f, 0.85f, 18),
                line("Sautéed Brussels sprouts", 0.10f, 0.42f, 46),
                line("and tenderstem broccoli", 0.16f, 0.42f, 46),
                line("with pesto and wild rice", 0.22f, 0.42f, 46)
            ),
            "the best pasta salad" to listOf(
                line("The Best Pasta Salad", 0.12f, 0.50f, 54),
                line("SERVES 4", 0.20f, 0.50f, 24)
            ),
            "Lamb 'n' mint burgers" to listOf(
                line("LAMB 'N' MINT BURGERS", 0.08f, 0.55f, 52),
                line(
                    "We're all aware that burgers have had quite the makeover in the last few years.",
                    0.18f,
                    0.58f,
                    28
                ),
                line("SERVES: 4", 0.06f, 0.12f, 18)
            ),
            "Bostin' burrito" to listOf(
                line("BOSTIN' BURRITO", 0.08f, 0.55f, 52),
                line(
                    "Paul reliably informs me that 'bostin' means excellent in a Brummie dialect.",
                    0.18f,
                    0.58f,
                    26
                ),
                line("SERVES: 4", 0.06f, 0.12f, 18)
            )
        )
        val misses = mutableListOf<String>()
        for ((expected, lines) in cases) {
            val got = RecipeTitleParser.parse(lines)
            if (!RecipeTitleParser.titlesMatch(expected, got)) {
                misses += "expected='$expected' got='$got'"
            }
        }
        assertEquals("misses=$misses", 0, misses.size)
        assertEquals(7, cases.size)
    }

    @Test
    fun plainTextFallbackPrefersEarlyTitle() {
        val text = """
            SERVES: 4
            PREP: 15 MINS
            CAJUN STYLE PRAWNS & SPICY RICE
            1 onion, chopped
            Preheat the air fryer to 180°C.
        """.trimIndent()
        val got = RecipeTitleParser.parsePlainText(text)
        assertTrue(RecipeTitleParser.titlesMatch("Cajun style prawns & spicy rice", got))
    }

    @Test
    fun plainTextLambIgnoresDescription() {
        val text = """
            SERVES: 4
            PREP: 5 MINS
            LAMB 'N' MINT BURGERS
            We're all aware that burgers have had quite the makeover in the last few years.
            500g lean lamb mince
        """.trimIndent()
        val got = RecipeTitleParser.parsePlainText(text)
        assertTrue(RecipeTitleParser.titlesMatch("Lamb 'n' mint burgers", got))
        assertTrue(!got.contains("aware", ignoreCase = true))
    }
}
