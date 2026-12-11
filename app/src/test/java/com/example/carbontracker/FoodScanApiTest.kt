package com.example.carbontracker

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class FoodScanApiTest {
    private val factor = FoodEmissionFactor("apple-total", "Apples, raw", "Agribalyse", "FR", 2024, "Raw apples", "total")
    private fun api(reply: (String, String, String?, ByteArray?) -> String) =
        FoodScanApi("recognition-token", "carbon-token", FoodApiTransport(reply))

    @Test fun recognitionUploadsJpegAndSortsDistinctCandidates() {
        val result = api { url, token, type, body ->
            assertTrue(url.startsWith("https://api.logmeal.com/v2/image/segmentation/complete/v1.0"))
            assertEquals("recognition-token", token)
            assertTrue(type!!.startsWith("multipart/form-data; boundary="))
            val payload = body!!.toString(Charsets.UTF_8)
            assertTrue(payload.contains("name=\"image\"; filename=\"food.jpg\""))
            assertTrue(payload.contains("jpeg-fixture"))
            """{"segmentation_results":[{"recognition_results":[
              {"name":"pear","prob":0.3},{"name":"apple","prob":0.95},
              {"name":"apple","prob":0.8},{"name":"invalid","prob":4}]}]}"""
        }.recognize("jpeg-fixture".toByteArray())
        assertEquals(listOf("apple", "pear"), result.map { it.name })
    }

    @Test(expected = FoodApiException::class) fun emptyRecognitionDoesNotProducePlaceholder() {
        api { _, _, _, _ -> """{"segmentation_results":[]}""" }.recognize(byteArrayOf(1))
    }

    @Test fun searchRequiresWeightBasedTotalFoodFootprints() {
        val result = api { url, token, type, body ->
            assertTrue(url.contains("query=apple+pie"))
            assertTrue(url.contains("category=Food+Production"))
            assertTrue(url.contains("unit_type=Weight"))
            assertTrue(url.contains("source_lca_activity=total"))
            assertEquals("carbon-token", token)
            assertNull(type); assertNull(body)
            """{"results":[
              {"id":"apple-total","name":"Apples, raw","unit_type":"Weight","source":"Agribalyse","year":2024,"region":"FR","source_lca_activity":"total"},
              {"id":"bad","unit_type":"Money","source_lca_activity":"total"},
              {"id":"partial","unit_type":"Weight","source_lca_activity":"transport"}]}"""
        }.searchFactors("apple pie")
        assertEquals(listOf("apple-total"), result.map { it.id })
    }

    @Test fun noMatchingFactorsStaysEmpty() {
        assertTrue(api { _, _, _, _ -> """{"results":[]}""" }.searchFactors("unknown").isEmpty())
    }

    @Test fun estimateConvertsGramsToKgAndUsesExactSelectedFactor() {
        val result = api { url, token, type, body ->
            assertEquals("https://api.climatiq.io/data/v1/estimate", url)
            assertEquals("carbon-token", token)
            assertEquals("application/json", type)
            val request = JSONObject(body!!.toString(Charsets.UTF_8))
            assertEquals("apple-total", request.getJSONObject("emission_factor").getString("id"))
            assertEquals(0.15, request.getJSONObject("parameters").getDouble("weight"), 0.00001)
            assertEquals("kg", request.getJSONObject("parameters").getString("weight_unit"))
            """{"co2e":0.1234,"co2e_unit":"kg","emission_factor":{"id":"apple-total"},"notices":[{"message":"Regional average"}]}"""
        }.estimate("apple", 150, factor)
        assertEquals(0.1234, result.co2eKg, 0.00001)
        assertEquals(1, result.tenthsKg)
        assertEquals("Regional average", result.notices)
        assertEquals(1, FoodEntry("scan", true, scanEstimate = result).footprintTenthsKg)
    }

    @Test fun invalidUnitsNegativeValuesAndMismatchedFactorsAreRejected() {
        for (reply in listOf(
            """{"co2e":1,"co2e_unit":"g","emission_factor":{"id":"apple-total"}}""",
            """{"co2e":-1,"co2e_unit":"kg","emission_factor":{"id":"apple-total"}}""",
            """{"co2e":1,"co2e_unit":"kg","emission_factor":{"id":"different"}}"""
        )) {
            try { api { _, _, _, _ -> reply }.estimate("apple", 150, factor); fail("Invalid estimate accepted") }
            catch (_: FoodApiException) { }
        }
    }

    @Test fun missingCredentialsNeverSendPhoto() {
        val service = FoodScanApi("", "", FoodApiTransport { _, _, _, _ -> error("Unexpected upload") })
        assertFalse(service.configured)
        try { service.recognize(byteArrayOf(1)); fail("Expected setup error") }
        catch (e: FoodApiException) { assertTrue(e.message!!.contains("API setup")) }
    }

    @Test fun scanEstimateRoundTripsWithSourceAndPrecision() {
        val original = ScanEstimate("apple", 150, 0.12345, factor, "Regional average")
        assertEquals(original, scanEstimateFromJson(JSONObject(original.toJson().toString())))
    }

    @Test(expected = IllegalArgumentException::class) fun invalidPortionCannotBeEstimated() {
        api { _, _, _, _ -> error("Unexpected request") }.estimate("apple", 0, factor)
    }

    @Test(expected = IllegalArgumentException::class) fun manualFoodCannotOverrideApiEstimate() {
        FoodEntry("invalid", false, SampleFood.Apple, scanEstimate = ScanEstimate("apple", 150, 0.1, factor))
    }
}
