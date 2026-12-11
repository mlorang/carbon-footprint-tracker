package com.example.carbontracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.carbontracker.ui.theme.CarbonTrackerTheme
import java.math.BigDecimal
import java.util.Calendar
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0, 0),
            navigationBarStyle = SystemBarStyle.light(0, 0)
        )
        setContent {
            CarbonTrackerTheme {
                HomeScreen()
            }
        }
    }
}

private enum class HomeTab(val label: String, val icon: Int) {
    Home("Home", R.drawable.ic_tab_home),
    Scan("Scan", R.drawable.ic_tab_scan),
    Report("Report", R.drawable.ic_tab_report),
    Ranks("Ranks", R.drawable.ic_tab_ranks)
}

private enum class Screen { Home, FoodScan, Report, FoodReport, LogTrip, TripReview, Leaderboard, JeffFootprint, Achievements }

/** Food confirmed on [date], with the hour each item was logged. Items without a saved hour count as midday (or now, for today). */
private fun foodLoggedOn(foodLog: FoodLogStore, date: Calendar): List<LoggedFood> {
    val key = FoodLogStore.dayKey(date)
    val isToday = key == FoodLogStore.dayKey(Calendar.getInstance())
    val hours = foodLog.loggedHoursOn(key)
    val fallbackHour = if (isToday) Calendar.getInstance().get(Calendar.HOUR_OF_DAY) else 12
    return foodLog.entriesOn(key).map { entry ->
        LoggedFood(entry.footprintTenthsKg, hours[entry.id] ?: fallbackHour, entry.labelRes(), entry)
    }
}

private val distancePattern = Regex("[0-9]*[.,]?[0-9]*")

@Composable
private fun HomeScreen() {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    var jeffProfileBackScreen by rememberSaveable { mutableStateOf(Screen.Home) }
    var nextDemoScan by rememberSaveable { mutableStateOf(DemoScanFood.ProteinBar) }
    var tabDemoScan by rememberSaveable { mutableStateOf<DemoScanFood?>(null) }
    var transportMode by rememberSaveable { mutableStateOf(TransportMode.Car) }
    val context = LocalContext.current
    val tripLog = remember(context) { TripLogStore(context) }
    val foodLog = remember(context) { FoodLogStore(context) }
    val goalStore = remember(context) { WeeklyGoalStore(context) }
    var weeklyGoal by remember(goalStore) { mutableStateOf(goalStore.load()) }
    val incentiveStore = remember(context) { IncentiveStore(context) }
    var todayTrips by remember(tripLog) { mutableStateOf(tripLog.tripsOn(Calendar.getInstance())) }
    var foodEntries by remember { mutableStateOf(foodLog.loadToday()) }
    var removedFoodEntry by remember { mutableStateOf(foodLog.removedToday()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        todayTrips = tripLog.tripsOn(Calendar.getInstance())
        foodEntries = foodLog.loadToday()
        removedFoodEntry = foodLog.removedToday()
    }
    val footprintTenthsKg = reportFootprintTenthsKg(dailyUsage(foodEntries.sumOf { it.footprintTenthsKg }, todayTrips).total)
    val homeScrollState = rememberScrollState()
    val incentives = remember(foodEntries, todayTrips, weeklyGoal) {
        val today = Calendar.getInstance()
        val underWeeklyGoal = weeklyGoal?.let { goal ->
            val week = weeklyWithLoggedFood({ foodLoggedOn(foodLog, it) }, today, tripLog::tripsOn)
            !WeeklyGoalProgress(reportFootprintTenthsKg(week.sumOf { it.kg.total }), goal).isOver
        } ?: false
        incentiveFacts(foodLog, tripLog, underWeeklyGoal, today)
    }
    val earnedBadges = remember(incentives) { incentiveStore.record(earnedBadges(incentives)) }

    BackHandler(enabled = screen != Screen.Home) {
        screen = when (screen) {
            Screen.TripReview -> Screen.LogTrip
            Screen.FoodReport -> Screen.Report
            Screen.JeffFootprint -> jeffProfileBackScreen
            else -> Screen.Home
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFFF2F7F3),
        bottomBar = {
            HomeBottomBar(
                selectedTab = when (screen) {
                    Screen.Home -> HomeTab.Home
                    Screen.FoodScan -> HomeTab.Scan
                    Screen.Report, Screen.FoodReport -> HomeTab.Report
                    Screen.Leaderboard, Screen.JeffFootprint -> HomeTab.Ranks
                    Screen.LogTrip, Screen.TripReview, Screen.Achievements -> HomeTab.Home
                },
                onTabSelected = {
                    todayTrips = tripLog.tripsOn(Calendar.getInstance())
                    foodEntries = foodLog.loadToday()
                    removedFoodEntry = foodLog.removedToday()
                    screen = when (it) {
                        HomeTab.Scan -> {
                            tabDemoScan = tabDemoScan?.next() ?: DemoScanFood.ProteinBar
                            Screen.FoodScan
                        }
                        HomeTab.Report -> Screen.Report
                        HomeTab.Ranks -> Screen.Leaderboard
                        else -> Screen.Home
                    }
                }
            )
        }
    ) { innerPadding ->
        when (screen) {
            Screen.FoodScan -> {
                key(tabDemoScan) {
                    FoodScanScreen(
                        previewFood = tabDemoScan ?: nextDemoScan,
                        nextDemoScan = nextDemoScan,
                        onDemoScan = { nextDemoScan = it.next() },
                        onAddToReport = { entry, hour ->
                            val day = FoodLogStore.dayKey(Calendar.getInstance())
                            foodLog.add(entry, hour, day)
                            foodEntries = foodLog.loadToday()
                            day
                        },
                        onUndoAdd = { id, day ->
                            foodLog.undoAdd(id, day)
                            foodEntries = foodLog.loadToday()
                        },
                        onViewReport = { screen = Screen.FoodReport },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
                return@Scaffold
            }
            Screen.Report -> {
                ReportScreen(
                    onFoodLog = { screen = Screen.FoodReport },
                    loggedFoodOn = { date -> foodLoggedOn(foodLog, date) },
                    tripsOn = tripLog::tripsOn,
                    onRemoveFood = { date, id ->
                        foodLog.remove(id, FoodLogStore.dayKey(date))
                        foodEntries = foodLog.loadToday()
                        removedFoodEntry = foodLog.removedToday()
                    },
                    onRemoveTrip = { date, id ->
                        tripLog.remove(date, id)
                        todayTrips = tripLog.tripsOn(Calendar.getInstance())
                    },
                    onEditFood = { date, id, food, servings ->
                        foodLog.updateManual(id, food, servings, FoodLogStore.dayKey(date), allowScanned = true)
                        foodEntries = foodLog.loadToday()
                    },
                    onEditTrip = { date, id, mode, miles ->
                        tripLog.update(date, id, mode, miles)
                        todayTrips = tripLog.tripsOn(Calendar.getInstance())
                    },
                    weeklyGoalTenthsKg = weeklyGoal,
                    onWeeklyGoalChange = {
                        goalStore.save(it)
                        weeklyGoal = goalStore.load()
                    },
                    modifier = Modifier.padding(innerPadding)
                )
                return@Scaffold
            }
            Screen.FoodReport -> {
                FoodReportScreen(
                    entries = foodEntries,
                    removedEntry = removedFoodEntry,
                    onRemove = { entry ->
                        foodEntries = foodLog.remove(entry.id)
                        removedFoodEntry = foodLog.removedToday()
                    },
                    onUndoRemove = {
                        foodEntries = foodLog.undoRemove()
                        removedFoodEntry = foodLog.removedToday()
                    },
                    onEdit = { id, food, servings ->
                        foodEntries = foodLog.updateManual(id, food, servings)
                    },
                    onScanFood = { screen = Screen.FoodScan },
                    onBack = { screen = Screen.Report },
                    modifier = Modifier.padding(innerPadding)
                )
                return@Scaffold
            }
            Screen.Leaderboard -> {
                LeaderboardScreen(
                    footprintTenthsKg = footprintTenthsKg,
                    onJeffClick = {
                        jeffProfileBackScreen = Screen.Leaderboard
                        screen = Screen.JeffFootprint
                    },
                    modifier = Modifier.padding(innerPadding)
                )
                return@Scaffold
            }
            Screen.JeffFootprint -> {
                JeffFootprintScreen(
                    onBack = { screen = jeffProfileBackScreen },
                    onBackToRankings = { screen = Screen.Leaderboard },
                    modifier = Modifier.padding(innerPadding)
                )
                return@Scaffold
            }
            Screen.Achievements -> {
                AchievementsScreen(
                    streak = incentives.streak,
                    earned = earnedBadges,
                    onBack = { screen = Screen.Home },
                    modifier = Modifier.padding(innerPadding)
                )
                return@Scaffold
            }
            Screen.LogTrip -> {
                LogTripScreen(
                    onModeSelected = { mode ->
                        transportMode = mode
                        screen = Screen.TripReview
                    },
                    onBack = { screen = Screen.Home },
                    modifier = Modifier.padding(innerPadding)
                )
                return@Scaffold
            }
            Screen.TripReview -> {
                TripReviewScreen(
                    initialMode = transportMode,
                    onSave = { mode, miles ->
                        if (screen == Screen.TripReview) {
                            tripLog.add(mode, miles)
                            todayTrips = tripLog.tripsOn(Calendar.getInstance())
                            screen = Screen.Report
                        }
                    },
                    onCancel = { screen = Screen.LogTrip },
                    modifier = Modifier.padding(innerPadding)
                )
                return@Scaffold
            }
            Screen.Home -> Unit
        }

        BoxWithConstraints(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            // Distribute surplus height across the card, buttons, and rows.
            val extraHeight = (maxHeight - 706.dp).coerceAtLeast(0.dp) /
                (HOME_LEADERBOARD_SIZE + 6)

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(homeScrollState)
            ) {
                HomeHeader()
                FootprintSection(
                    footprintKg = footprintLabel(footprintTenthsKg),
                    extraHeight = extraHeight,
                    onScanFood = { screen = Screen.FoodScan },
                    onLogTrip = { screen = Screen.LogTrip },
                    modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp)
                )
                StreakCard(
                    streak = incentives.streak,
                    earnedCount = earnedBadges.size,
                    extraHeight = extraHeight,
                    onClick = { screen = Screen.Achievements },
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)
                )
                FriendsLeaderboard(
                    footprintTenthsKg = footprintTenthsKg,
                    extraHeight = extraHeight,
                    onJeffClick = {
                        jeffProfileBackScreen = Screen.Home
                        screen = Screen.JeffFootprint
                    },
                    onViewAllClick = { screen = Screen.Leaderboard },
                    modifier = Modifier.padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun TripReviewScreen(
    initialMode: TransportMode,
    onSave: (TransportMode, BigDecimal) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    initialDistance: BigDecimal? = null
) {
    val editing = initialDistance != null
    var transportMode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var modeMenuExpanded by remember { mutableStateOf(false) }
    var distanceInput by rememberSaveable(initialMode, initialDistance) {
        mutableStateOf(initialDistance?.stripTrailingZeros()?.toPlainString().orEmpty())
    }
    val distanceMiles = distanceInput.replace(',', '.').toBigDecimalOrNull()
    val footprintKg = distanceMiles?.multiply(transportMode.kgCo2ePerMile)
    val estimatedFootprint = footprintKg?.stripTrailingZeros()?.toPlainString() ?: "—"
    val canLogTrip = distanceMiles != null && distanceMiles.signum() > 0 &&
        footprintKg != null && footprintKg.toDouble().isFinite()

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        ScreenHeader(
            title = if (editing) stringResource(R.string.report_edit_trip) else "Review trip",
            description = "Check your transport mode and distance.",
            onBack = onCancel
        )
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Transport mode", color = Color(0xFF435E53), fontSize = 14.sp)
                    if (editing) {
                        Box {
                            OutlinedButton(onClick = { modeMenuExpanded = true }) {
                                Text("${transportMode.label} ▾")
                            }
                            DropdownMenu(
                                expanded = modeMenuExpanded,
                                onDismissRequest = { modeMenuExpanded = false }
                            ) {
                                TransportMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode.label) },
                                        onClick = {
                                            transportMode = mode
                                            modeMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = transportMode.label,
                            color = Color(0xFF142822),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                OutlinedTextField(
                    value = distanceInput,
                    onValueChange = { input ->
                        if (distancePattern.matches(input)) distanceInput = input
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Distance (miles)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        }

        Card(
            modifier = Modifier.padding(top = 10.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF132B26))
        ) {
            Column(
                modifier = Modifier.heightIn(min = 130.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ESTIMATED FOOTPRINT",
                    color = Color(0xFFCEE57D),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$estimatedFootprint kg CO₂e",
                    color = Color.White,
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Button(
            onClick = {
                if (canLogTrip) {
                    onSave(transportMode, distanceMiles)
                }
            },
            enabled = canLogTrip,
            modifier = Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF17654F))
        ) {
            Text(if (editing) stringResource(R.string.food_edit_save) else "Log trip", fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFDBECE2),
                contentColor = Color(0xFF17654F)
            )
        ) {
            Text(if (editing) stringResource(R.string.food_edit_cancel) else "Change transport mode", fontWeight = FontWeight.Bold)
        }
        }
    }
}

@Composable
private fun LogTripScreen(
    onModeSelected: (TransportMode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        ScreenHeader(title = "Log a trip", description = "Choose how you travelled.", onBack = onBack)
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
        Text(
            text = "Transport mode",
            modifier = Modifier.padding(top = 4.dp),
            fontSize = 18.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.Bold
        )
        TransportMode.entries.forEach { mode ->
            TransportModeButton(label = mode.label, onClick = { onModeSelected(mode) })
        }
        }
    }
}

@Composable
private fun TransportModeButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp).padding(bottom = 10.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF142822)
        )
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "›",
            modifier = Modifier.clearAndSetSemantics {},
            color = Color(0xFF17654F),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun FriendsLeaderboard(
    footprintTenthsKg: Int,
    extraHeight: Dp,
    onJeffClick: () -> Unit,
    onViewAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val green = Color(0xFF17654F)
    val darkGreen = Color(0xFF142822)
    val paleGreen = Color(0xFFDBECE2)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Friends leaderboard",
            modifier = Modifier.padding(bottom = 12.dp),
            color = darkGreen,
            fontSize = 18.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.Bold
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            homeLeaderboard(rankedLeaderboard(footprintTenthsKg)).forEach { ranked ->
                val isJeff = ranked.entry.name == JEFF_LEADERBOARD_NAME
                LeaderboardRow(
                    ranked = ranked,
                    minHeight = 40.dp + extraHeight,
                    onClick = if (isJeff) onJeffClick else null
                ) {
                    Box(
                        modifier = Modifier.width(40.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        if (isJeff) {
                            Text("›", color = green, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Button(
            onClick = onViewAllClick,
            modifier = Modifier.padding(top = 6.dp).fillMaxWidth().heightIn(min = 48.dp + extraHeight),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = paleGreen, contentColor = green)
        ) {
            Text("View full leaderboard", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FootprintSection(
    footprintKg: String,
    extraHeight: Dp,
    onScanFood: () -> Unit,
    onLogTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val green = Color(0xFF17654F)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF132B26))
        ) {
            Column(
                modifier = Modifier
                    .heightIn(min = 116.dp + extraHeight * 2)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
            ) {
                Text(
                    text = "YOUR FOOTPRINT TODAY",
                    color = Color(0xFFCEE57D),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$footprintKg kg CO₂e",
                    color = Color.White,
                    fontSize = 36.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onScanFood,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp + extraHeight),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = green,
                    contentColor = Color.White
                )
            ) {
                Text("Scan food", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onLogTrip,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp + extraHeight),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFDBECE2),
                    contentColor = green
                )
            ) {
                Text("Log trip", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HomeBottomBar(selectedTab: HomeTab, onTabSelected: (HomeTab) -> Unit) {
    val green = Color(0xFF17654F)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            )
    ) {
        HorizontalDivider(color = Color(0xFFD8E5DC))
        Row(modifier = Modifier.fillMaxWidth().selectableGroup()) {
            HomeTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onTabSelected(tab) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(0.42f)
                                .height(3.dp)
                                .background(green, RoundedCornerShape(2.dp))
                        )
                    }
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            painter = painterResource(tab.icon),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = green
                        )
                        Text(
                            text = tab.label,
                            color = green,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeHeader(modifier: Modifier = Modifier) {
    ScreenHeader(
        title = "Home",
        description = "Scan food, log a trip, or check your footprint.",
        modifier = modifier
    )
}

@Composable
internal fun ScreenHeader(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.offset(x = (-12).dp).size(40.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = stringResource(R.string.navigate_back),
                        tint = Color(0xFF17654F)
                    )
                }
            }
            Text(
                text = "CARBON TRACKER",
                modifier = if (onBack != null) Modifier.offset(x = (-8).dp) else Modifier,
                color = Color(0xFF17654F),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = title,
            color = Color(0xFF142822),
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = description,
            color = Color(0xFF435E53),
            fontSize = 13.sp
        )
    }
}

@Preview
@Composable
fun HomeScreenPreview() {
    CarbonTrackerTheme {
        HomeScreen()
    }
}
