package com.example.carbontracker

import java.math.BigDecimal

/** A way to lower today's footprint, with its estimated saving in kg CO₂e. */
internal sealed interface Suggestion {
    val savingsKg: Double

    /** Walk or bike the car trips of [SHORT_DRIVE_MILES] or less logged today. */
    data class WalkShortDrives(val miles: BigDecimal, override val savingsKg: Double) : Suggestion

    /** Take the bus for the longer car trips logged today. */
    data class BusForDrives(val miles: BigDecimal, override val savingsKg: Double) : Suggestion

    /** No car trips logged: take the bus for one sample-length drive instead. */
    data class BusForSampleDrive(override val savingsKg: Double) : Suggestion

    /** Swap today's highest-footprint food for a lentil bowl. */
    data class SwapFood(val food: LoggedFood, override val savingsKg: Double) : Suggestion

    /** No food above a lentil bowl logged: choose a lentil bowl over a beef burger. */
    data class PlantBasedMeal(override val savingsKg: Double) : Suggestion
}

/** Car trips this long or shorter are suggested as walks or bike rides. */
internal val SHORT_DRIVE_MILES = BigDecimal("2")

/** Distance of the sample drive suggested when no car trips are logged. */
internal val SAMPLE_DRIVE_MILES = BigDecimal("5")

internal const val MAX_SUGGESTIONS = 3

/** Up to [MAX_SUGGESTIONS] suggestions for today's entries, largest saving first. */
internal fun footprintSuggestions(
    logged: List<LoggedFood>,
    trips: List<LoggedTrip>
): List<Suggestion> {
    val suggestions = mutableListOf<Suggestion>()

    val drives = trips.filter { it.mode == TransportMode.Car }
    val (shortDrives, longDrives) = drives.partition { it.miles <= SHORT_DRIVE_MILES }
    if (shortDrives.isNotEmpty()) {
        suggestions += Suggestion.WalkShortDrives(
            miles = shortDrives.sumOf { it.miles },
            savingsKg = shortDrives.sumOf { it.footprintKg }.toDouble()
        )
    }
    if (longDrives.isNotEmpty()) {
        val miles = longDrives.sumOf { it.miles }
        suggestions += Suggestion.BusForDrives(
            miles = miles,
            savingsKg = (longDrives.sumOf { it.footprintKg } - miles * TransportMode.Bus.kgCo2ePerMile).toDouble()
        )
    }
    if (drives.isEmpty()) {
        suggestions += Suggestion.BusForSampleDrive(
            (SAMPLE_DRIVE_MILES * (TransportMode.Car.kgCo2ePerMile - TransportMode.Bus.kgCo2ePerMile)).toDouble()
        )
    }

    val lentilTenths = DemoScanFood.LentilBowl.footprintTenthsKg
    val swap = logged
        .map { it to it.tenthsKg - lentilTenths * (it.entry?.servings ?: 1) }
        .filter { (_, savedTenths) -> savedTenths > 0 }
        .maxByOrNull { (_, savedTenths) -> savedTenths }
    suggestions += if (swap != null) {
        Suggestion.SwapFood(swap.first, swap.second / 10.0)
    } else {
        Suggestion.PlantBasedMeal((DemoScanFood.BeefBurger.footprintTenthsKg - lentilTenths) / 10.0)
    }

    return suggestions.filter { it.savingsKg > 0 }.sortedByDescending { it.savingsKg }.take(MAX_SUGGESTIONS)
}
