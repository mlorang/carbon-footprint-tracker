package com.example.carbontracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class SampleFood(val labelRes: Int, val tenthsKgPerServing: Int) {
    ProteinBar(R.string.manual_food_protein_bar, 7),
    Apple(R.string.manual_food_apple, 1),
    Sandwich(R.string.manual_food_sandwich, 12)
}

internal enum class DefaultScanFood(val labelRes: Int, val photoRes: Int, val tenthsKg: Int) {
    ProteinBar(R.string.manual_food_protein_bar, R.drawable.food_scan_protein_bar, 7),
    Apple(R.string.manual_food_apple, R.drawable.food_scan_apple, 1),
    TurkeySandwich(R.string.food_scan_turkey_sandwich, R.drawable.food_scan_sandwich, 12),
    MargheritaPizza(R.string.food_scan_margherita_pizza, R.drawable.food_scan_pizza, 9),
    ChickpeaSalad(R.string.food_scan_chickpea_salad, R.drawable.food_scan_salad, 3),
    Cheeseburger(R.string.food_scan_cheeseburger, R.drawable.food_scan_burger, 40)
}

internal data class FoodEntry(
    val id: String,
    val captured: Boolean,
    val manualFood: SampleFood? = null,
    val servings: Int = 1,
    val scanEstimate: ScanEstimate? = null,
    val defaultScanFood: DefaultScanFood? = null
) {
    init {
        require(scanEstimate == null || (captured && manualFood == null && servings == 1))
        require(defaultScanFood == null || (!captured && manualFood == null))
        require(servings in 1..9)
        require(manualFood != null || servings == 1)
    }

    val footprintTenthsKg: Int
        get() = scanEstimate?.tenthsKg ?: defaultScanFood?.tenthsKg ?: (manualFood?.tenthsKgPerServing ?: SAMPLE_FOOD_TENTHS_KG) * servings
}

// Legacy photos and the explicitly labeled demo retain their original estimate.
internal const val SAMPLE_FOOD_TENTHS_KG = 7

internal fun footprintLabel(tenthsKg: Int): String =
    if (tenthsKg % 10 == 0) "${tenthsKg / 10}" else "${tenthsKg / 10}.${tenthsKg % 10}"

internal class FoodLogStore(
    context: Context,
    private val todayKey: () -> String = {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
) {
    private val preferences = context.getSharedPreferences("food_log", Context.MODE_PRIVATE)

    fun loadToday(): List<FoodEntry> = load(todayKey())

    private fun load(key: String): List<FoodEntry> {
        val saved = JSONArray(preferences.getString(key, "[]") ?: "[]")
        return List(saved.length()) { index ->
            decodeEntry(saved.getJSONObject(index))
        }
    }

    fun add(entry: FoodEntry): List<FoodEntry> {
        val key = todayKey()
        val entries = load(key)
        // A review can only be confirmed once, including repeated UI callbacks.
        if (entries.any { it.id == entry.id }) return entries
        val updated = entries + entry
        preferences.edit().putString(key, encodeEntries(updated)).apply()
        return updated
    }

    fun removedToday(): FoodEntry? = preferences.getString("removed-${todayKey()}", null)
        ?.let { decodeEntry(JSONObject(it).getJSONObject("entry")) }

    fun updateManual(id: String, food: SampleFood, servings: Int): List<FoodEntry> {
        val key = todayKey()
        val entries = load(key)
        val original = entries.find { it.id == id && it.manualFood != null } ?: return entries
        val edited = original.copy(manualFood = food, servings = servings)
        val updated = entries.map { if (it.id == id) edited else it }
        preferences.edit().putString(key, encodeEntries(updated)).apply()
        return updated
    }

    fun remove(id: String): List<FoodEntry> {
        val key = todayKey()
        val entries = load(key)
        val index = entries.indexOfFirst { it.id == id }
        if (index < 0) return entries
        val removed = JSONObject().put("entry", encodeEntry(entries[index])).put("index", index)
        val updated = entries.filterNot { it.id == id }
        // Save the removal and undo record together, so recreation cannot lose either half.
        preferences.edit()
            .putString(key, encodeEntries(updated))
            .putString("removed-$key", removed.toString())
            .apply()
        return updated
    }

    fun undoRemove(): List<FoodEntry> {
        val key = todayKey()
        val entries = load(key)
        val removed = preferences.getString("removed-$key", null)?.let(::JSONObject) ?: return entries
        val entry = decodeEntry(removed.getJSONObject("entry"))
        val updated = entries.toMutableList()
        if (entries.none { it.id == entry.id }) {
            updated.add(removed.getInt("index").coerceIn(0, updated.size), entry)
        }
        preferences.edit().putString(key, encodeEntries(updated)).remove("removed-$key").apply()
        return updated
    }

    private fun encodeEntries(entries: List<FoodEntry>): String =
        JSONArray().apply { entries.forEach { put(encodeEntry(it)) } }.toString()

    private fun encodeEntry(entry: FoodEntry): JSONObject =
        JSONObject().put("id", entry.id).put("captured", entry.captured)
            .put("manualFood", entry.manualFood?.name ?: "").put("servings", entry.servings)
            .put("scanEstimate", entry.scanEstimate?.toJson())
            .put("defaultScanFood", entry.defaultScanFood?.name)

    private fun decodeEntry(entry: JSONObject): FoodEntry = FoodEntry(
        entry.getString("id"),
        entry.getBoolean("captured"),
        entry.optString("manualFood").takeIf { it.isNotEmpty() }?.let(SampleFood::valueOf),
        entry.optInt("servings", 1),
        entry.optJSONObject("scanEstimate")?.let(::scanEstimateFromJson),
        DefaultScanFood.entries.find { it.name == entry.optString("defaultScanFood") }
    )
}

internal fun ScanEstimate.toJson(): JSONObject = JSONObject()
    .put("foodName", foodName).put("grams", grams).put("co2eKg", co2eKg)
    .put("notices", notices)
    .put("factor", JSONObject().put("id", factor.id).put("name", factor.name)
        .put("source", factor.source).put("region", factor.region).put("year", factor.year)
        .put("description", factor.description).put("boundary", factor.boundary))

internal fun scanEstimateFromJson(json: JSONObject): ScanEstimate {
    val factor = json.getJSONObject("factor")
    return ScanEstimate(json.getString("foodName"), json.getInt("grams"), json.getDouble("co2eKg"),
        FoodEmissionFactor(factor.getString("id"), factor.getString("name"), factor.getString("source"),
            factor.getString("region"), factor.getInt("year"), factor.getString("description"),
            factor.getString("boundary")), json.optString("notices"))
}
