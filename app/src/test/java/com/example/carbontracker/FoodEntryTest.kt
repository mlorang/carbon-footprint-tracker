package com.example.carbontracker

import org.junit.Assert.assertEquals
import org.junit.Test

class FoodEntryTest {
    @Test
    fun mixedEntriesSumTheirOwnEstimatesWithoutRoundingDrift() {
        val entries = listOf(
            FoodEntry("default", false),
            FoodEntry("camera", true),
            FoodEntry("apple", false, SampleFood.Apple, 3),
            FoodEntry("sandwich", false, SampleFood.Sandwich, 2)
        )
        assertEquals("4.1", footprintLabel(entries.sumOf { it.footprintTenthsKg }))
    }

    @Test
    fun nineProteinBarsUseNineServings() {
        val entry = FoodEntry("manual", false, SampleFood.ProteinBar, 9)
        assertEquals("6.3", footprintLabel(entry.footprintTenthsKg))
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroServingsCannotBeLogged() {
        FoodEntry("invalid", false, SampleFood.Apple, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun moreThanNineServingsCannotBeLogged() {
        FoodEntry("invalid", false, SampleFood.Apple, 10)
    }
}
