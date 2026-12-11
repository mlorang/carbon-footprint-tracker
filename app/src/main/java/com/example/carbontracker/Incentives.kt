package com.example.carbontracker

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import java.util.Calendar

/** How many days back streaks and badges look at logged entries. */
internal const val INCENTIVE_LOOKBACK_DAYS = 60

/**
 * Badges the user can earn. Constant names are persisted by [IncentiveStore], so renaming one
 * makes that badge look unearned again.
 */
internal enum class Badge(val emoji: String, @param:StringRes val titleRes: Int, @param:StringRes val descriptionRes: Int) {
    FirstLog("🌱", R.string.badge_first_log, R.string.badge_first_log_description),
    Streak3("🔥", R.string.badge_streak_3, R.string.badge_streak_3_description),
    Streak7("⭐", R.string.badge_streak_7, R.string.badge_streak_7_description),
    GreenTrip("🚲", R.string.badge_green_trip, R.string.badge_green_trip_description),
    PlantMeal("🥗", R.string.badge_plant_meal, R.string.badge_plant_meal_description),
    GoalMet("🎯", R.string.badge_goal_met, R.string.badge_goal_met_description)
}

/** [current] counts back from today, or from yesterday if nothing is logged yet today, so a streak survives until the day ends. */
internal data class StreakStats(val current: Int, val longest: Int, val loggedToday: Boolean)

/** Streaks from whether each day has entries, today first, then yesterday, and so on. */
internal fun streakStats(loggedByDaysAgo: List<Boolean>): StreakStats {
    val loggedToday = loggedByDaysAgo.firstOrNull() == true
    val current = loggedByDaysAgo.drop(if (loggedToday) 0 else 1).takeWhile { it }.size
    var longest = 0
    var run = 0
    loggedByDaysAgo.forEach { logged ->
        run = if (logged) run + 1 else 0
        longest = maxOf(longest, run)
    }
    return StreakStats(current, longest, loggedToday)
}

/** What the badges are earned from. */
internal data class IncentiveFacts(
    val streak: StreakStats,
    val greenTrip: Boolean,
    val plantMeal: Boolean,
    val underWeeklyGoal: Boolean
)

internal fun earnedBadges(facts: IncentiveFacts): Set<Badge> = buildSet {
    if (facts.streak.longest >= 1) add(Badge.FirstLog)
    if (facts.streak.longest >= 3) add(Badge.Streak3)
    if (facts.streak.longest >= 7) add(Badge.Streak7)
    if (facts.greenTrip) add(Badge.GreenTrip)
    if (facts.plantMeal) add(Badge.PlantMeal)
    if (facts.underWeeklyGoal) add(Badge.GoalMet)
}

private val greenModes = setOf(TransportMode.Walk, TransportMode.Bike, TransportMode.Bus, TransportMode.Train)

internal fun FoodEntry.isPlantMeal(): Boolean =
    demoScanFood == DemoScanFood.LentilBowl || demoScanFood == DemoScanFood.Apple || manualFood == SampleFood.Apple

/** Reads the last [INCENTIVE_LOOKBACK_DAYS] days of both logs. */
internal fun incentiveFacts(
    foodLog: FoodLogStore,
    tripLog: TripLogStore,
    underWeeklyGoal: Boolean,
    today: Calendar = Calendar.getInstance()
): IncentiveFacts {
    var greenTrip = false
    var plantMeal = false
    val logged = List(INCENTIVE_LOOKBACK_DAYS) { daysAgo ->
        val day = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -daysAgo) }
        val food = foodLog.entriesOn(FoodLogStore.dayKey(day))
        val trips = tripLog.tripsOn(day)
        if (food.any { it.isPlantMeal() }) plantMeal = true
        if (trips.any { it.mode in greenModes }) greenTrip = true
        food.isNotEmpty() || trips.isNotEmpty()
    }
    return IncentiveFacts(streakStats(logged), greenTrip, plantMeal, underWeeklyGoal)
}

/** Badges already earned. Once earned, a badge is kept even if what earned it is later removed or ages out. */
internal class IncentiveStore(context: Context) {
    private val preferences = context.getSharedPreferences("incentives", Context.MODE_PRIVATE)

    /** Adds [badges] to the saved ones and returns all earned badges. */
    fun record(badges: Set<Badge>): Set<Badge> {
        val saved = preferences.getStringSet(KEY, emptySet()).orEmpty()
        val earned = Badge.entries.filter { it.name in saved || it in badges }.toSet()
        if (earned.any { it.name !in saved }) {
            preferences.edit { putStringSet(KEY, earned.map { it.name }.toSet()) }
        }
        return earned
    }

    private companion object {
        const val KEY = "earned-badges"
    }
}

private val IncentiveGreen = Color(0xFF17654F)
private val IncentiveInk = Color(0xFF142822)
private val IncentiveMuted = Color(0xFF435E53)
private val IncentiveSoft = Color(0xFFDBECE2)

@Composable
private fun streakTitle(streak: StreakStats): String =
    if (streak.current == 0) stringResource(R.string.streak_none)
    else pluralStringResource(R.plurals.streak_days, streak.current, streak.current)

@Composable
private fun streakNudge(streak: StreakStats): String = when {
    streak.loggedToday -> stringResource(R.string.streak_nudge_done)
    streak.current > 0 -> stringResource(R.string.streak_nudge_keep)
    else -> stringResource(R.string.streak_nudge_start)
}

/** Home card: the current streak, a nudge to log today, and badge progress. Opens the achievements page. */
@Composable
internal fun StreakCard(
    streak: StreakStats,
    earnedCount: Int,
    extraHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(Color.White)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp + extraHeight)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (streak.current > 0) "🔥" else "🌱", fontSize = 26.sp)
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(
                streakTitle(streak),
                color = IncentiveInk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(streakNudge(streak), color = IncentiveMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Text(
            stringResource(R.string.badges_progress, earnedCount, Badge.entries.size),
            color = IncentiveGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Text("  ›", color = IncentiveGreen, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun AchievementsScreen(
    streak: StreakStats,
    earned: Set<Badge>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader(
            title = stringResource(R.string.achievements_title),
            description = stringResource(R.string.achievements_description),
            onBack = onBack
        )
        Column(
            modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF132B26))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.achievements_streak_label),
                        color = Color(0xFFCEE57D),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        streakTitle(streak),
                        color = Color.White,
                        fontSize = 32.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        pluralStringResource(R.plurals.streak_best, streak.longest, streak.longest),
                        color = Color.White,
                        fontSize = 13.sp
                    )
                    Text(streakNudge(streak), color = Color.White, fontSize = 13.sp)
                }
            }
            Text(
                stringResource(R.string.badges_progress_long, earned.size, Badge.entries.size),
                color = IncentiveInk,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
            Badge.entries.chunked(2).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { badge ->
                        BadgeTile(badge, badge in earned, Modifier.weight(1f).fillMaxHeight())
                    }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BadgeTile(badge: Badge, earned: Boolean, modifier: Modifier) {
    val status = stringResource(if (earned) R.string.badge_earned else R.string.badge_locked)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(if (earned) Color.White else Color(0xFFE8EFEA))
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 150.dp)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (earned) IncentiveSoft else Color(0xFFD5DDD8)),
            contentAlignment = Alignment.Center
        ) {
            Text(badge.emoji, fontSize = 26.sp, modifier = Modifier.alpha(if (earned) 1f else 0.35f))
        }
        Text(
            stringResource(badge.titleRes),
            color = if (earned) IncentiveInk else IncentiveMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            stringResource(badge.descriptionRes),
            color = IncentiveMuted,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Text(
            status,
            color = if (earned) IncentiveGreen else IncentiveMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
