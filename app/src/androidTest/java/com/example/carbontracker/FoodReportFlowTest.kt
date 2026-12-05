package com.example.carbontracker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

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
        store.add(FoodEntry("first-review", false))
        store.add(FoodEntry("first-review", false))
        assertEquals(1, store.loadToday().size)
        store.add(FoodEntry("second-review", true))
        val reloaded = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext).loadToday()
        assertEquals(listOf(FoodEntry("first-review", false), FoodEntry("second-review", true)), reloaded)
        assertEquals("1.4", footprintLabel(reloaded.size * SAMPLE_FOOD_TENTHS_KG))
    }

    @Test
    fun manualFoodUsesServingsAndSurvivesRecreation() {
        compose.onNodeWithText("Scan").performClick()
        compose.onNodeWithText("Enter food manually").performScrollTo().performClick()
        compose.onNodeWithText("Sandwich").performClick()
        compose.onNodeWithText("Servings").performTextReplacement("2")
        compose.onNodeWithText("Review food").performScrollTo().performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Servings: 2").assertIsDisplayed()
        compose.onNodeWithText("Sample estimate · 2.4 kg CO₂e").assertIsDisplayed()
        compose.onNodeWithText("Add to report").performScrollTo().performClick()
        compose.onNodeWithText("View report").performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Sandwich").assertIsDisplayed()
        compose.onNodeWithText("Servings: 2").assertIsDisplayed()
        compose.onNodeWithText("2.4 kg CO₂e").assertIsDisplayed()
        compose.onNodeWithText("Home").performClick()
        compose.onAllNodesWithText("28.4 kg CO₂e").assertCountEquals(2)
    }

    @Test
    fun invalidServingsCannotBeReviewedAndCancelAddsNothing() {
        compose.onNodeWithText("Scan").performClick()
        compose.onNodeWithText("Enter food manually").performScrollTo().performClick()
        for (input in listOf("", "0", "10")) {
            compose.onNodeWithText("Servings").performTextReplacement(input)
            compose.onNodeWithText("Review food").assertIsNotEnabled()
        }
        compose.onNodeWithText("Back to scan").performScrollTo().performClick()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("0 kg CO₂e").assertIsDisplayed()
    }

    @Test
    fun legacyPhotoEntriesStillLoadAlongsideManualEntries() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val key = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        context.getSharedPreferences("food_log", 0).edit()
            .putString(key, """[{"id":"legacy-photo","captured":true}]""").commit()
        val store = FoodLogStore(context)
        store.add(FoodEntry("manual-review", false, SampleFood.Apple, 3))
        val entries = store.loadToday()
        assertEquals(FoodEntry("legacy-photo", true), entries.first())
        assertEquals(SampleFood.Apple, entries.last().manualFood)
        assertEquals(3, entries.last().servings)
        assertEquals("1", footprintLabel(entries.sumOf { it.footprintTenthsKg }))
    }

    @Test
    fun removalAndUndoUpdateReportHomeAndSurviveRecreation() {
        val store = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
        store.add(FoodEntry("default", false))
        store.add(FoodEntry("sandwich", false, SampleFood.Sandwich, 2))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithContentDescription("Remove Sandwich").performScrollTo().performClick()
        compose.onNodeWithText("Sandwich").assertDoesNotExist()
        compose.onNodeWithText("0.7 kg CO₂e").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Removed: Sandwich").assertIsDisplayed()
        compose.onNodeWithText("Home").performClick()
        compose.onAllNodesWithText("26.7 kg CO₂e").assertCountEquals(2)
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("Undo").performClick()
        compose.onNodeWithText("Removed: Sandwich").assertDoesNotExist()
        compose.onNodeWithText("3.1 kg CO₂e").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        assertEquals(listOf("default", "sandwich"), store.loadToday().map { it.id })
        compose.onNodeWithText("Home").performClick()
        compose.onAllNodesWithText("29.1 kg CO₂e").assertCountEquals(2)
    }

    @Test
    fun removalOfSameNamedEntriesUsesIdAndUndoRestoresOriginalPositionOnce() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = FoodLogStore(context)
        val first = FoodEntry("first", false)
        val second = FoodEntry("second", false)
        val third = FoodEntry("third", false, SampleFood.Apple, 3)
        listOf(first, second, third).forEach { store.add(it) }
        assertEquals(listOf(second, third), store.remove(first.id))
        assertEquals(listOf(second, third), store.remove(first.id))
        val reloaded = FoodLogStore(context)
        assertEquals(first, reloaded.removedToday())
        assertEquals(listOf(first, second, third), reloaded.undoRemove())
        assertEquals(listOf(first, second, third), reloaded.undoRemove())
        assertNull(reloaded.removedToday())
        reloaded.remove(second.id)
        reloaded.remove(third.id)
        assertEquals(listOf(first, third), reloaded.undoRemove())
    }

    @Test
    fun previousDayRemovalCannotBeUndoneIntoTodaysReport() {
        var day = "2026-12-05"
        val store = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext) { day }
        val entry = FoodEntry("yesterday", true)
        store.add(entry)
        store.remove(entry.id)
        day = "2026-12-06"
        assertNull(store.removedToday())
        assertEquals(emptyList<FoodEntry>(), store.undoRemove())
        assertEquals(emptyList<FoodEntry>(), store.loadToday())
    }
}
