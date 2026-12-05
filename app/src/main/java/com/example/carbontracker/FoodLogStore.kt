package com.example.carbontracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class FoodEntry(val id: String, val captured: Boolean)

// This increment uses the prototype's estimate for both default and captured photos.
internal const val SAMPLE_FOOD_TENTHS_KG = 7

internal fun footprintLabel(tenthsKg: Int): String =
    if (tenthsKg % 10 == 0) "${tenthsKg / 10}" else "${tenthsKg / 10}.${tenthsKg % 10}"

internal class FoodLogStore(context: Context) {
    private val preferences = context.getSharedPreferences("food_log", Context.MODE_PRIVATE)

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun loadToday(): List<FoodEntry> = load(todayKey())

    private fun load(key: String): List<FoodEntry> {
        val saved = JSONArray(preferences.getString(key, "[]") ?: "[]")
        return List(saved.length()) { index ->
            val entry = saved.getJSONObject(index)
            FoodEntry(entry.getString("id"), entry.getBoolean("captured"))
        }
    }

    fun add(id: String, captured: Boolean): List<FoodEntry> {
        val key = todayKey()
        val entries = load(key)
        // A review can only be confirmed once, including repeated UI callbacks.
        if (entries.any { it.id == id }) return entries
        val updated = entries + FoodEntry(id, captured)
        val saved = JSONArray()
        updated.forEach { entry ->
            saved.put(JSONObject().put("id", entry.id).put("captured", entry.captured))
        }
        preferences.edit().putString(key, saved.toString()).apply()
        return updated
    }
}
