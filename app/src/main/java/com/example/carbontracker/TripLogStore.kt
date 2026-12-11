package com.example.carbontracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.util.Calendar
import java.util.UUID

internal enum class TransportMode(
    val label: String,
    val kgCo2ePerMile: BigDecimal
) {
    Car("Car", BigDecimal("0.3")),
    Walk("Walk", BigDecimal.ZERO),
    Bus("Bus", BigDecimal("0.067")),
    Bike("Bike", BigDecimal.ZERO),
    Train("Train", BigDecimal("0.097"))
}

internal data class LoggedTrip(
    val mode: TransportMode,
    val miles: BigDecimal,
    val footprintKg: BigDecimal,
    val hourOfDay: Int,
    val id: String = ""
)

internal class TripLogStore(context: Context) {
    private val preferences = context.getSharedPreferences("car_trip_log", Context.MODE_PRIVATE)

    fun tripsOn(date: Calendar): List<LoggedTrip> {
        val key = FoodLogStore.dayKey(date)
        val trips = readTrips(key)
        var needsSave = false
        val entries = List(trips.length()) { index ->
            val trip = trips.getJSONObject(index)
            if (!trip.has("id")) {
                trip.put("id", UUID.randomUUID().toString())
                needsSave = true
            }
            LoggedTrip(
                mode = TransportMode.valueOf(trip.optString("mode", TransportMode.Car.name)),
                miles = trip.getString("miles").toBigDecimal(),
                footprintKg = trip.getString("footprintKg").toBigDecimal(),
                hourOfDay = trip.getInt("hour"),
                id = trip.getString("id")
            )
        }
        if (needsSave) saveTrips(key, trips)
        return entries
    }

    fun add(mode: TransportMode, miles: BigDecimal) {
        val now = Calendar.getInstance()
        val key = FoodLogStore.dayKey(now)
        val trip = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("hour", now.get(Calendar.HOUR_OF_DAY))
            .putTripDetails(mode, miles)
        saveTrips(key, readTrips(key).put(trip))
    }

    fun update(date: Calendar, id: String, mode: TransportMode, miles: BigDecimal) {
        val key = FoodLogStore.dayKey(date)
        val trips = readTrips(key)
        val index = findTripIndex(trips, id) ?: return
        trips.getJSONObject(index).putTripDetails(mode, miles)
        saveTrips(key, trips)
    }

    fun remove(date: Calendar, id: String) {
        val key = FoodLogStore.dayKey(date)
        val trips = readTrips(key)
        val index = findTripIndex(trips, id) ?: return
        trips.remove(index)
        saveTrips(key, trips)
    }

    private fun JSONObject.putTripDetails(mode: TransportMode, miles: BigDecimal): JSONObject =
        put("mode", mode.name)
            .put("miles", miles.toPlainString())
            .put("footprintKg", miles.multiply(mode.kgCo2ePerMile).toPlainString())

    private fun findTripIndex(trips: JSONArray, id: String): Int? =
        (0 until trips.length()).firstOrNull { trips.getJSONObject(it).optString("id") == id }

    private fun saveTrips(key: String, trips: JSONArray) {
        preferences.edit().putString(key, trips.toString()).apply()
    }

    private fun readTrips(key: String): JSONArray =
        JSONArray(preferences.getString(key, "[]") ?: "[]")
}
