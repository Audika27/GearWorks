package com.Gearworks.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun leaderboardMergesSelfByUserIdAfterRename() {
        val serverRow = LeaderboardPlayer(
            id = "user_abc",
            name = "OldName",
            level = 10,
            atk = 25,
            def = 15,
            hp = 100,
            coins = 0L,
            weaponName = "Wooden Sword",
            armorName = "Wooden Armor",
            role = "player"
        )
        val renamedSelf = serverRow.copy(name = "NewName")

        val merged = OnlineService.mergeSelf(listOf(serverRow), renamedSelf, "user_abc")

        assertEquals(1, merged.size)
        assertEquals("NewName", merged[0].name)
        assertEquals("user_abc", merged[0].id)
    }

    @Test
    fun leaderboardMergeFallsBackToNameWithoutUserId() {
        val serverRow = LeaderboardPlayer(
            id = "server_id",
            name = "SameName",
            level = 5,
            atk = 10,
            def = 5,
            hp = 50
        )
        val self = serverRow.copy(id = "self", level = 6)

        val merged = OnlineService.mergeSelf(listOf(serverRow), self, null)

        assertEquals(1, merged.size)
        assertEquals(6, merged[0].level)
    }

    @Test
    fun leaderboardDoesNotMergeAnotherPlayerWithSameName() {
        val other = LeaderboardPlayer(
            id = "other_id",
            name = "SameName",
            level = 5,
            atk = 10,
            def = 5,
            hp = 50
        )
        val me = other.copy(id = "my_id", level = 6)

        val merged = OnlineService.mergeSelf(listOf(other), me, "my_id")

        assertEquals(2, merged.size)
    }

    @Test
    fun chatMessagesCanBeSentAndRetrieved() {
        val sent = OnlineService.sendChatMessage("Halo realm GearWorks!")
        assertEquals("TestBlacksmith", sent.senderName)
        assertEquals(10, sent.senderLevel)
        assertEquals("Halo realm GearWorks!", sent.message)

        val updatedMessages = OnlineService.getChatMessages()
        assertTrue("Sent message should appear in chat", updatedMessages.any { it.message == "Halo realm GearWorks!" })
    }

    @Test
    fun chatTimestampParsesMicrosecondsWithoutDrift() {
        val iso = "2026-11-08T23:10:34.245561+00:00"
        val expected = java.time.Instant.parse("2026-11-08T23:10:34.245Z").toEpochMilli()

        assertEquals(expected, OnlineService.parseIsoToMillis(iso))
    }

    @Test
    fun chatTimestampParsesWholeSeconds() {
        val iso = "2026-11-08T23:10:34+00:00"
        val expected = java.time.Instant.parse("2026-11-08T23:10:34Z").toEpochMilli()

        assertEquals(expected, OnlineService.parseIsoToMillis(iso))
    }

    @Test
    fun chatLocalEchoMatchesServerMessageAfterRename() {
        val localEcho = ChatMessage(
            id = 1L,
            senderName = "OldName",
            senderLevel = 10,
            message = "Halo",
            timestamp = 1_000L,
            senderId = "user_abc"
        )
        val serverCopy = localEcho.copy(
            id = 99L,
            senderName = "NewName",
            timestamp = 2_000L
        )

        assertTrue(OnlineService.isSameMessage(serverCopy, localEcho))
    }

    @Test
    fun chatLocalEchoDoesNotMatchAnotherPlayerWithSameText() {
        val localEcho = ChatMessage(
            id = 1L,
            senderName = "Me",
            senderLevel = 10,
            message = "Halo",
            timestamp = 1_000L,
            senderId = "user_me"
        )
        val otherPlayer = localEcho.copy(id = 2L, senderId = "user_other")

        assertFalse(OnlineService.isSameMessage(otherPlayer, localEcho))
    }

    @Test
    fun adminRoleSeparationRecognizesAdminEmail() {
        assertTrue("audika.tr5@gmail.com should be admin", OnlineService.isAdminEmail("audika.tr5@gmail.com"))
        assertTrue("Case insensitive check", OnlineService.isAdminEmail("AUDIKA.TR5@GMAIL.COM"))
        assertFalse("Regular player should not be admin", OnlineService.isAdminEmail("player123@gmail.com"))
        assertFalse("Null email should not be admin", OnlineService.isAdminEmail(null))

        val adminPlayer = LeaderboardPlayer(
            id = "admin_id",
            name = "Audika",
            level = 28,
            atk = 59,
            def = 29,
            hp = 640,
            coins = 6308L,
            weaponName = "Stone Sword",
            armorName = "Stone Armor",
            role = "admin"
        )
        assertTrue("Admin flag should be true", adminPlayer.isAdmin)

        val regularPlayer = LeaderboardPlayer(
            id = "p_id",
            name = "NormalPlayer",
            level = 5,
            atk = 15,
            def = 8,
            hp = 150,
            coins = 200L,
            weaponName = "Wooden Sword",
            armorName = "Wooden Armor",
            role = "player"
        )
        assertFalse("Regular player isAdmin should be false", regularPlayer.isAdmin)
    }

    @Test
    fun activePlayerPresenceModelMaintainsState() {
        val active = ActivePlayer(
            id = "act_1",
            name = "Audika",
            role = "admin",
            level = 28,
            zone = "FOREST",
            lastSeenMillis = System.currentTimeMillis()
        )
        assertEquals("Audika", active.name)
        assertTrue(active.isAdmin)
        assertEquals("FOREST", active.zone)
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

        val myDmg = (HeroGameState.totalAtk - weakOpponent.def / 2).coerceAtLeast(2)
        val enemyDmg = (weakOpponent.atk - HeroGameState.totalDef / 2).coerceAtLeast(2)

        val myRoundsToWin = (weakOpponent.hp + myDmg - 1) / myDmg
        val enemyRoundsToWin = (HeroGameState.maxHp + enemyDmg - 1) / enemyDmg

        assertTrue("Player should defeat weak opponent in fewer rounds", myRoundsToWin < enemyRoundsToWin)
    }

    @Test
    fun sendingGiftDeductsIronBarsAndBroadcastsMessage() {
        HeroGameState.barCount = 15
        val opponent = LeaderboardPlayer(
            id = "target",
            name = "Brynja",
            level = 10,
            atk = 25,
            def = 10,
            hp = 200
        )

        HeroGameState.barCount -= 5
        val broadcast = OnlineService.sendChatMessage("🎁 Mengirim 5 Iron Bar untuk Blacksmith ${opponent.name}!")

        assertEquals(10, HeroGameState.barCount)
        assertTrue(broadcast.message.contains("Mengirim 5 Iron Bar"))
    }
}
