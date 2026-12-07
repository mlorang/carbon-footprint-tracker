package com.example.carbontracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.util.Calendar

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
    val hourOfDay: Int
)

internal class TripLogStore(context: Context) {
    private val preferences = context.getSharedPreferences("car_trip_log", Context.MODE_PRIVATE)

    fun tripsOn(date: Calendar): List<LoggedTrip> {
        val trips = readTrips(FoodLogStore.dayKey(date))
        return List(trips.length()) { index ->
            val trip = trips.getJSONObject(index)
            LoggedTrip(
                mode = TransportMode.valueOf(trip.optString("mode", TransportMode.Car.name)),
                miles = trip.getString("miles").toBigDecimal(),
                footprintKg = trip.getString("footprintKg").toBigDecimal(),
                hourOfDay = trip.getInt("hour")
            )
        }
    }

    fun add(mode: TransportMode, miles: BigDecimal, footprintKg: BigDecimal) {
        val now = Calendar.getInstance()
        val key = FoodLogStore.dayKey(now)
        val trip = JSONObject()
            .put("mode", mode.name)
            .put("miles", miles.toPlainString())
            .put("footprintKg", footprintKg.toPlainString())
            .put("hour", now.get(Calendar.HOUR_OF_DAY))
        preferences.edit().putString(key, readTrips(key).put(trip).toString()).apply()
    }

    private fun readTrips(key: String): JSONArray =
        JSONArray(preferences.getString(key, "[]") ?: "[]")
}
