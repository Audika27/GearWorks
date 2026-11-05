package com.Gearworks.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OnlineFeaturesTest {

    @Before
    fun setup() {
        HeroGameState.resetToDefault()
        HeroGameState.playerName = "TestBlacksmith"
        HeroGameState.level = 10
        HeroGameState.baseAtk = 25
        HeroGameState.baseDef = 15
    }

    @Test
    fun leaderboardIncludesCurrentPlayerAndCalculatesRank() {
        val leaderboard = OnlineService.getLeaderboard()
        assertTrue("Leaderboard should have players", leaderboard.isNotEmpty())

        val self = leaderboard.firstOrNull { it.name.equals("TestBlacksmith", ignoreCase = true) }
        assertTrue("Current player should be in leaderboard", self != null)
        assertEquals(10, self?.level)
        assertTrue("Rank should be calculated", (self?.rank ?: 0) >= 1)

        // Verify descending order by level
        for (i in 0 until leaderboard.size - 1) {
            assertTrue(
                "Leaderboard should be sorted by level desc",
                leaderboard[i].level >= leaderboard[i + 1].level
            )
        }
    }

    @Test
    fun chatMessagesCanBeRetrievedAndSent() {
        val initialMessages = OnlineService.getChatMessages()
        assertTrue("Chat should have initial community messages", initialMessages.isNotEmpty())

        val sent = OnlineService.sendChatMessage("Halo realm GearWorks!")
        assertEquals("TestBlacksmith", sent.senderName)
        assertEquals(10, sent.senderLevel)
        assertEquals("Halo realm GearWorks!", sent.message)

        val updatedMessages = OnlineService.getChatMessages()
        assertTrue("Sent message should appear in chat", updatedMessages.any { it.message == "Halo realm GearWorks!" })
    }

    @Test
    fun playerProfileDataIntegrity() {
        val player = LeaderboardPlayer(
            id = "test_id",
            name = "IronWarrior",
            level = 20,
            atk = 60,
            def = 30,
            hp = 500,
            coins = 9999L,
            weaponName = "Steel Greatsword",
            armorName = "Heavy Iron Armor",
            rank = 1
        )

        assertEquals("IronWarrior", player.name)
        assertEquals(20, player.level)
        assertEquals(60, player.atk)
        assertEquals(30, player.def)
        assertEquals(500, player.hp)
        assertEquals(1, player.rank)
    }
}
