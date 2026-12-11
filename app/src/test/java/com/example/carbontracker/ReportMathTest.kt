package com.example.carbontracker

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class ReportMathTest {
    private fun date(year: Int, month: Int, day: Int, hour: Int = 12): Calendar =
        Calendar.getInstance().apply { set(year, month, day, hour, 0, 0) }

    @Test
    fun hoursMapToTimeBucketsAtTheirEdges() {
        assertEquals(0, timeBucketIndex(0))
        assertEquals(0, timeBucketIndex(7))
        assertEquals(1, timeBucketIndex(8))
        assertEquals(1, timeBucketIndex(9))
        assertEquals(2, timeBucketIndex(10))
        assertEquals(3, timeBucketIndex(13))
        assertEquals(5, timeBucketIndex(17))
        assertEquals(6, timeBucketIndex(18))
        assertEquals(6, timeBucketIndex(23))
    }

    @Test
    fun everyPickerHourFallsInItsOwnTimeBucket() {
        timeBucketStartHours.forEachIndexed { index, hour ->
            assertEquals(index, timeBucketIndex(hour))
        }
    }

    @Test
    fun loggedFoodLandsInTheBucketForItsHourAndTotalsStayConsistent() {
        val logged = listOf(LoggedFood(7, 9), LoggedFood(12, 20))
        val buckets = timeOfDayWithLoggedFood(logged)
        assertEquals(0.2 + 0.7, buckets[1].kg.food, 1e-9)
        assertEquals(1.7 + 1.2, buckets[6].kg.food, 1e-9)
        assertEquals(0.2, buckets[0].kg.food, 1e-9)
        val foodTotal = buckets.sumOf { it.kg.food }
        assertEquals(dailyUsage(logged).food, foodTotal, 1e-9)
    }

    @Test
    fun dailyTotalAddsLoggedFoodToTheHomeBaseline() {
        assertEquals(26.0, dailyUsage(emptyList()).total, 1e-9)
        assertEquals(26.7, dailyUsage(listOf(LoggedFood(7, 12))).total, 1e-9)
        assertEquals(27.9, dailyUsage(listOf(LoggedFood(7, 9), LoggedFood(12, 20))).total, 1e-9)
    }

    @Test
    fun reportHomeAndRankAgreeAfterTripChanges() {
        val food = listOf(LoggedFood(7, 12))
        val original = LoggedTrip(TransportMode.Car, "10".toBigDecimal(), "3".toBigDecimal(), 13)
        val edited = original.copy(mode = TransportMode.Bus, footprintKg = "0.67".toBigDecimal())

        val tripLists = listOf(listOf(original), listOf(edited), emptyList())
        listOf(297, 274, 267).zip(tripLists).forEach { (expected, trips) ->
            val homeTotal = reportFootprintTenthsKg(dailyUsage(7, trips).total)
            val reportTotal = reportFootprintTenthsKg(dailyUsage(food, trips).total)
            val rankTotal = rankedLeaderboard(homeTotal).first { it.entry.isYou }.entry.footprintTenthsKg

            assertEquals(expected, homeTotal)
            assertEquals(homeTotal, reportTotal)
            assertEquals(homeTotal, rankTotal)
        }
    }

    @Test
    fun carTripUpdatesDailyTotalAndTheMatchingHourAndDate() {
        val today = date(2026, Calendar.DECEMBER, 7)
        val trips = listOf(LoggedTrip(TransportMode.Car, "12.5".toBigDecimal(), "3.75".toBigDecimal(), 13))

        assertEquals(29.75, dailyUsage(emptyList(), trips).total, 1e-9)
        val buckets = timeOfDayWithLoggedFood(emptyList(), trips)
        assertEquals(3.4 + 3.75, buckets[3].kg.car, 1e-9)
        assertEquals(1.1, buckets[0].kg.car, 1e-9)
        val week = weeklyWithLoggedFood({ emptyList() }, today) { day ->
            if (day.get(Calendar.DAY_OF_MONTH) == 7) trips else emptyList()
        }
        assertEquals(10.0 + 3.75, week[1].kg.car, 1e-9)
        assertEquals(8.0, week[0].kg.car, 1e-9)
    }

    @Test
    fun otherModesUseTheirMileageRatesAndOnlyTransitAddsToEmissions() {
        val miles = "10".toBigDecimal()
        val trips = listOf(TransportMode.Walk, TransportMode.Bike, TransportMode.Bus, TransportMode.Train)
            .map { mode -> LoggedTrip(mode, miles, miles * mode.kgCo2ePerMile, 13) }

        assertEquals(listOf("0", "0", "0.67", "0.97"), trips.map {
            it.footprintKg.stripTrailingZeros().toPlainString()
        })
        val usage = dailyUsage(emptyList(), trips)
        assertEquals(18.2, usage.car, 1e-9)
        assertEquals(1.8 + 1.64, usage.transit, 1e-9)
        assertEquals(26.0 + 1.64, usage.total, 1e-9)
        assertEquals(0.3 + 1.64, timeOfDayWithLoggedFood(emptyList(), trips)[3].kg.transit, 1e-9)
    }

    @Test
    fun todayIsPlacedInTheAssumedWeekdayColumn() {
        val today = date(2026, Calendar.DECEMBER, 7)
        assertEquals(7, dayInWeek(today, LOGGED_FOOD_WEEKDAY_INDEX).get(Calendar.DAY_OF_MONTH))
        assertEquals(6, dayInWeek(today, 0).get(Calendar.DAY_OF_MONTH))
        assertEquals(12, dayInWeek(today, 6).get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun weeklyTrendAddsTodaysFoodToTuesdayOnly() {
        val today = date(2026, Calendar.DECEMBER, 7)
        val logged: (Calendar) -> List<LoggedFood> = { day ->
            if (day.get(Calendar.DAY_OF_MONTH) == 7) listOf(LoggedFood(7, 12)) else emptyList()
        }
        val week = weeklyWithLoggedFood(logged, today)
        assertEquals("Tue", week[1].label)
        assertEquals(2.0 + 0.7, week[1].kg.food, 1e-9)
        assertEquals(3.0, week[0].kg.food, 1e-9)
        assertEquals(97.0 + 0.7, week.sumOf { it.kg.total }, 1e-9)
    }

    @Test
    fun pastDaysFoodLandsInItsOwnColumn() {
        val today = date(2026, Calendar.DECEMBER, 7)
        val logged: (Calendar) -> List<LoggedFood> = { day ->
            if (day.get(Calendar.DAY_OF_MONTH) == 6) listOf(LoggedFood(10, 12)) else emptyList()
        }
        val week = weeklyWithLoggedFood(logged, today)
        assertEquals(3.0 + 1.0, week[0].kg.food, 1e-9)
        assertEquals(2.0, week[1].kg.food, 1e-9)
    }

    @Test
    fun weeklyColumnsKeepTheirLoggedItems() {
        val today = date(2026, Calendar.DECEMBER, 7)
        val protein = LoggedFood(7, 12, R.string.manual_food_protein_bar)
        val logged: (Calendar) -> List<LoggedFood> = { day ->
            if (day.get(Calendar.DAY_OF_MONTH) == 7) listOf(protein) else emptyList()
        }
        val week = weeklyWithLoggedFood(logged, today)
        assertEquals(listOf(protein), week[1].items)
        assertEquals(emptyList<LoggedFood>(), week[0].items)
    }
}
