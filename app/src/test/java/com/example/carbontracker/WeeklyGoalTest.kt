package com.example.carbontracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyGoalTest {
    @Test
    fun underGoalShowsWhatIsLeft() {
        val progress = WeeklyGoalProgress(usedTenthsKg = 600, goalTenthsKg = 800)
        assertFalse(progress.isOver)
        assertEquals(200, progress.differenceTenthsKg)
        assertEquals(0.75f, progress.fraction, 1e-6f)
    }

    @Test
    fun overGoalFillsTheBarAndShowsTheExcess() {
        val progress = WeeklyGoalProgress(usedTenthsKg = 977, goalTenthsKg = 900)
        assertTrue(progress.isOver)
        assertEquals(77, progress.differenceTenthsKg)
        assertEquals(1f, progress.fraction, 1e-6f)
    }

    @Test
    fun exactlyAtGoalIsNotOver() {
        assertFalse(WeeklyGoalProgress(900, 900).isOver)
    }

    @Test
    fun parsesKgToTenths() {
        assertEquals(900, parseWeeklyGoal("90"))
        assertEquals(855, parseWeeklyGoal(" 85.5 "))
        assertEquals(855, parseWeeklyGoal("85,5"))
        assertEquals(1, parseWeeklyGoal("0.06"))
        assertEquals(10000, parseWeeklyGoal("1000"))
    }

    @Test
    fun rejectsEmptyZeroNegativeTooLargeAndTiny() {
        listOf("", "abc", "0", "-5", "1000.1", "0.04").forEach { assertNull(it, parseWeeklyGoal(it)) }
    }
}
