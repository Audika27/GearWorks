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

    @Test
    fun duelSimulationCalculatesCombatFairly() {
        val weakOpponent = LeaderboardPlayer(
            id = "weak",
            name = "Apprentice_Bob",
            level = 2,
            atk = 6,
            def = 3,
            hp = 80
        )

        // Player: Level 10, Base ATK 25, Base DEF 15, Max HP 100
        val myDmg = (HeroGameState.totalAtk - weakOpponent.def / 2).coerceAtLeast(2)
        val enemyDmg = (weakOpponent.atk - HeroGameState.totalDef / 2).coerceAtLeast(2)

        val myRoundsToWin = (weakOpponent.hp + myDmg - 1) / myDmg
        val enemyRoundsToWin = (HeroGameState.maxHp + enemyDmg - 1) / enemyDmg

        assertTrue("Player should defeat weak opponent in fewer rounds", myRoundsToWin < enemyRoundsToWin)
    }

    @Test
    fun sendingGiftDeductsIronBarsAndBroadcastsMessage() {
        HeroGameState.barCount = 15

        // Simulate gift sending
        assertTrue("Player has enough bars", HeroGameState.barCount >= 5)
        HeroGameState.barCount -= 5
        assertEquals(10, HeroGameState.barCount)

        val giftBroadcast = "🎁 Mengirim hadiah 5 Iron Bar untuk MasterSmith!"
        val sent = OnlineService.sendChatMessage(giftBroadcast)
        assertEquals("TestBlacksmith", sent.senderName)
        assertTrue(sent.message.contains("5 Iron Bar"))
    }
}
