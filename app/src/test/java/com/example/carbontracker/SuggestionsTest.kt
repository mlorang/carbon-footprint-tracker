package com.example.carbontracker

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class SuggestionsTest {
    private fun drive(miles: String) = LoggedTrip(
        mode = TransportMode.Car,
        miles = BigDecimal(miles),
        footprintKg = BigDecimal(miles) * TransportMode.Car.kgCo2ePerMile,
        hourOfDay = 9
    )

    private fun food(tenthsKg: Int, servings: Int = 1) =
        LoggedFood(tenthsKg, 12, entry = FoodEntry("id-$tenthsKg", false, SampleFood.Sandwich, servings))

    @Test
    fun withNothingLoggedSuggestsSampleSwapsLargestFirst() {
        val suggestions = footprintSuggestions(emptyList(), emptyList())
        assertEquals(
            listOf(Suggestion.PlantBasedMeal(4.1), Suggestion.BusForSampleDrive(1.165)),
            suggestions.map {
                when (it) {
                    is Suggestion.BusForSampleDrive -> it.copy(savingsKg = Math.round(it.savingsKg * 1000) / 1000.0)
                    else -> it
                }
            }
        )
    }

    @Test
    fun shortDrivesAreWalksAndLongDrivesAreBusRides() {
        val suggestions = footprintSuggestions(emptyList(), listOf(drive("1.5"), drive("0.5"), drive("10")))
        val walk = suggestions.filterIsInstance<Suggestion.WalkShortDrives>().single()
        assertEquals(BigDecimal("2.0"), walk.miles)
        assertEquals(0.6, walk.savingsKg, 1e-9)
        val bus = suggestions.filterIsInstance<Suggestion.BusForDrives>().single()
        assertEquals(BigDecimal("10"), bus.miles)
        assertEquals(2.33, bus.savingsKg, 1e-9)
        assertEquals(0, suggestions.filterIsInstance<Suggestion.BusForSampleDrive>().size)
    }

    @Test
    fun swapsTheFoodThatSavesTheMost() {
        val burger = food(45)
        val sandwiches = food(36, servings = 3)
        val swap = footprintSuggestions(listOf(sandwiches, burger), emptyList())
            .filterIsInstance<Suggestion.SwapFood>().single()
        assertEquals(burger, swap.food)
        assertEquals(4.1, swap.savingsKg, 1e-9)
    }

    @Test
    fun foodBelowALentilBowlFallsBackToTheSampleMeal() {
        val suggestions = footprintSuggestions(listOf(food(1)), emptyList())
        assertEquals(Suggestion.PlantBasedMeal(4.1), suggestions.filterIsInstance<Suggestion.PlantBasedMeal>().single())
    }

    @Test
    fun keepsAtMostThreeSortedBySavings() {
        val suggestions = footprintSuggestions(listOf(food(45)), listOf(drive("2"), drive("30")))
        assertEquals(MAX_SUGGESTIONS, suggestions.size)
        assertEquals(suggestions.sortedByDescending { it.savingsKg }, suggestions)
    }
}
