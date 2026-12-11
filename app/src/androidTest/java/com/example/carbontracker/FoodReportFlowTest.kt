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
        compose.onNodeWithText("Demo scan").performScrollTo().performClick()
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
    fun scanReviewCanCorrectServingsAndUndoTheSavedEntry() {
        compose.onNodeWithText("Scan").performClick()
        compose.onNodeWithText("Demo scan").performScrollTo().performClick()
        compose.onNodeWithText("Change food").performScrollTo().performClick()
        compose.onNodeWithText("Apple").performClick()
        compose.onNodeWithText("Servings: 1").performScrollTo().performClick()
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("Sample estimate · 0.2 kg CO₂e").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Add to report").performScrollTo().performClick()
        compose.onNodeWithText("Apple added to", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Undo").performScrollTo().performClick()
        compose.onNodeWithText("Add to report").performScrollTo().assertIsDisplayed()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(emptyList<FoodEntry>(), FoodLogStore(context).loadToday())
    }

    @Test
    fun tappingScanTabChangesThePreviewAndReviewsTheVisibleFood() {
        val scanTab = compose.onNodeWithText("Scan")
        scanTab.performClick()
        compose.onNodeWithContentDescription("Partially unwrapped chocolate protein bar").assertIsDisplayed()
        scanTab.performClick()
        compose.onNodeWithContentDescription("Apple").assertIsDisplayed()
        compose.onNodeWithText("Demo scan").performScrollTo().performClick()
        compose.onNodeWithText("Sample estimate · 0.1 kg CO₂e").performScrollTo().assertIsDisplayed()
        scanTab.performClick()
        compose.onNodeWithContentDescription("Turkey sandwich").assertIsDisplayed()
        compose.onNodeWithText("Food scan").assertIsDisplayed()
    }

    @Test
    fun demoScansCyclePhotosAndEstimatesAndSaveTheSelectedFood() {
        compose.onNodeWithText("Scan").performClick()
        compose.onNodeWithText("Demo scan").performScrollTo().performClick()
        val results = listOf(
            "Partially unwrapped chocolate protein bar" to "0.7",
            "Apple" to "0.1",
            "Turkey sandwich" to "1.2",
            "Lentil bowl" to "0.4",
            "Chicken tacos" to "1.8",
            "Beef cheeseburger" to "4.5",
            "Salmon plate" to "2.6",
            "Margherita pizza slice" to "0.9"
        )
        for ((photo, estimate) in results) {
            compose.onNodeWithContentDescription(photo).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Sample estimate · $estimate kg CO₂e").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Scan again").performScrollTo().performClick()
        }
        compose.onNodeWithContentDescription(results.first().first).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Scan again").performScrollTo().performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithContentDescription("Apple").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Add to report").performScrollTo().performClick()
        compose.onNodeWithText("View report").performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Apple").assertIsDisplayed()
        compose.onNodeWithText("Sample estimate · 0.1 kg CO₂e").assertIsDisplayed()
    }

    @Test
    fun loggedFoodUpdatesReportSummaryAndDetailedTotals() {
        FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
            .add(FoodEntry("default", false))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("26.7 kg CO₂e").assertIsDisplayed()
        compose.onNodeWithText("Explore detailed reports").performClick()
        compose.onNodeWithText("26.7 kg CO₂e total").assertIsDisplayed()
        compose.onNodeWithText("6.7 kg CO₂e").assertIsDisplayed()
    }

    @Test
    fun loggedFoodUpdatesWeeklyTrendTotal() {
        FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
            .add(FoodEntry("default", false))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("View weekly trend").performClick()
        compose.onNodeWithText("97.7 kg CO₂e", substring = true).assertIsDisplayed()
    }

    @Test
    fun summaryFoodDetailsListLoggedItemsByDefault() {
        FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
            .add(FoodEntry("default", false))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("View: Food").assertIsDisplayed()
        compose.onNodeWithText("Protein bar · default photo").assertIsDisplayed()
        compose.onNodeWithText("Sample food baseline").assertIsDisplayed()
    }

    @Test
    fun detailedReportShowsScannedItemInItsChosenTimeBucket() {
        FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
            .add(FoodEntry("default", false), hour = 13)
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("Explore detailed reports").performClick()
        compose.onNodeWithText("12–2p · Protein bar · default photo · 0.7 kg CO₂e").assertIsDisplayed()
    }

    @Test
    fun leavingReviewWithoutConfirmingDoesNotLogFood() {
        compose.onNodeWithText("Scan").performClick()
        compose.onNodeWithText("Demo scan").performScrollTo().performClick()
        compose.onNodeWithText("Back to scan").performScrollTo().performClick()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("View food log").performClick()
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
        compose.onNodeWithText("View food log").performClick()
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
        compose.onNodeWithText("View food log").performClick()
        compose.onNodeWithContentDescription("Remove Sandwich").performScrollTo().performClick()
        compose.onNodeWithText("Sandwich").assertDoesNotExist()
        compose.onNodeWithText("0.7 kg CO₂e").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Removed: Sandwich").assertIsDisplayed()
        compose.onNodeWithText("Home").performClick()
        compose.onAllNodesWithText("26.7 kg CO₂e").assertCountEquals(2)
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("View food log").performClick()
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

    @Test
    fun editPreservesIdentityAndDraftAcrossRecreationAndUpdatesTotals() {
        val store = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
        store.add(FoodEntry("manual", false, SampleFood.Apple))
        store.add(FoodEntry("photo", false))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("View food log").performClick()
        compose.onNodeWithContentDescription("Edit Apple").performScrollTo().performClick()
        compose.onNodeWithText("Edit food entry").assertIsDisplayed()
        compose.onNodeWithText("Servings").performTextReplacement("10")
        compose.onNodeWithText("Save changes").assertIsNotEnabled()
        compose.onNodeWithText("Sandwich").performScrollTo().performClick()
        compose.onNodeWithText("Servings").performTextReplacement("2")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Sample estimate · 2.4 kg CO₂e").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Save changes").performScrollTo().performClick()
        compose.onNodeWithText("3.1 kg CO₂e").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        assertEquals(
            listOf(FoodEntry("manual", false, SampleFood.Sandwich, 2), FoodEntry("photo", false)),
            store.loadToday()
        )
        compose.onNodeWithText("Home").performClick()
        compose.onAllNodesWithText("29.1 kg CO₂e").assertCountEquals(2)
    }

    @Test
    fun cancelAndAndroidBackDiscardEdits() {
        val store = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = FoodEntry("manual", false, SampleFood.Apple, 2)
        store.add(original)
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Report").performClick()
        compose.onNodeWithText("View food log").performClick()
        compose.onNodeWithContentDescription("Edit Apple").performScrollTo().performClick()
        compose.onNodeWithText("Sandwich").performClick()
        compose.onNodeWithText("Servings").performTextReplacement("4")
        compose.onNodeWithText("Cancel").performScrollTo().performClick()
        compose.onNodeWithText("Today’s food report").assertIsDisplayed()
        assertEquals(listOf(original), store.loadToday())
        compose.onNodeWithContentDescription("Edit Apple").performScrollTo().performClick()
        compose.onNodeWithText("Servings").performTextReplacement("3")
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Today’s food report").assertIsDisplayed()
        assertEquals(listOf(original), store.loadToday())
    }

    @Test
    fun editsTargetOneIdAndCannotRecreateRemovedEntriesOrChangePhotoEntries() {
        val store = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
        val first = FoodEntry("first", false, SampleFood.Apple)
        val second = FoodEntry("second", false, SampleFood.Apple, 2)
        val photo = FoodEntry("photo", true)
        listOf(first, second, photo).forEach { store.add(it) }
        val edited = first.copy(manualFood = SampleFood.Sandwich, servings = 3)
        repeat(2) { store.updateManual(first.id, SampleFood.Sandwich, 3) }
        assertEquals(listOf(edited, second, photo), store.loadToday())
        store.updateManual(photo.id, SampleFood.Apple, 2)
        assertEquals(photo, store.loadToday().last())
        store.remove(first.id)
        assertEquals(listOf(second, photo), store.updateManual(first.id, SampleFood.Apple, 4))
        assertEquals(edited, store.removedToday())
        assertEquals(listOf(edited, second, photo), store.undoRemove())
    }

    @Test
    fun editsDoNotMovePreviousDaysEntriesIntoToday() {
        var day = "2026-12-05"
        val store = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext) { day }
        val original = FoodEntry("yesterday", false, SampleFood.Apple, 2)
        store.add(original)
        day = "2026-12-06"
        assertEquals(emptyList<FoodEntry>(), store.updateManual(original.id, SampleFood.Sandwich, 3))
        day = "2026-12-05"
        assertEquals(listOf(original), store.loadToday())
    }

    @Test
    fun leaderboardOpensFromTabAndHomeAndRanksLoggedFood() {
        compose.onNodeWithText("Ranks").performClick()
        compose.onNodeWithText("3 of 8").assertIsDisplayed()
        compose.onNodeWithText("4 kg CO₂e more than Maya R.").assertIsDisplayed()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("YOUR FOOTPRINT TODAY").assertIsDisplayed()

        val store = FoodLogStore(InstrumentationRegistry.getInstrumentation().targetContext)
        store.add(FoodEntry("sandwiches", false, SampleFood.Sandwich, 9))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("View full leaderboard").performScrollTo().performClick()
        compose.onNodeWithText("7 of 8").assertIsDisplayed()
        compose.onNodeWithText("1.8 kg CO₂e more than Leo D.").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Leaderboard").assertIsDisplayed()
    }
}
