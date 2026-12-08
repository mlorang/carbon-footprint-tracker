package com.example.carbontracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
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
    Train("Train", BigDecimal("0.097"));

    fun estimateFootprint(miles: BigDecimal, customCarRate: BigDecimal? = null): BigDecimal =
        if (this == Car && customCarRate != null) {
            miles.multiply(customCarRate).setScale(2, RoundingMode.HALF_UP)
        } else {
            miles.multiply(kgCo2ePerMile)
        }
}

internal data class LoggedTrip(
    val mode: TransportMode,
    val miles: BigDecimal,
    val footprintKg: BigDecimal,
    val hourOfDay: Int,
    val id: String = "",
    val vehicleName: String? = null,
    val carRate: BigDecimal? = null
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
            val mode = TransportMode.valueOf(trip.optString("mode", TransportMode.Car.name))
            val carRate = trip.optString("carRate").toBigDecimalOrNull()
            val savedFootprint = trip.getString("footprintKg").toBigDecimal()
            val footprint = if (mode == TransportMode.Car && carRate != null) {
                savedFootprint.setScale(2, RoundingMode.HALF_UP)
            } else {
                savedFootprint
            }
            if (footprint != savedFootprint) {
                trip.put("footprintKg", footprint.toPlainString())
                needsSave = true
            }
            LoggedTrip(
                mode = mode,
                miles = trip.getString("miles").toBigDecimal(),
                footprintKg = footprint,
                hourOfDay = trip.getInt("hour"),
                id = trip.getString("id"),
                vehicleName = trip.optString("vehicleName").takeIf { it.isNotBlank() },
                carRate = carRate
            )
        }
        if (needsSave) saveTrips(key, trips)
        return entries
    }

    fun add(mode: TransportMode, miles: BigDecimal, vehicle: VehicleProfile? = null) {
        val now = Calendar.getInstance()
        val key = FoodLogStore.dayKey(now)
        val trip = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("hour", now.get(Calendar.HOUR_OF_DAY))
            .putTripDetails(mode, miles, vehicle?.name, vehicle?.kgPerMile)
        saveTrips(key, readTrips(key).put(trip))
    }

    fun update(date: Calendar, id: String, mode: TransportMode, miles: BigDecimal) {
        val key = FoodLogStore.dayKey(date)
        val trips = readTrips(key)
        val index = findTripIndex(trips, id) ?: return
        val trip = trips.getJSONObject(index)
        trip.putTripDetails(
            mode, miles, trip.optString("vehicleName").takeIf { it.isNotBlank() },
            trip.optString("carRate").toBigDecimalOrNull()
        )
        saveTrips(key, trips)
    }

    fun remove(date: Calendar, id: String) {
        val key = FoodLogStore.dayKey(date)
        val trips = readTrips(key)
        val index = findTripIndex(trips, id) ?: return
        trips.remove(index)
        saveTrips(key, trips)
    }

    private fun JSONObject.putTripDetails(
        mode: TransportMode,
        miles: BigDecimal,
        vehicleName: String?,
        carRate: BigDecimal?
    ): JSONObject {
        val selectedRate = carRate.takeIf { mode == TransportMode.Car }
        return put("mode", mode.name)
            .put("miles", miles.toPlainString())
            .put("vehicleName", vehicleName.takeIf { selectedRate != null })
            .put("carRate", selectedRate?.toPlainString())
            .put("footprintKg", mode.estimateFootprint(miles, selectedRate).toPlainString())
    }

    private fun findTripIndex(trips: JSONArray, id: String): Int? =
        (0 until trips.length()).firstOrNull { trips.getJSONObject(it).optString("id") == id }

    private fun saveTrips(key: String, trips: JSONArray) {
        preferences.edit().putString(key, trips.toString()).apply()
    }

    private fun readTrips(key: String): JSONArray =
        JSONArray(preferences.getString(key, "[]") ?: "[]")
}
