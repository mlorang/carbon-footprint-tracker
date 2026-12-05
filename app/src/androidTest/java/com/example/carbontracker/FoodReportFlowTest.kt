package com.example.carbontracker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

class FoodReportFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun clearLog() {
        clearPreferences()
        compose.activityRule.scenario.recreate()
    }

    @After
    fun tearDown() = clearPreferences()

    private fun clearPreferences() {
        InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("food_log", 0).edit().clear().commit()
    }

    @Test
    fun confirmedDefaultAppearsInReportAndSurvivesRecreation() {
        compose.onNodeWithText("Scan food").performClick()
        compose.onNodeWithText("Use default").performScrollTo().performClick()
        compose.onNodeWithText("Add to report").performScrollTo().performClick()
        compose.onNodeWithText("Entry added").assertIsDisplayed()
        compose.onNodeWithText("View report").performClick()
        compose.onNodeWithText("Protein bar · default photo").assertIsDisplayed()
        compose.onNodeWithText("0.7 kg CO₂e").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Protein bar · default photo").assertIsDisplayed()
        compose.onNodeWithText("Home").performClick()
        compose.onAllNodesWithText("26.7 kg CO₂e").assertCountEquals(2)
    }

    @Test
    fun leavingReviewWithoutConfirmingDoesNotLogFood() {
        compose.onNodeWithText("Scan").performClick()
        compose.onNodeWithText("Use default").performScrollTo().performClick()
        compose.onNodeWithText("Back to scan").performScrollTo().performClick()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("0 kg CO₂e").assertIsDisplayed()
        compose.onNodeWithText("No food logged yet. Scan an item and select Add to report to see it here.")
            .assertIsDisplayed()
    }

    @Test
    fun repeatedConfirmationIsIgnoredButNewScansAreSeparateEntries() {
        val store = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
        store.add("first-review", false)
        store.add("first-review", false)
        assertEquals(1, store.loadToday().size)
        store.add("second-review", true)
        val reloaded = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext).loadToday()
        assertEquals(listOf(FoodEntry("first-review", false), FoodEntry("second-review", true)), reloaded)
        assertEquals("1.4", footprintLabel(reloaded.size * SAMPLE_FOOD_TENTHS_KG))
    }
}
