package com.example.carbontracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncentivesTest {
    private fun days(pattern: String) = pattern.map { it == 'x' }

    @Test
    fun streakCountsBackFromToday() {
        assertEquals(StreakStats(current = 3, longest = 3, loggedToday = true), streakStats(days("xxx.x")))
    }

    @Test
    fun streakSurvivesUntilTodayEndsWithoutALog() {
        assertEquals(StreakStats(current = 2, longest = 2, loggedToday = false), streakStats(days(".xx.")))
    }

    @Test
    fun missingYesterdayBreaksTheStreak() {
        assertEquals(0, streakStats(days("..xxxx")).current)
    }

    @Test
    fun longestRunCanBeInThePast() {
        val stats = streakStats(days("x.xxxxxxx."))
        assertEquals(1, stats.current)
        assertEquals(7, stats.longest)
    }

    @Test
    fun emptyHistoryHasNoStreak() {
        assertEquals(StreakStats(0, 0, false), streakStats(emptyList()))
    }

    @Test
    fun badgesFollowTheFacts() {
        val none = IncentiveFacts(StreakStats(0, 0, false), greenTrip = false, plantMeal = false, underWeeklyGoal = false)
        assertEquals(emptySet<Badge>(), earnedBadges(none))
        assertEquals(setOf(Badge.FirstLog), earnedBadges(none.copy(streak = StreakStats(1, 2, true))))
        assertEquals(
            setOf(Badge.FirstLog, Badge.Streak3, Badge.Streak7),
            earnedBadges(none.copy(streak = StreakStats(0, 7, false)))
        )
        assertEquals(
            setOf(Badge.GreenTrip, Badge.PlantMeal, Badge.GoalMet),
            earnedBadges(none.copy(greenTrip = true, plantMeal = true, underWeeklyGoal = true))
        )
    }

    @Test
    fun plantMealsAreLentilBowlsAndApples() {
        assertTrue(FoodEntry("a", false, demoScanFood = DemoScanFood.LentilBowl).isPlantMeal())
        assertTrue(FoodEntry("b", false, manualFood = SampleFood.Apple).isPlantMeal())
        assertFalse(FoodEntry("c", false, demoScanFood = DemoScanFood.BeefBurger).isPlantMeal())
        assertFalse(FoodEntry("d", false).isPlantMeal())
    }
}
