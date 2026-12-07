package com.example.carbontracker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class LeaderboardEntry(
    val name: String,
    val footprintTenthsKg: Int,
    val isYou: Boolean = false
)

internal data class RankedEntry(val rank: Int, val entry: LeaderboardEntry)

internal const val HOME_LEADERBOARD_SIZE = 5

private val sampleFriends = listOf(
    LeaderboardEntry("Jeff M.", 180),
    LeaderboardEntry("Maya R.", 220),
    LeaderboardEntry("Sam T.", 270),
    LeaderboardEntry("Ari L.", 300),
    LeaderboardEntry("Priya K.", 320),
    LeaderboardEntry("Leo D.", 350),
    LeaderboardEntry("Nina C.", 410)
)

/** Lowest footprint first. Equal footprints share a rank, with you listed first. */
internal fun rankedLeaderboard(yourTenthsKg: Int): List<RankedEntry> {
    val entries = (listOf(LeaderboardEntry("You", yourTenthsKg, isYou = true)) + sampleFriends)
        .sortedBy { it.footprintTenthsKg }
    return entries.map { entry ->
        RankedEntry(1 + entries.count { it.footprintTenthsKg < entry.footprintTenthsKg }, entry)
    }
}

/** The top of the leaderboard, with your row in the last place if you rank below it. */
internal fun homeLeaderboard(ranked: List<RankedEntry>): List<RankedEntry> {
    val top = ranked.take(HOME_LEADERBOARD_SIZE)
    return if (top.any { it.entry.isYou }) top else top.dropLast(1) + ranked.first { it.entry.isYou }
}

/** The closest entry with a lower footprint than yours, or null if yours is the lowest. */
internal fun nextToBeat(ranked: List<RankedEntry>): LeaderboardEntry? {
    val you = ranked.first { it.entry.isYou }
    return ranked.lastOrNull { it.rank < you.rank }?.entry
}

@Composable
internal fun LeaderboardScreen(footprintTenthsKg: Int, modifier: Modifier = Modifier) {
    val ranked = rankedLeaderboard(footprintTenthsKg)
    val you = ranked.first { it.entry.isYou }
    val next = nextToBeat(ranked)

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader(
            title = stringResource(R.string.leaderboard_title),
            description = stringResource(R.string.leaderboard_description)
        )
        Column(
            modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF132B26))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.leaderboard_your_rank),
                        color = Color(0xFFCEE57D),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(R.string.leaderboard_rank_of, you.rank, ranked.size),
                        color = Color.White,
                        fontSize = 36.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (next == null) stringResource(R.string.leaderboard_lowest)
                        else stringResource(
                            R.string.leaderboard_gap,
                            footprintLabel(footprintTenthsKg - next.footprintTenthsKg),
                            next.name
                        ),
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ranked.forEach { LeaderboardRow(it, minHeight = 48.dp) }
            }
            Text(
                stringResource(R.string.leaderboard_sample_notice),
                color = Color(0xFF435E53),
                fontSize = 13.sp
            )
        }
    }
}

@Composable
internal fun LeaderboardRow(
    ranked: RankedEntry,
    minHeight: Dp,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    val green = Color(0xFF17654F)
    val entry = ranked.entry

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (entry.isYou) Color(0xFFDBECE2) else Color.White)
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier.semantics(mergeDescendants = true) {}
            )
            .heightIn(min = minHeight)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = ranked.rank.toString().padStart(2, '0'),
            modifier = Modifier.width(36.dp),
            color = green,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = entry.name,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            color = Color(0xFF142822),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${footprintLabel(entry.footprintTenthsKg)} kg CO₂e",
            color = Color(0xFF435E53),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        trailing()
    }
}
