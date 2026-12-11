package com.example.carbontracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LeaderboardTest {
    private fun yourRank(ranked: List<RankedEntry>) = ranked.first { it.entry.isYou }.rank

    @Test
    fun lowerFootprintsRankFirst() {
        val ranked = rankedLeaderboard(260)
        assertEquals(listOf("Jeff M.", "Maya R.", "You", "Sam T."), ranked.take(4).map { it.entry.name })
        assertEquals((1..8).toList(), ranked.map { it.rank })
        assertEquals("Maya R.", nextToBeat(ranked)?.name)
    }

    @Test
    fun equalFootprintsShareARankAndTheNextRankIsSkipped() {
        val ranked = rankedLeaderboard(270)
        assertEquals(listOf(1, 2, 3, 3, 5), ranked.take(5).map { it.rank })
        assertEquals("Maya R.", nextToBeat(ranked)?.name)
    }

    @Test
    fun lowestFootprintHasNobodyToBeat() {
        assertEquals(1, yourRank(rankedLeaderboard(100)))
        assertNull(nextToBeat(rankedLeaderboard(100)))
        assertNull(nextToBeat(rankedLeaderboard(180)))
    }

    @Test
    fun homeKeepsYourRowAndRealRankWhenYouAreBelowTheTopFive() {
        assertEquals(rankedLeaderboard(260).take(5), homeLeaderboard(rankedLeaderboard(260)))
        val home = homeLeaderboard(rankedLeaderboard(500))
        assertEquals(listOf("Jeff M.", "Maya R.", "Sam T.", "Ari L.", "You"), home.map { it.entry.name })
        assertEquals(8, yourRank(home))
    }

    @Test
    fun podiumPutsFirstPlaceInTheMiddle() {
        val podium = podiumOrder(rankedLeaderboard(260).take(PODIUM_SIZE))
        assertEquals(listOf("Maya R.", "Jeff M.", "You"), podium.map { it.entry.name })
        assertEquals(listOf(2, 1, 3), podium.map { it.rank })
    }
}
