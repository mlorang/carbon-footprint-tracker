package com.example.carbontracker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class ReportPage { Summary, Weekly, Detail }

/** The sources the Daily summary's dropdown can show details for. */
private enum class ReportSource(val labelRes: Int) {
    Car(R.string.report_source_car),
    Transit(R.string.report_source_transit),
    Active(R.string.report_source_active),
    Food(R.string.report_source_food)
}

private val TransportMode.reportSource: ReportSource
    get() = when (this) {
        TransportMode.Car -> ReportSource.Car
        TransportMode.Bus, TransportMode.Train -> ReportSource.Transit
        TransportMode.Walk, TransportMode.Bike -> ReportSource.Active
    }

private val ReportGreen = Color(0xFF19664C)
private val ReportSoft = Color(0xFFDFEFE5)
private val ReportInk = Color(0xFF142920)
private val ReportMuted = Color(0xFF4C6458)
private val ReportDark = Color(0xFF132B26)
private val CarColor = Color(0xFF19664C)
private val TransitColor = Color(0xFFDBA96F)
private val FoodColor = Color(0xFF8EBA79)
private val OverGoalColor = Color(0xFFB3261E)

// Colors for individual logged items. Kept apart from the source colors above.
private val ItemPalette = listOf(
    Color(0xFF2F6FB0),
    Color(0xFFB5498C),
    Color(0xFF7A5BC4),
    Color(0xFFE0703A)
)

/** Emissions in kg CO₂e, split by source. */
internal data class SourceKg(val car: Double, val transit: Double, val food: Double) {
    val total: Double get() = car + transit + food
}

/** A confirmed food entry: its footprint in tenths of a kg, the hour it was logged, and its name. */
internal data class LoggedFood(
    val tenthsKg: Int,
    val hourOfDay: Int,
    val labelRes: Int = R.string.food_report_default,
    val entry: FoodEntry? = null
)

/**
 * One chart column. [kg] already includes the [items]; items are drawn as their own
 * segments on top of the day's Food baseline.
 */
internal data class ChartBar(
    val label: String,
    val kg: SourceKg,
    val items: List<LoggedFood> = emptyList()
)

// Sample baselines from the Figma Report page.
private val dailySample = SourceKg(car = 18.2, transit = 1.8, food = 6.0)

private val weeklySample = listOf(
    "Mon" to SourceKg(8.0, 1.0, 3.0),
    "Tue" to SourceKg(10.0, 2.0, 2.0),
    "Wed" to SourceKg(5.0, 1.0, 4.0),
    "Thu" to SourceKg(16.0, 0.0, 5.0),
    "Fri" to SourceKg(5.0, 2.0, 2.0),
    "Sat" to SourceKg(12.0, 0.0, 5.0),
    "Sun" to SourceKg(9.0, 2.0, 3.0)
)

private val timeOfDaySample = listOf(
    "6–8a" to SourceKg(1.1, 0.2, 0.2),
    "8–10a" to SourceKg(2.3, 0.4, 0.2),
    "10–12" to SourceKg(2.1, 0.2, 0.5),
    "12–2p" to SourceKg(3.4, 0.3, 1.6),
    "2–4p" to SourceKg(4.8, 0.2, 0.6),
    "4–6p" to SourceKg(2.9, 0.5, 1.2),
    "6p+" to SourceKg(1.6, 0.0, 1.7)
)

private fun SourceKg.withTrips(trips: List<LoggedTrip>): SourceKg = copy(
    car = car + trips.filter { it.mode.reportSource == ReportSource.Car }.sumOf { it.footprintKg.toDouble() },
    transit = transit + trips.filter { it.mode.reportSource == ReportSource.Transit }.sumOf { it.footprintKg.toDouble() }
)

private fun loggedKg(logged: List<LoggedFood>): Double = logged.sumOf { it.tenthsKg } / 10.0

/** Index into the time-of-day buckets for an hour (0–23). Early morning falls in the first bucket. */
internal fun timeBucketIndex(hourOfDay: Int): Int = when {
    hourOfDay < 8 -> 0
    hourOfDay < 10 -> 1
    hourOfDay < 12 -> 2
    hourOfDay < 14 -> 3
    hourOfDay < 16 -> 4
    hourOfDay < 18 -> 5
    else -> 6
}

/**
 * Weekday column that holds today. Assumed to be Tuesday (index 1) for this demo.
 * Change it to the real weekday index (Monday is 0) to use the real calendar.
 */
internal const val LOGGED_FOOD_WEEKDAY_INDEX = 1

/** The calendar day shown in weekly column [index], with today placed in [LOGGED_FOOD_WEEKDAY_INDEX]. */
internal fun dayInWeek(today: Calendar, index: Int): Calendar =
    (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index - LOGGED_FOOD_WEEKDAY_INDEX) }

/** Adds today's logged entries to the sample daily baseline. */
internal fun dailyUsage(logged: List<LoggedFood>, trips: List<LoggedTrip> = emptyList()): SourceKg =
    dailyUsage(logged.sumOf { it.tenthsKg }, trips)

internal fun dailyUsage(foodTenthsKg: Int, trips: List<LoggedTrip>): SourceKg =
    dailySample.copy(food = dailySample.food + foodTenthsKg / 10.0).withTrips(trips)

internal fun reportFootprintTenthsKg(kg: Double): Int =
    Math.round(kg * 10).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

/** Representative hour for each time-of-day bucket, in bucket order. Used when the user picks a bucket. */
internal val timeBucketStartHours = intArrayOf(7, 9, 11, 13, 15, 17, 19)

internal fun timeBucketLabel(index: Int): String = timeOfDaySample[index].first

internal fun timeOfDayWithLoggedFood(
    logged: List<LoggedFood>,
    trips: List<LoggedTrip> = emptyList()
): List<ChartBar> =
    timeOfDaySample.mapIndexed { index, (label, kg) ->
        val items = logged.filter { timeBucketIndex(it.hourOfDay) == index }
        val bucketTrips = trips.filter { timeBucketIndex(it.hourOfDay) == index }
        ChartBar(label, kg.copy(food = kg.food + loggedKg(items)).withTrips(bucketTrips), items)
    }

/** Each weekday adds entries logged on its date to that day's sample baseline. */
internal fun weeklyWithLoggedFood(
    loggedFoodOn: (Calendar) -> List<LoggedFood>,
    today: Calendar,
    tripsOn: (Calendar) -> List<LoggedTrip> = { emptyList() }
): List<ChartBar> = weeklySample.mapIndexed { index, (label, kg) ->
    val day = dayInWeek(today, index)
    val items = loggedFoodOn(day)
    ChartBar(label, kg.copy(food = kg.food + loggedKg(items)).withTrips(tripsOn(day)), items)
}

/** Report tab: Daily summary, with Weekly trend and Detailed report as sub-pages. */
@Composable
internal fun ReportScreen(
    onFoodLog: () -> Unit,
    loggedFoodOn: (Calendar) -> List<LoggedFood>,
    tripsOn: (Calendar) -> List<LoggedTrip>,
    onRemoveFood: (Calendar, String) -> Unit,
    onRemoveTrip: (Calendar, String) -> Unit,
    onEditFood: (Calendar, String, SampleFood, Int) -> Unit,
    onEditTrip: (Calendar, String, TransportMode, BigDecimal) -> Unit,
    weeklyGoalTenthsKg: Int?,
    onWeeklyGoalChange: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var page by rememberSaveable { mutableStateOf(ReportPage.Summary) }
    val today = remember { Calendar.getInstance() }
    var todayLogged by remember { mutableStateOf(loggedFoodOn(today)) }
    var todayTrips by remember { mutableStateOf(tripsOn(today)) }
    var source by rememberSaveable {
        mutableStateOf(todayTrips.lastOrNull()?.mode?.reportSource ?: ReportSource.Food)
    }
    var editingFoodId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingTripId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingFood = todayLogged.firstNotNullOfOrNull { it.entry?.takeIf { entry -> entry.id == editingFoodId && entry.scanEstimate == null } }
    val editingTrip = todayTrips.find { it.id == editingTripId }

    if (editingFood != null) {
        BackHandler { editingFoodId = null }
        ManualFoodEntryScreen(
            initialEntry = editingFood,
            onReview = { food, servings ->
                onEditFood(today, editingFood.id, food, servings)
                todayLogged = loggedFoodOn(today)
                editingFoodId = null
            },
            onCancel = { editingFoodId = null },
            modifier = modifier
        )
        return
    }
    if (editingTrip != null) {
        BackHandler { editingTripId = null }
        TripReviewScreen(
            initialMode = editingTrip.mode,
            initialDistance = editingTrip.miles,
            onSave = { mode, miles ->
                onEditTrip(today, editingTrip.id, mode, miles)
                todayTrips = tripsOn(today)
                source = mode.reportSource
                editingTripId = null
            },
            onCancel = { editingTripId = null },
            modifier = modifier
        )
        return
    }

    val usage = dailyUsage(todayLogged, todayTrips)
    val weekly = weeklyWithLoggedFood(loggedFoodOn, today, tripsOn)
    val timeOfDay = timeOfDayWithLoggedFood(todayLogged, todayTrips)
    BackHandler(enabled = page != ReportPage.Summary) { page = ReportPage.Summary }
    when (page) {
        ReportPage.Summary -> DailySummaryPage(
            source = source,
            onSourceChange = { source = it },
            usage = usage,
            todayLogged = todayLogged,
            todayTrips = todayTrips,
            onRemoveFood = { id ->
                onRemoveFood(today, id)
                todayLogged = loggedFoodOn(today)
            },
            onRemoveTrip = { id ->
                onRemoveTrip(today, id)
                todayTrips = tripsOn(today)
            },
            onEditFood = { editingFoodId = it },
            onEditTrip = { editingTripId = it },
            onWeeklyTrend = { page = ReportPage.Weekly },
            onDetailedReport = { page = ReportPage.Detail },
            onFoodLog = onFoodLog,
            modifier = modifier
        )
        ReportPage.Weekly -> {
            val start = dayInWeek(today, 0)
            val end = dayInWeek(today, 6)
            val format = SimpleDateFormat("MMM d", Locale.US)
            WeeklyTrendPage(
                days = weekly,
                rangeTitle = stringResource(
                    R.string.report_weekly_range,
                    format.format(start.time),
                    format.format(end.time),
                    kgLabel(weekly.sumOf { it.kg.total })
                ),
                weekTenthsKg = reportFootprintTenthsKg(weekly.sumOf { it.kg.total }),
                goalTenthsKg = weeklyGoalTenthsKg,
                onGoalChange = onWeeklyGoalChange,
                onBack = { page = ReportPage.Summary },
                onDetailedReport = { page = ReportPage.Detail },
                modifier = modifier
            )
        }
        ReportPage.Detail -> DetailedReportPage(
            usage = usage,
            timeOfDay = timeOfDay,
            suggestions = footprintSuggestions(todayLogged, todayTrips),
            onBack = { page = ReportPage.Summary },
            modifier = modifier
        )
    }
}

@Composable
private fun DailySummaryPage(
    source: ReportSource,
    onSourceChange: (ReportSource) -> Unit,
    usage: SourceKg,
    todayLogged: List<LoggedFood>,
    todayTrips: List<LoggedTrip>,
    onRemoveFood: (String) -> Unit,
    onRemoveTrip: (String) -> Unit,
    onEditFood: (String) -> Unit,
    onEditTrip: (String) -> Unit,
    onWeeklyTrend: () -> Unit,
    onDetailedReport: () -> Unit,
    onFoodLog: () -> Unit,
    modifier: Modifier
) {
    ReportPageColumn(modifier) {
        ScreenHeader(
            title = stringResource(R.string.report_summary_title),
            description = stringResource(R.string.report_summary_description)
        )
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = ReportDark)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.report_daily_usage),
                        color = Color(0xFFCEE57D),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        stringResource(R.string.food_report_footprint, kgLabel(usage.total)),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp
                    )
                }
            }
            SourceBreakdownCard(
                title = stringResource(R.string.report_by_source),
                sources = usage
            )
            SourceDetailCard(
                source = source,
                onSourceChange = onSourceChange,
                todayLogged = todayLogged,
                todayTrips = todayTrips,
                onRemoveFood = onRemoveFood,
                onRemoveTrip = onRemoveTrip,
                onEditFood = onEditFood,
                onEditTrip = onEditTrip
            )
            PrimaryReportButton(stringResource(R.string.report_view_weekly), onWeeklyTrend)
            SecondaryReportButton(stringResource(R.string.report_explore_detailed), onDetailedReport)
            SecondaryReportButton(stringResource(R.string.report_view_food_log), onFoodLog)
            Text(
                stringResource(R.string.report_sample_notice),
                color = ReportMuted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun WeeklyTrendPage(
    days: List<ChartBar>,
    rangeTitle: String,
    weekTenthsKg: Int,
    goalTenthsKg: Int?,
    onGoalChange: (Int?) -> Unit,
    onBack: () -> Unit,
    onDetailedReport: () -> Unit,
    modifier: Modifier
) {
    ReportPageColumn(modifier) {
        ScreenHeader(
            title = stringResource(R.string.report_weekly_title),
            description = stringResource(R.string.report_weekly_description),
            onBack = onBack
        )
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WeeklyGoalCard(weekTenthsKg, goalTenthsKg, onGoalChange)
            ChartCard(title = rangeTitle) {
                StackedBarChart(bars = days, axisMax = chartAxisMax(days, 24.0))
                ItemLegend(bars = days)
            }
            SecondaryReportButton(stringResource(R.string.report_explore_detailed), onDetailedReport)
        }
    }
}

@Composable
private fun DetailedReportPage(
    usage: SourceKg,
    timeOfDay: List<ChartBar>,
    suggestions: List<Suggestion>,
    onBack: () -> Unit,
    modifier: Modifier
) {
    ReportPageColumn(modifier) {
        ScreenHeader(
            title = stringResource(R.string.report_detail_title),
            description = stringResource(R.string.report_detail_description),
            onBack = onBack
        )
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ChartCard(title = stringResource(R.string.report_detail_chart_title)) {
                StackedBarChart(bars = timeOfDay, axisMax = chartAxisMax(timeOfDay, 8.0))
                ItemLegend(bars = timeOfDay)
            }
            SourceBreakdownCard(
                title = stringResource(R.string.report_emissions_by_source),
                sources = usage,
                trailing = stringResource(R.string.report_total, kgLabel(usage.total)),
                showValues = true
            )
            SuggestionsCard(suggestions, usage.total)
        }
    }
}

/** This week's total against the weekly goal, with a dialog to set, change or remove the goal. */
@Composable
private fun WeeklyGoalCard(weekTenthsKg: Int, goalTenthsKg: Int?, onGoalChange: (Int?) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.weekly_goal_title),
                    color = ReportInk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { editing = true }) {
                    Text(
                        stringResource(if (goalTenthsKg == null) R.string.weekly_goal_set else R.string.weekly_goal_edit),
                        color = ReportGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (goalTenthsKg == null) {
                Text(stringResource(R.string.weekly_goal_none), color = ReportMuted, fontSize = 13.sp)
            } else {
                val progress = WeeklyGoalProgress(weekTenthsKg, goalTenthsKg)
                val barColor = if (progress.isOver) OverGoalColor else ReportGreen
                Text(
                    stringResource(
                        R.string.weekly_goal_used,
                        footprintLabel(progress.usedTenthsKg),
                        footprintLabel(progress.goalTenthsKg)
                    ),
                    color = ReportInk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(13.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(ReportSoft)
                ) {
                    Box(Modifier.fillMaxWidth(progress.fraction).fillMaxHeight().background(barColor))
                }
                Text(
                    stringResource(
                        if (progress.isOver) R.string.weekly_goal_over else R.string.weekly_goal_left,
                        footprintLabel(progress.differenceTenthsKg)
                    ),
                    color = barColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
    if (editing) {
        WeeklyGoalDialog(
            goalTenthsKg = goalTenthsKg,
            onSave = {
                onGoalChange(it)
                editing = false
            },
            onDismiss = { editing = false }
        )
    }
}

@Composable
private fun WeeklyGoalDialog(goalTenthsKg: Int?, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var input by rememberSaveable {
        mutableStateOf(footprintLabel(goalTenthsKg ?: SUGGESTED_WEEKLY_GOAL_TENTHS_KG))
    }
    val parsed = parseWeeklyGoal(input)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.weekly_goal_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.weekly_goal_dialog_description), fontSize = 13.sp)
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(stringResource(R.string.weekly_goal_dialog_label)) },
                    isError = parsed == null,
                    supportingText = if (parsed == null) {
                        { Text(stringResource(R.string.weekly_goal_dialog_error, MAX_WEEKLY_GOAL_KG)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(parsed) }, enabled = parsed != null) {
                Text(stringResource(R.string.weekly_goal_save))
            }
        },
        dismissButton = {
            Row {
                if (goalTenthsKg != null) {
                    TextButton(onClick = { onSave(null) }) {
                        Text(stringResource(R.string.weekly_goal_remove), color = OverGoalColor)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.food_edit_cancel))
                }
            }
        }
    )
}

/** Ways to lower today's footprint, each with its saving, and the total they could bring today to. */
@Composable
private fun SuggestionsCard(suggestions: List<Suggestion>, totalKg: Double) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.report_suggestions_title),
                color = ReportInk,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
            suggestions.forEach { suggestion ->
                HorizontalDivider(color = ReportSoft)
                SuggestionRow(suggestion)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(ReportSoft, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    stringResource(
                        R.string.report_suggestions_projection,
                        kgLabel(maxOf(0.0, totalKg - suggestions.sumOf { it.savingsKg }))
                    ),
                    color = ReportGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun SuggestionRow(suggestion: Suggestion) {
    val (title, detail) = when (suggestion) {
        is Suggestion.WalkShortDrives -> stringResource(R.string.suggestion_walk_title) to
            stringResource(R.string.suggestion_walk_detail, suggestion.miles.stripTrailingZeros().toPlainString())
        is Suggestion.BusForDrives -> stringResource(R.string.suggestion_bus_title) to
            stringResource(R.string.suggestion_bus_detail, suggestion.miles.stripTrailingZeros().toPlainString())
        is Suggestion.BusForSampleDrive -> stringResource(R.string.suggestion_bus_title) to
            stringResource(R.string.suggestion_bus_sample_detail, SAMPLE_DRIVE_MILES.toPlainString())
        is Suggestion.SwapFood -> stringResource(R.string.suggestion_swap_food_title) to
            stringResource(R.string.suggestion_swap_food_detail, stringResource(suggestion.food.labelRes))
        is Suggestion.PlantBasedMeal -> stringResource(R.string.suggestion_swap_food_title) to
            stringResource(R.string.suggestion_plant_meal_detail)
    }
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = ReportInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(detail, color = ReportMuted, fontSize = 12.sp)
        }
        Text(
            stringResource(R.string.suggestion_savings, kgLabel(suggestion.savingsKg)),
            color = ReportGreen,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            textAlign = TextAlign.End
        )
    }
}

private fun chartAxisMax(bars: List<ChartBar>, minimum: Double): Double =
    maxOf(minimum, bars.maxOf { it.kg.total })

@Composable
private fun ReportPageColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        content()
    }
}

@Composable
private fun ChartCard(title: String, chart: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = ReportInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(stringResource(R.string.report_chart_unit), color = ReportMuted, fontSize = 10.sp)
            chart()
            ChartLegend()
        }
    }
}

/**
 * Shows the sources as a share bar and rows. Rows show percentages by default;
 * [showValues] switches them to kg values with an optional [trailing] label.
 */
@Composable
private fun SourceBreakdownCard(
    title: String,
    sources: SourceKg,
    trailing: String? = null,
    showValues: Boolean = false
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, color = ReportInk, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                if (trailing != null) {
                    Text(trailing, color = ReportGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            if (!showValues) ShareBar(sources)
            HorizontalDivider(color = ReportSoft)
            SourceValueRow(CarColor, stringResource(R.string.report_source_car), sources.car, sources.total, showValues)
            SourceValueRow(TransitColor, stringResource(R.string.report_source_transit), sources.transit, sources.total, showValues)
            SourceValueRow(FoodColor, stringResource(R.string.report_source_food), sources.food, sources.total, showValues)
        }
    }
}

@Composable
private fun SourceValueRow(
    color: Color,
    name: String,
    kg: Double,
    total: Double,
    showValues: Boolean
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(8.dp))
        Text(name, color = ReportInk, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            if (showValues) {
                stringResource(R.string.food_report_footprint, kgLabel(kg))
            } else {
                stringResource(R.string.report_percent, sharePercent(kg, total))
            },
            color = if (showValues) ReportInk else ReportMuted,
            fontWeight = if (showValues) FontWeight.Normal else FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun ShareBar(sources: SourceKg) {
    Row(Modifier.fillMaxWidth().height(13.dp).clip(RoundedCornerShape(3.dp))) {
        Box(Modifier.weight(sources.car.toFloat()).fillMaxHeight().background(CarColor))
        Box(Modifier.weight(sources.transit.toFloat()).fillMaxHeight().background(TransitColor))
        Box(Modifier.weight(sources.food.toFloat()).fillMaxHeight().background(FoodColor))
    }
}

/** Colors for each bar's items, handed out in order across all bars so each item has its own color. */
private fun itemColors(bars: List<ChartBar>): List<List<Color>> {
    var next = 0
    return bars.map { bar -> bar.items.map { ItemPalette[next++ % ItemPalette.size] } }
}

@Composable
private fun StackedBarChart(bars: List<ChartBar>, axisMax: Double) {
    val chartHeight = 160.dp
    val colors = itemColors(bars)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        bars.forEachIndexed { barIndex, bar ->
            // The Food slice includes logged items, so the baseline is what remains.
            val itemsKg = loggedKg(bar.items)
            val baseFoodKg = (bar.kg.food - itemsKg).coerceAtLeast(0.0)
            Column(
                modifier = Modifier.width(40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(
                    modifier = Modifier.height(chartHeight),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top to bottom: logged items, Food baseline, Public transit, Car.
                    bar.items.forEachIndexed { itemIndex, item ->
                        BarSegment(item.tenthsKg / 10.0, axisMax, chartHeight, colors[barIndex][itemIndex])
                    }
                    BarSegment(baseFoodKg, axisMax, chartHeight, FoodColor)
                    BarSegment(bar.kg.transit, axisMax, chartHeight, TransitColor)
                    BarSegment(bar.kg.car, axisMax, chartHeight, CarColor)
                }
                Text(bar.label, color = ReportMuted, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BarSegment(kg: Double, axisMax: Double, chartHeight: Dp, color: Color) {
    Box(
        Modifier
            .width(22.dp)
            .height((kg / axisMax * chartHeight.value).toFloat().dp)
            .background(color)
    )
}

/** Lists each logged item in the chart with its color, grouped by column. Empty when nothing is logged. */
@Composable
private fun ItemLegend(bars: List<ChartBar>) {
    val colors = itemColors(bars)
    val rows = bars.flatMapIndexed { barIndex, bar ->
        bar.items.mapIndexed { itemIndex, item -> Triple(colors[barIndex][itemIndex], bar.label, item) }
    }
    if (rows.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.report_logged_items), color = ReportInk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        rows.forEach { (color, day, item) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(color, RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(6.dp))
                Text(
                    "$day · ${(item.entry?.scanEstimate?.foodName ?: stringResource(item.labelRes))} · ${stringResource(R.string.food_report_footprint, footprintLabel(item.tenthsKg))}",
                    color = ReportMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun ChartLegend() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LegendItem(CarColor, stringResource(R.string.report_source_car))
        LegendItem(TransitColor, stringResource(R.string.report_source_transit))
        LegendItem(FoodColor, stringResource(R.string.report_source_food))
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(6.dp))
        Text(label, color = ReportMuted, fontSize = 12.sp)
    }
}

@Composable
private fun PrimaryReportButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ReportGreen, contentColor = Color.White)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SecondaryReportButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ReportSoft, contentColor = ReportGreen)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

/** Shows the selected source and its logged entries. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceDetailCard(
    source: ReportSource,
    onSourceChange: (ReportSource) -> Unit,
    todayLogged: List<LoggedFood>,
    todayTrips: List<LoggedTrip>,
    onRemoveFood: (String) -> Unit,
    onRemoveTrip: (String) -> Unit,
    onEditFood: (String) -> Unit,
    onEditTrip: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.report_details_title),
                    modifier = Modifier.weight(1f),
                    color = ReportInk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(
                            stringResource(R.string.report_view_source, stringResource(source.labelRes)),
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(4.dp))
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        ReportSource.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(stringResource(option.labelRes)) },
                                onClick = {
                                    onSourceChange(option)
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
            when (source) {
                ReportSource.Food -> FoodDetails(todayLogged, onRemoveFood, onEditFood)
                ReportSource.Car, ReportSource.Transit, ReportSource.Active -> {
                    val baselineKg = when (source) {
                        ReportSource.Car -> dailySample.car
                        ReportSource.Transit -> dailySample.transit
                        else -> null
                    }
                    TripDetails(
                        name = stringResource(source.labelRes),
                        baselineKg = baselineKg,
                        trips = todayTrips.filter { it.mode.reportSource == source },
                        onRemove = onRemoveTrip,
                        onEdit = onEditTrip
                    )
                }
            }
        }
    }
}

/** Each item logged today, with its time and footprint, then the sample food baseline. */
@Composable
private fun FoodDetails(
    todayLogged: List<LoggedFood>,
    onRemove: (String) -> Unit,
    onEdit: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (todayLogged.isEmpty()) {
            Text(stringResource(R.string.report_food_none), color = ReportMuted, fontSize = 13.sp)
        }
        todayLogged.forEach { item ->
            DetailRow(
                name = (item.entry?.scanEstimate?.foodName ?: stringResource(item.labelRes)),
                detail = stringResource(R.string.report_logged_at, "%02d:00".format(item.hourOfDay)),
                value = stringResource(R.string.food_report_footprint, footprintLabel(item.tenthsKg)),
                onRemove = item.entry?.let { entry -> { onRemove(entry.id) } },
                onEdit = item.entry?.takeIf { it.scanEstimate == null }?.let { entry -> { onEdit(entry.id) } }
            )
        }
        HorizontalDivider(color = ReportSoft)
        DetailRow(
            name = stringResource(R.string.report_food_baseline),
            detail = null,
            value = stringResource(R.string.food_report_footprint, kgLabel(dailySample.food))
        )
    }
}

@Composable
private fun TripDetails(
    name: String,
    baselineKg: Double?,
    trips: List<LoggedTrip>,
    onRemove: (String) -> Unit,
    onEdit: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (trips.isEmpty()) {
            Text(
                stringResource(if (baselineKg == null) R.string.report_active_trips_none else R.string.report_trips_none),
                color = ReportMuted,
                fontSize = 13.sp
            )
        }
        trips.forEach { trip ->
            DetailRow(
                name = trip.mode.label,
                detail = stringResource(R.string.report_trip_distance, trip.miles.stripTrailingZeros().toPlainString()),
                value = stringResource(R.string.food_report_footprint, trip.footprintKg.stripTrailingZeros().toPlainString()),
                onRemove = { onRemove(trip.id) },
                onEdit = { onEdit(trip.id) }
            )
        }
        if (baselineKg != null) {
            DetailRow(
                name = if (trips.isEmpty()) name else stringResource(R.string.report_trip_baseline, name),
                detail = null,
                value = stringResource(R.string.food_report_footprint, kgLabel(baselineKg))
            )
        }
    }
}

@Composable
private fun DetailRow(
    name: String,
    detail: String?,
    value: String,
    onRemove: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null
) {
    var confirmRemoval by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, color = ReportInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (detail != null) Text(detail, color = ReportMuted, fontSize = 12.sp)
        }
        Text(value, color = ReportInk, fontSize = 14.sp)
        if (onEdit != null) {
            val editDescription = stringResource(R.string.food_edit_description_accessibility, name)
            TextButton(onClick = onEdit) {
                Text(
                    stringResource(R.string.food_edit_action),
                    modifier = Modifier.clearAndSetSemantics { contentDescription = editDescription }
                )
            }
        }
        if (onRemove != null) {
            val removeDescription = stringResource(R.string.food_report_remove_description, name)
            IconButton(onClick = { confirmRemoval = true }) {
                Text(
                    text = "×",
                    modifier = Modifier.clearAndSetSemantics { contentDescription = removeDescription },
                    color = Color(0xFFB3261E),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
    if (confirmRemoval && onRemove != null) {
        AlertDialog(
            onDismissRequest = { confirmRemoval = false },
            title = { Text(stringResource(R.string.report_remove_entry, name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemoval = false
                    onRemove()
                }) {
                    Text(stringResource(R.string.food_report_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoval = false }) {
                    Text(stringResource(R.string.food_edit_cancel))
                }
            }
        )
    }
}

private fun sharePercent(part: Double, total: Double): Int = Math.round(part / total * 100).toInt()

private fun kgLabel(kg: Double): String = footprintLabel(reportFootprintTenthsKg(kg))
