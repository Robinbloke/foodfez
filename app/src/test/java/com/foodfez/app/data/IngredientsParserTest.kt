package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Fixtures approximate ML Kit layout from recipes/ingrediants sample jpgs.
 * Filename suffix is the expected ingredient count (e.g. a_13 → 13).
 */
class IngredientsParserTest {

    private fun line(
        text: String,
        y: Float,
        x: Float = 0.22f,
        height: Int = 26,
        lineSpan: Float = 0.014f
    ): OcrLine {
        val half = lineSpan / 2f
        return OcrLine(
            text = text,
            height = height,
            width = text.length * 11,
            centerXNorm = x,
            centerYNorm = y,
            topNorm = (y - half).coerceAtLeast(0f),
            bottomNorm = (y + half).coerceAtMost(1f)
        )
    }

    /** Pack lines with given inter-line gaps after each (except last). */
    private fun column(
        x: Float,
        startY: Float,
        vararg rows: Pair<String, Float>
    ): List<OcrLine> {
        var y = startY
        val out = mutableListOf<OcrLine>()
        for ((text, gapAfter) in rows) {
            out += line(text, y, x = x)
            y += gapAfter
        }
        return out
    }

    private fun assertCount(label: String, expected: Int, lines: List<OcrLine>) {
        val got = IngredientsParser.parse(lines)
        assertEquals(
            "$label: expected $expected ingredients, got ${got.size}:\n" +
                got.mapIndexed { i, s -> "  ${i + 1}. $s" }.joinToString("\n"),
            expected,
            got.size
        )
    }

    @Test
    fun a_13_koreanPorkVerticalList() {
        // recipes/ingrediants/a_13.jpg — left column, multi-line items, larger gaps between items
        val tight = 0.016f
        val item = 0.032f
        val lines = column(
            0.20f, 0.38f,
            "300g dried brown basmati rice" to item,
            "2 tbsp oyster sauce" to item,
            "1 tsp dark soy sauce," to tight,
            "plus extra to serve" to item,
            "2cm piece fresh root ginger," to tight,
            "peeled and finely grated" to item,
            "2 garlic cloves, crushed" to item,
            "½ level tsp chopped red chillies" to tight,
            "in vinegar from a jar, drained" to item,
            "400g pork fillet (also known as" to tight,
            "tenderloin), visible fat removed," to tight,
            "thinly sliced" to item,
            "low-calorie cooking spray" to item,
            "1 level tsp sesame seeds" to item,
            "75g lettuce leaves, shredded" to item,
            "75g radishes, thinly sliced" to item,
            "75g mangetout, shredded" to tight,
            "lengthways" to item,
            "¼ cucumber, thinly sliced" to item
        )
        // Add method column noise that must be ignored
        val noise = listOf(
            line("1. Cook the rice…", 0.42f, x = 0.72f),
            line("600ml boiling water", 0.50f, x = 0.72f),
            line("3-4 minutes", 0.58f, x = 0.72f)
        )
        assertCount("a_13", 13, lines + noise)
        val items = IngredientsParser.parse(lines + noise)
        assertTrue(items.any { it.contains("pork fillet", ignoreCase = true) })
        assertTrue(items.any { it.contains("cooking spray", ignoreCase = true) })
    }

    @Test
    fun b_12_greekSaladSidebar() {
        // recipes/ingrediants/b_12.jpg — orange left sidebar
        val tight = 0.015f
        val item = 0.030f
        val lines = column(
            0.18f, 0.40f,
            "Juice of 1 lemon" to item,
            "1 tablespoon honey" to item,
            "1 clove of garlic," to tight,
            "crushed" to item,
            "1 tablespoon olive oil" to item,
            "1 x 400g (14oz) tin of" to tight,
            "chickpeas, drained and" to tight,
            "rinsed" to item,
            "325g (11½ oz) cherry" to tight,
            "tomatoes (about 15 or so)," to tight,
            "halved" to item,
            "70g (2½ oz) feta cheese," to tight,
            "crumbled" to item,
            "1 cucumber, diced" to item,
            "1 red onion, sliced" to item,
            "1 yellow pepper," to tight,
            "deseeded and chopped" to item,
            "a handful of fresh parsley," to tight,
            "chopped" to item,
            "100g (3½ oz) baby spinach" to item
        )
        val noise = listOf(
            line("SERVES: 4", 0.12f, x = 0.18f),
            line("PREP: 15 MINS", 0.16f, x = 0.18f),
            line("Whisk together the lemon juice…", 0.55f, x = 0.65f),
            line("Notes", 0.80f, x = 0.65f)
        )
        assertCount("b_12", 12, noise + lines)
    }

    @Test
    fun c_12_pastaSaladBulletBlock() {
        // recipes/ingrediants/c_12.jpg — wrapped block with • dividers
        val lines = listOf(
            line("The Best Pasta Salad", 0.12f, x = 0.5f, height = 48),
            line("SERVES 4", 0.18f, x = 0.5f),
            line("310g/11oz small shell-shaped pasta • 3 cloves of garlic", 0.28f, x = 0.48f),
            line("• 255g/9oz yellow cherry tomatoes • 255g/9oz red", 0.31f, x = 0.48f),
            line("cherry tomatoes • 1 handful of black olives, pitted •", 0.34f, x = 0.48f),
            line("2 tablespoons fresh chives • 1 handful of fresh basil •", 0.37f, x = 0.48f),
            line("½ a cucumber • 4 tablespoons white wine vinegar, or to", 0.40f, x = 0.48f),
            line("taste • 7 tablespoons extra virgin olive oil • sea salt", 0.43f, x = 0.48f),
            line("and freshly ground black pepper", 0.46f, x = 0.48f),
            line("Bring a large pan of salted water to the boil…", 0.55f, x = 0.48f)
        )
        val items = IngredientsParser.parse(lines)
        assertCount("c_12", 12, lines)
        assertTrue(items.any { it.contains("shell-shaped pasta", ignoreCase = true) })
        assertTrue(items.any { it.contains("olive oil", ignoreCase = true) })
    }

    @Test
    fun d_14_twoBlocksTopperAndBase() {
        // recipes/ingrediants/d_14.jpg — Topper (pesto) + Base, 7 + 7
        val tight = 0.015f
        val item = 0.028f
        val topper = column(
            0.22f, 0.28f,
            "Topper (pesto):" to 0.025f,
            "40g basil, fresh" to item,
            "2 tbsp pine nuts (20g)" to item,
            "2 tbsp walnuts (20g)" to item,
            "60ml extra virgin olive oil" to item,
            "3 tsp Parmesan (approx." to tight,
            "10g), grated" to item,
            "1 clove of garlic" to item,
            "a pinch of salt, more" to tight,
            "to taste" to 0.055f // larger gap before Base
        )
        val base = column(
            0.22f, 0.55f,
            "Base:" to 0.025f,
            "400g wild rice, or grain/s" to tight,
            "of choice, cooked (approx." to tight,
            "140g raw, or use pre-cooked" to tight,
            "grain)" to item,
            "1 tbsp extra virgin" to tight,
            "olive oil" to item,
            "2 cloves of garlic," to tight,
            "chopped" to item,
            "280g firm tofu, or protein" to tight,
            "of choice, cut into strips" to item,
            "125g Brussels sprouts," to tight,
            "halved" to item,
            "200g tenderstem broccoli," to tight,
            "quartered" to item,
            "250g mushrooms, halved" to item
        )
        val noise = listOf(
            line("1. First, prepare the pesto…", 0.30f, x = 0.72f),
            line("Options:", 0.85f, x = 0.72f)
        )
        assertCount("d_14", 14, topper + base + noise)
    }

    @Test
    fun e_10_nomNomTwoBoxes() {
        // recipes/ingrediants/e_10.jpg — two dashed boxes; filename says 10.
        // Quantities sit in a left gutter; wrapped lines are indented.
        val tight = 0.014f
        val item = 0.026f
        val chops = column(
            0.20f, 0.22f,
            "GET:" to 0.02f,
            "Grilled Lamb Chops" to 0.022f,
            "Kosher salt" to item,
            "16 lamb rib chops, frenched" to item,
            "Freshly ground black pepper" to item,
            "2 tablespoons ghee or fat of" to tight,
            "choice, melted" to 0.05f
        )
        // Indented continuations (slightly higher x)
        val chimichurri = mutableListOf<OcrLine>()
        var y = 0.42f
        fun add(text: String, x: Float, gap: Float) {
            chimichurri += line(text, y, x = x)
            y += gap
        }
        add("Mint Chimichurri", 0.20f, 0.022f)
        add("1 cup fresh parsley, chopped", 0.20f, item)
        add("1/2 cup fresh mint, chopped", 0.20f, item)
        add("1/4 cup minced shallots", 0.20f, item)
        add("1/4 cup balsamic vinegar", 0.20f, item)
        add("1 tablespoon salt-packed", 0.20f, tight)
        add("capers, soaked, rinsed,", 0.28f, tight)
        add("drained, and minced", 0.28f, item)
        add("1 teaspoon minced garlic cloves", 0.20f, item)
        add("1/4 teaspoon crushed red chile flakes", 0.20f, item)
        add("Freshly ground black pepper", 0.20f, item)
        add("1/2 cup extra-virgin olive oil", 0.20f, item)

        val noise = listOf(
            line("DO THIS:", 0.22f, x = 0.70f),
            line("1. Season the lamb…", 0.28f, x = 0.70f),
            line("2. Grill for 3 minutes…", 0.34f, x = 0.70f)
        )
        val all = chops + chimichurri + noise
        val items = IngredientsParser.parse(all)
        // If this fails at 13 vs 10, the filename may exclude seasoning-only lines —
        // surface the list for discussion.
        assertCount("e_10", 10, all)
        assertTrue(items.any { it.contains("lamb", ignoreCase = true) })
    }

    @Test
    fun plainTextBulletFallback() {
        val text = """
            100g pasta • 1 clove garlic • 2 tbsp oil • salt
        """.trimIndent()
        val items = IngredientsParser.parsePlainText(text)
        assertEquals(4, items.size)
    }

    @Test
    fun dropsPageNumberAndKeepsCornedBeefHashList() {
        // Geordie Hash fullText pattern: leading page badge "36", then list.
        // (Ann's Corned Beef Hash was not in the recoverable backup slice.)
        val text = """
            36
            SERVES: 4
            PREP: 10 MINS
            COOK: 30 MINS
            CALORIES: 498
            700g (1lb Soz)
            potatoes, finely
            diced (no need
            to peel)
            1 large brown
            onion, peeled
            and finely sliced
            2 cloves of garlic,
            finely chopped
            340g (12oz) corned
            beef, diced
            100g (3/oz) bacon
            medallions, diced
            125g (4%oz) black
            pudding, diced
            4 eggs
            GEORDIE HASH
            We're calling this Geordie Hash for two simple reasons
        """.trimIndent()
        val items = IngredientsParser.parsePlainText(text)
        assertTrue(
            "first items should not be page/meta garbage: $items",
            items.none { it.matches(Regex("^\\d{1,4}$")) }
        )
        assertTrue(items.any { it.contains("potato", ignoreCase = true) })
        assertTrue(items.any { it.contains("corned", ignoreCase = true) })
        assertTrue(items.any { it.contains("egg", ignoreCase = true) })
        assertEquals(
            "unexpected lead-in: ${items.take(3)}",
            true,
            items.first().contains("potato", ignoreCase = true) ||
                items.first().contains("700g", ignoreCase = true)
        )
    }

    @Test
    fun dropsOcrGarbageLeadInLikeDietBadgeAndJunk() {
        // beef congee pattern: "130 DF" + "80: 602 ong" before real ingredients.
        val text = """
            PREP: 0MINS
            COOK: 45 MINS
            CALORIES: 458
            130 DF
            80: 602 ong
            anice
            400g (14oz) beef
            rump steaks
            1 tablespoon
            cornflour
            2 teaspoons rice
            wine vinegar
            2 tablespoons
            soy sauce
            BEEF CONGEE
            Officially one of the meals
        """.trimIndent()
        val items = IngredientsParser.parsePlainText(text)
        assertTrue(
            "lead-in garbage still present: $items",
            items.none {
                it.contains("130 DF", ignoreCase = true) ||
                    it.contains("602") ||
                    it.contains("80:", ignoreCase = true)
            }
        )
        assertTrue(items.first().contains("beef", ignoreCase = true))
        assertTrue(items.any { it.contains("cornflour", ignoreCase = true) })
    }

    @Test
    fun dropsAnnHashAndThiccChickenLeadInGarbage() {
        val ann = File("/home/robin.langridge/mydev/FoodFez/tmp/inspect/2bdf3a50-e5e0-486d-beb4-6ec452d3a5c9.txt")
            .takeIf { it.exists() }?.readText()
            ?: """
                SERUES
                338 NAN
                700g (1lb 9oz)
                potatoes (we use
                Maris Piper)
                1 egg and a splash
                of milk
                2 large onions
                1 x large tin of
                reduced-fat
                corned beef
                ANN'S CORNED BEEF HASH
            """.trimIndent()
        val thicc = File("/home/robin.langridge/mydev/FoodFez/tmp/inspect/575e73e2-2b78-404f-81b7-0f8ae15ed9fb.txt")
            .takeIf { it.exists() }?.readText()
            ?: """
                SERVES: 4
                PREP: 6 MINS
                0OOK:AHR
                CALORIES: 434
                15 cherry tomatoes,
                halved
                4 chicken breasts
                70g (2oz) plain flour
                THICC CHICKEN
            """.trimIndent()

        val annItems = IngredientsParser.parsePlainText(ann)
        assertTrue("Ann garbage: $annItems", annItems.none { it.contains("NAN", ignoreCase = true) })
        assertTrue("Ann garbage: $annItems", annItems.none { it.matches(Regex(".*\\b338\\b.*")) })
        assertTrue(annItems.any { it.contains("potato", ignoreCase = true) })
        assertTrue(annItems.any { it.contains("corned", ignoreCase = true) })

        val thiccItems = IngredientsParser.parsePlainText(thicc)
        assertTrue("Thicc garbage: $thiccItems", thiccItems.none { it.contains("0OOK", ignoreCase = true) })
        assertTrue("Thicc garbage: $thiccItems", thiccItems.none { it.contains("AHR", ignoreCase = true) })
        assertTrue(thiccItems.first().contains("tomato", ignoreCase = true) ||
            thiccItems.first().contains("cherry", ignoreCase = true))
        assertTrue(thiccItems.any { it.contains("chicken", ignoreCase = true) })
    }

    @Test
    fun thiccChickenYieldsTwelveIngredientsFromPageImageOcr() {
        // Ground truth from recipes page image (12 left-column items).
        // EasyOCR/ML Kit often drops the leading "1" before spoon measures and
        // emits "fresh basil leaves" with no quantity — those must start items.
        val text = """
            15 cherry tomatoes,
            halved
            4 chicken breasts
            70g (2Voz) plain flour
            garlic,
            4 cloves of
            crushed
            150ml (Sf1 0z)
            vegetable stock
            (SYz0z)
            150g '
            natural yoghurt
            teaspoon
            puree
            tomato
            tablespoon
            mixed herbs
            teaspoon dried
            chilli flakes
            100g (30z) sun-dried
            tomatoes, drained
            and
            chopped
            fresh basil leaves
            30g (1oz) Parmesan
            cheese, grated
            220
        """.trimIndent()
        val items = IngredientsParser.parsePlainText(text)
        assertEquals(
            "expected 12 ingredients, got ${items.size}:\n" +
                items.mapIndexed { i, s -> "  ${i + 1}. $s" }.joinToString("\n"),
            12,
            items.size
        )
        assertTrue(items.any { it.contains("yoghurt", ignoreCase = true) })
        assertTrue(items.any { it.contains("herb", ignoreCase = true) })
        assertTrue(items.any { it.contains("basil", ignoreCase = true) })
        assertTrue(items.any { it.contains("Parmesan", ignoreCase = true) })
        assertTrue(
            items.any {
                it.contains("purée", ignoreCase = true) ||
                    it.contains("puree", ignoreCase = true) ||
                    it.contains("tomato", ignoreCase = true)
            }
        )
    }

    @Test
    fun findsIngredientsWhenMethodAndIntroAppearFirst() {
        // After rescan, ML Kit reading order often emits title/intro/method
        // before the ingredients column — that used to yield an empty list.
        val reordered = File("/home/robin.langridge/mydev/FoodFez/tmp/inspect/thicc_reordered.txt")
            .takeIf { it.exists() }?.readText()
            ?: """
                THICC CHICKEN
                It seems like Paul is determined in each of our books
                Preheat the oven to 140°C fan/325°Flgas mark 3.
                Place the cherry tomatoes in a small baking tray
                Add the garlic and cook for 1 minute
                SERVES: 4
                PREP: 6 MINS
                0OOK:AHR
                CALORIES: 434
                15 cherry tomatoes,
                halved
                4 chicken breasts
                70g (2oz) plain flour
                4 cloves of garlic,
                crushed
                150ml (5fl oz)
                vegetable stock
                30g (1oz) Parmesan
                cheese, grated
            """.trimIndent()

        val items = IngredientsParser.parsePlainText(reordered)
        assertTrue("expected ingredients, got: $items", items.size >= 4)
        assertTrue(items.any { it.contains("tomato", ignoreCase = true) })
        assertTrue(items.any { it.contains("chicken", ignoreCase = true) })
        assertTrue(items.any { it.contains("flour", ignoreCase = true) })
        assertTrue(
            "method leaked in: $items",
            items.none { it.contains("Preheat", ignoreCase = true) }
        )
    }
}
