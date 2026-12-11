package com.example.carbontracker

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

internal data class RecognizedFood(val name: String, val confidence: Double)
internal data class FoodEmissionFactor(
    val id: String, val name: String, val source: String, val region: String,
    val year: Int, val description: String, val boundary: String
)
internal data class ScanEstimate(
    val foodName: String, val grams: Int, val co2eKg: Double,
    val factor: FoodEmissionFactor, val notices: String = ""
) {
    init {
        require(foodName.isNotBlank() && grams in 1..10000)
        require(co2eKg.isFinite() && co2eKg >= 0 && co2eKg < 100000)
    }
    val tenthsKg: Int get() = kotlin.math.round(co2eKg * 10).toInt()
}

/** Injectable at the HTTP boundary so protocol handling can be tested without paid calls. */
internal fun interface FoodApiTransport {
    fun request(url: String, token: String, contentType: String?, body: ByteArray?): String
}

internal class FoodApiException(message: String) : IOException(message)

internal class UrlFoodApiTransport : FoodApiTransport {
    override fun request(url: String, token: String, contentType: String?, body: ByteArray?): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType)
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            when (val status = connection.responseCode) {
                in 200..299 -> return connection.inputStream.bufferedReader().use { it.readText() }
                401, 403 -> throw FoodApiException("API access denied. Check the configured token and your plan’s data access.")
                429 -> throw FoodApiException("API request limit reached. Please try again later.")
                else -> throw FoodApiException("The food service returned HTTP $status. Please try again.")
            }
        } finally {
            connection.disconnect()
        }
    }
}

/** LogMeal computer vision + Climatiq's deterministic estimate endpoint; no LLM endpoints. */
internal class FoodScanApi(
    private val logMealToken: String,
    private val climatiqToken: String,
    private val transport: FoodApiTransport = UrlFoodApiTransport()
) {
    val configured: Boolean get() = logMealToken.isNotBlank() && climatiqToken.isNotBlank()

    fun recognize(jpeg: ByteArray): List<RecognizedFood> {
        checkConfigured()
        val boundary = "food-${UUID.randomUUID()}"
        val prefix = ("--$boundary\r\nContent-Disposition: form-data; name=\"image\"; " +
            "filename=\"food.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n").toByteArray()
        val body = prefix + jpeg + "\r\n--$boundary--\r\n".toByteArray()
        val response = JSONObject(transport.request(
            "https://api.logmeal.com/v2/image/segmentation/complete/v1.0?language=eng",
            logMealToken, "multipart/form-data; boundary=$boundary", body
        ))
        val segments = response.optJSONArray("segmentation_results") ?: JSONArray()
        val candidates = mutableListOf<RecognizedFood>()
        for (i in 0 until segments.length()) {
            val foods = segments.getJSONObject(i).optJSONArray("recognition_results") ?: continue
            for (j in 0 until foods.length()) {
                val food = foods.getJSONObject(j)
                val name = food.optString("name").trim()
                val confidence = food.optDouble("prob", Double.NaN)
                if (name.isNotEmpty() && confidence.isFinite() && confidence in 0.0..1.0) {
                    candidates += RecognizedFood(name, confidence)
                }
            }
        }
        return candidates.sortedByDescending { it.confidence }.distinctBy { it.name }.take(10)
            .ifEmpty { throw FoodApiException("No food recognized. Retake a clear photo of one food, or enter it manually.") }
    }

    fun searchFactors(food: String): List<FoodEmissionFactor> {
        checkConfigured()
        require(food.isNotBlank())
        val query = URLEncoder.encode(food.trim(), "UTF-8")
        val response = JSONObject(transport.request(
            "https://api.climatiq.io/data/v1/search?query=$query&data_version=39" +
                "&category=Food+Production&unit_type=Weight&source_lca_activity=total&results_per_page=20",
            climatiqToken, null, null
        ))
        val results = response.getJSONArray("results")
        return (0 until results.length()).map { results.getJSONObject(it) }
            .filter { it.optString("unit_type") == "Weight" && it.optString("source_lca_activity") == "total" }
            .map { FoodEmissionFactor(
                it.getString("id"), it.getString("name"), it.getString("source"),
                it.optString("region"), it.getInt("year"), it.optString("description"),
                it.getString("source_lca_activity")
            ) }
    }

    fun estimate(food: String, grams: Int, factor: FoodEmissionFactor): ScanEstimate {
        checkConfigured()
        require(grams in 1..10000)
        val body = JSONObject()
            .put("emission_factor", JSONObject().put("id", factor.id))
            .put("parameters", JSONObject().put("weight", grams / 1000.0).put("weight_unit", "kg"))
        val response = JSONObject(transport.request(
            "https://api.climatiq.io/data/v1/estimate", climatiqToken,
            "application/json", body.toString().toByteArray()
        ))
        val kg = response.getDouble("co2e")
        if (response.getString("co2e_unit") != "kg" || !kg.isFinite() || kg < 0 || kg >= 100000 ||
            response.getJSONObject("emission_factor").getString("id") != factor.id) {
            throw FoodApiException("The carbon service returned an invalid estimate. Please try again.")
        }
        val notices = response.optJSONArray("notices") ?: JSONArray()
        return ScanEstimate(food, grams, kg, factor,
            (0 until notices.length()).joinToString("\n") { notices.getJSONObject(it).optString("message") })
    }

    private fun checkConfigured() {
        if (!configured) throw FoodApiException("Food scanning needs API setup. You can enter food manually until scanning is configured.")
    }
}
