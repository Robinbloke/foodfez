package com.foodfez.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleDisplayTest {

    @Test
    fun asEnteredLeavesTextUnchanged() {
        assertEquals(
            "CAJUN style Prawns",
            TitleDisplay.format("CAJUN style Prawns", TitleDisplayStyle.AS_ENTERED)
        )
    }

    @Test
    fun titleCaseNormalizesWords() {
        assertEquals(
            "Cajun Style Prawns",
            TitleDisplay.format("CAJUN style Prawns", TitleDisplayStyle.TITLE_CASE)
        )
    }

    @Test
    fun upperCaseUsesLocaleUpper() {
        assertEquals(
            "CAJUN STYLE PRAWNS",
            TitleDisplay.format("cajun style prawns", TitleDisplayStyle.UPPER_CASE)
        )
    }
}
