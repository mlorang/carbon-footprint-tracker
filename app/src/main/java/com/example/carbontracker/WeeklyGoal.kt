package com.example.carbontracker

import android.content.Context
import androidx.core.content.edit

/** The weekly footprint goal, in tenths of a kg CO₂e. One goal applies to every week. */
internal class WeeklyGoalStore(context: Context) {
    private val preferences = context.getSharedPreferences("weekly_goal", Context.MODE_PRIVATE)

    fun load(): Int? = preferences.getInt(KEY, 0).takeIf { it > 0 }

    fun save(tenthsKg: Int?) = preferences.edit {
        if (tenthsKg == null) remove(KEY) else putInt(KEY, tenthsKg)
    }

    private companion object {
        const val KEY = "goal-tenths-kg"
    }
}

/** Highest goal the goal dialog accepts, in kg. */
internal const val MAX_WEEKLY_GOAL_KG = 1000

/** Goal the dialog suggests when none is set, in tenths of a kg. */
internal const val SUGGESTED_WEEKLY_GOAL_TENTHS_KG = 1000

/** This week's footprint measured against the goal, both in tenths of a kg. */
internal data class WeeklyGoalProgress(val usedTenthsKg: Int, val goalTenthsKg: Int) {
    val fraction: Float get() = (usedTenthsKg.toFloat() / goalTenthsKg).coerceIn(0f, 1f)
    val isOver: Boolean get() = usedTenthsKg > goalTenthsKg

    /** Left before reaching the goal, or how far over it you are. Never negative. */
    val differenceTenthsKg: Int get() = kotlin.math.abs(goalTenthsKg - usedTenthsKg)
}

/** Parses the goal dialog's kg input to tenths of a kg, or null if it is empty, zero or above [MAX_WEEKLY_GOAL_KG]. */
internal fun parseWeeklyGoal(input: String): Int? {
    val kg = input.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
    if (kg.signum() <= 0 || kg > MAX_WEEKLY_GOAL_KG.toBigDecimal()) return null
    return kg.movePointRight(1).setScale(0, java.math.RoundingMode.HALF_UP).toInt().takeIf { it > 0 }
}
