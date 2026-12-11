package com.example.carbontracker

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class FoodPhotoReviewTest {
    @get:Rule val compose = createComposeRule()

    private fun service() = FoodScanApi("test", "test", FoodApiTransport { url, _, _, _ ->
        when {
            url.contains("logmeal") -> """{"segmentation_results":[{"recognition_results":[{"name":"apple","prob":0.95}]}]}"""
            url.contains("/search") -> """{"results":[{"id":"apple-total","name":"Apples, raw","unit_type":"Weight","source":"Agribalyse","year":2024,"region":"FR","source_lca_activity":"total","description":"Raw apples"}]}"""
            else -> """{"co2e":0.1234,"co2e_unit":"kg","emission_factor":{"id":"apple-total"}}"""
        }
    })

    @Test fun onlyCalculatedResultsCanBeSavedAndWeightChangesInvalidateThem() {
        var saved: ScanEstimate? = null
        compose.setContent {
            val photo = remember { Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888) }
            val api = remember { service() }
            MaterialTheme {
                FoodPhotoReview(photo,
                    onConfirm = { saved = it }, onCancel = {}, api = api)
            }
        }
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Apples, raw").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Add to report").assertDoesNotExist()
        compose.onNodeWithText("Apples, raw").performScrollTo().performClick()
        compose.onNodeWithText("Food weight (grams)").performScrollTo().performTextReplacement("150")
        compose.onNodeWithText("Calculate carbon footprint").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Add to report").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Food weight (grams)").performScrollTo().performTextReplacement("200")
        compose.onNodeWithText("Add to report").assertDoesNotExist()
        compose.onNodeWithText("Calculate carbon footprint").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("Add to report").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Add to report").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(200, saved!!.grams) }
    }

    @Test fun apiScanSurvivesReloadRemoveAndUndo() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = FoodLogStore(context, todayKey = { "test-api-scan" })
        val scan = ScanEstimate("apple", 150, 0.1234,
            FoodEmissionFactor("apple-total", "Apples, raw", "Agribalyse", "FR", 2024, "Raw apples", "total"))
        val entry = FoodEntry("api-scan-test", true, scanEstimate = scan)
        try {
            store.add(entry, hour = 18)
            assertEquals(18, store.loggedHoursOn("test-api-scan")[entry.id])
            assertEquals(entry, FoodLogStore(context, todayKey = { "test-api-scan" }).loadToday().single())
            store.remove(entry.id)
            assertTrue(store.loadToday().isEmpty())
            assertEquals(entry, store.undoRemove().single())
            store.undoAdd(entry.id, "test-api-scan")
            assertTrue(store.loadToday().isEmpty())
            assertTrue(store.loggedHoursOn("test-api-scan").isEmpty())
        } finally {
            context.getSharedPreferences("food_log", 0).edit()
                .remove("test-api-scan").remove("removed-test-api-scan").remove("hours-test-api-scan").commit()
        }
    }
}
