package com.example.carbontracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal enum class SampleFood(val labelRes: Int, val tenthsKgPerServing: Int) {
    ProteinBar(R.string.manual_food_protein_bar, 7),
    Apple(R.string.manual_food_apple, 1),
    Sandwich(R.string.manual_food_sandwich, 12)
}

internal enum class DemoScanFood(val labelRes: Int, val photoRes: Int, val footprintTenthsKg: Int) {
    ProteinBar(R.string.food_report_default, R.drawable.food_scan_protein_bar, SAMPLE_FOOD_TENTHS_KG),
    Apple(R.string.manual_food_apple, R.drawable.food_scan_apple, 1),
    TurkeySandwich(R.string.food_scan_turkey_sandwich, R.drawable.food_scan_turkey_sandwich, 12),
    LentilBowl(R.string.food_scan_lentil_bowl, R.drawable.food_scan_lentil_bowl, 4),
    ChickenTacos(R.string.food_scan_chicken_tacos, R.drawable.food_scan_chicken_tacos, 18),
    BeefBurger(R.string.food_scan_beef_burger, R.drawable.food_scan_beef_burger, 45),
    SalmonBowl(R.string.food_scan_salmon_plate, R.drawable.food_scan_salmon_plate, 26),
    PizzaSlice(R.string.food_scan_pizza_slice, R.drawable.food_scan_pizza_slice, 9);

    fun next(): DemoScanFood = entries[(ordinal + 1) % entries.size]
}

// Names and values from the earlier six-example build, used to read saved demos.
internal enum class LegacyDefaultFood(val labelRes: Int, val tenthsKg: Int) {
    ProteinBar(R.string.food_report_default, 7),
    Apple(R.string.manual_food_apple, 1),
    TurkeySandwich(R.string.food_scan_turkey_sandwich, 12),
    MargheritaPizza(R.string.food_scan_margherita_pizza, 9),
    ChickpeaSalad(R.string.food_scan_chickpea_salad, 3),
    Cheeseburger(R.string.food_scan_cheeseburger, 40)
}

internal data class FoodEntry(
    val id: String,
    val captured: Boolean,
    val manualFood: SampleFood? = null,
    val servings: Int = 1,
    val demoScanFood: DemoScanFood? = null,
    val scanEstimate: ScanEstimate? = null,
    val legacyDefault: LegacyDefaultFood? = null
) {
    init {
        require(scanEstimate == null || (captured && manualFood == null && demoScanFood == null && legacyDefault == null && servings == 1))
        require(servings in 1..9)
        require(demoScanFood == null || manualFood == null)
    }

    val footprintTenthsKg: Int
        get() = scanEstimate?.tenthsKg ?: (manualFood?.tenthsKgPerServing
            ?: demoScanFood?.footprintTenthsKg ?: legacyDefault?.tenthsKg ?: SAMPLE_FOOD_TENTHS_KG) * servings
}

// Older entries without an attached estimate keep their original sample value.
internal const val SAMPLE_FOOD_TENTHS_KG = 7

internal fun footprintLabel(tenthsKg: Int): String =
    if (tenthsKg % 10 == 0) "${tenthsKg / 10}" else "${tenthsKg / 10}.${tenthsKg % 10}"

// Same name the food report shows for this entry.
internal fun FoodEntry.labelRes(): Int =
    manualFood?.labelRes ?: demoScanFood?.labelRes ?: legacyDefault?.labelRes
        ?: if (captured) R.string.food_report_captured else R.string.food_report_default

internal class FoodLogStore(
    context: Context,
    private val now: () -> Long = { System.currentTimeMillis() },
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

    /** Adds a confirmed entry. [hour] is the hour of day it was eaten, defaulting to the current hour. */
    fun add(entry: FoodEntry, hour: Int = hourOfDay(now()), key: String = todayKey()): List<FoodEntry> {
        val entries = load(key)
        // A review can only be confirmed once, including repeated UI callbacks.
        if (entries.any { it.id == entry.id }) return entries
        val updated = entries + entry
        val hours = savedHours(key).put(entry.id, hour)
        preferences.edit()
            .putString(key, encodeEntries(updated))
            .putString(hoursKey(key), hours.toString())
            .apply()
        return updated
    }

    fun undoAdd(id: String, key: String) {
        val entries = load(key)
        if (entries.none { it.id == id }) return
        val hours = savedHours(key).apply { remove(id) }
        preferences.edit()
            .putString(key, encodeEntries(entries.filterNot { it.id == id }))
            .putString(hoursKey(key), hours.toString())
            .apply()
    }

    /** Entries confirmed on the day with the given key (see [dayKey]). */
    fun entriesOn(key: String): List<FoodEntry> = load(key)

    /** Hour of day (0–23) each entry was confirmed on the day with the given key, keyed by entry id. */
    fun loggedHoursOn(key: String): Map<String, Int> {
        val hours = savedHours(key)
        return hours.keys().asSequence().associateWith { hours.getInt(it) }
    }

    private fun savedHours(key: String): JSONObject =
        JSONObject(preferences.getString(hoursKey(key), "{}") ?: "{}")

    private fun hoursKey(key: String) = "hours-$key"

    private fun hourOfDay(millis: Long): Int =
        Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.HOUR_OF_DAY)

    fun removedToday(): FoodEntry? = preferences.getString("removed-${todayKey()}", null)
        ?.let { decodeEntry(JSONObject(it).getJSONObject("entry")) }

    fun updateManual(
        id: String,
        food: SampleFood,
        servings: Int,
        key: String = todayKey(),
        allowScanned: Boolean = false
    ): List<FoodEntry> {
        val entries = load(key)
        val original = entries.find { it.id == id && it.scanEstimate == null && (it.manualFood != null || allowScanned) } ?: return entries
        val edited = original.copy(manualFood = food, servings = servings, demoScanFood = null, legacyDefault = null)
        val updated = entries.map { if (it.id == id) edited else it }
        preferences.edit().putString(key, encodeEntries(updated)).apply()
        return updated
    }

    fun remove(id: String, key: String = todayKey()): List<FoodEntry> {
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
            .put("demoScanFood", entry.demoScanFood?.name ?: "")
            .put("scanEstimate", entry.scanEstimate?.toJson())
            .put("defaultScanFood", entry.legacyDefault?.name)

    private fun decodeEntry(entry: JSONObject): FoodEntry = FoodEntry(
        entry.getString("id"),
        entry.getBoolean("captured"),
        entry.optString("manualFood").takeIf { it.isNotEmpty() }?.let(SampleFood::valueOf),
        entry.optInt("servings", 1),
        DemoScanFood.entries.find { it.name == entry.optString("demoScanFood") },
        entry.optJSONObject("scanEstimate")?.let(::scanEstimateFromJson),
        LegacyDefaultFood.entries.find { it.name == entry.optString("defaultScanFood") }
    )

    companion object {
        /** The storage key for a calendar day, in the device's time zone. */
        fun dayKey(date: Calendar): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date.time)
    }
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
