package com.example.carbontracker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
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
internal const val PODIUM_SIZE = 3

/** Podium entries in display order: second place, first, then third. */
internal fun podiumOrder(top: List<RankedEntry>): List<RankedEntry> =
    listOfNotNull(top.getOrNull(1), top.getOrNull(0), top.getOrNull(2))

internal const val JEFF_LEADERBOARD_NAME = "Jeff M."

private val sampleFriends = listOf(
    LeaderboardEntry(JEFF_LEADERBOARD_NAME, 180),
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
internal fun LeaderboardScreen(
    footprintTenthsKg: Int,
    onJeffClick: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            Podium(ranked.take(PODIUM_SIZE), onJeffClick)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ranked.drop(PODIUM_SIZE).forEach { entry ->
                    LeaderboardRow(
                        ranked = entry,
                        minHeight = 48.dp,
                        onClick = if (entry.entry.name == JEFF_LEADERBOARD_NAME) onJeffClick else null
                    )
                }
            }
        }
    }
}

private val PodiumColors = listOf(Color(0xFFD9B44A), Color(0xFFB8C2C0), Color(0xFFC98B5A))
private val PodiumHeights = listOf(112.dp, 84.dp, 64.dp)

/** The top three as podium steps, first place in the middle. Steps follow list position, labels show the shared rank. */
@Composable
private fun Podium(top: List<RankedEntry>, onJeffClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        podiumOrder(top).forEach { ranked ->
            val place = top.indexOf(ranked)
            val entry = ranked.entry
            val description = stringResource(
                R.string.leaderboard_podium_description,
                ranked.rank,
                entry.name,
                footprintLabel(entry.footprintTenthsKg)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (entry.name == JEFF_LEADERBOARD_NAME) {
                            Modifier.clickable(role = Role.Button, onClick = onJeffClick)
                        } else {
                            Modifier
                        }
                    )
                    .clearAndSetSemantics { contentDescription = description },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier
                        .size(if (place == 0) 52.dp else 44.dp)
                        .clip(CircleShape)
                        .background(if (entry.isYou) Color(0xFF17654F) else Color(0xFFDBECE2)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        entry.name.take(1),
                        color = if (entry.isYou) Color.White else Color(0xFF17654F),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    entry.name,
                    modifier = Modifier.padding(top = 6.dp),
                    color = Color(0xFF142822),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${footprintLabel(entry.footprintTenthsKg)} kg",
                    modifier = Modifier.padding(bottom = 6.dp),
                    color = Color(0xFF435E53),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(PodiumHeights[place])
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .background(PodiumColors[place]),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(
                        ranked.rank.toString(),
                        modifier = Modifier.padding(top = 10.dp),
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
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
