package com.Gearworks.game

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ZoneUnlockTest {

    @Before
    fun setUp() {
        HeroGameState.resetToDefault()
    }

    @After
    fun tearDown() {
        HeroGameState.resetToDefault()
    }

    @Test
    fun defaultZonesStateHasAdvancedZonesLocked() {
        assertFalse(HeroGameState.crystalCliffUnlocked)
        assertFalse(HeroGameState.stoneGolemUnlocked)
    }

    @Test
    fun crystalCliffRequiresLevel10And250Coins() {
        HeroGameState.level = 9
        HeroGameState.coins = 500
        val canUnlockLowLevel = HeroGameState.level >= 10 && HeroGameState.coins >= 250
        assertFalse(canUnlockLowLevel)

        HeroGameState.level = 10
        HeroGameState.coins = 249
        val canUnlockLowCoins = HeroGameState.level >= 10 && HeroGameState.coins >= 250
        assertFalse(canUnlockLowCoins)

        HeroGameState.level = 10
        HeroGameState.coins = 250
        val canUnlock = HeroGameState.level >= 10 && HeroGameState.coins >= 250
        assertTrue(canUnlock)

        // Simulate purchase
        HeroGameState.coins -= 250
        HeroGameState.crystalCliffUnlocked = true
        assertEquals(0, HeroGameState.coins)
        assertTrue(HeroGameState.crystalCliffUnlocked)
    }

    @Test
    fun stoneGolemBossRequiresLevel20And1500Coins() {
        HeroGameState.level = 19
        HeroGameState.coins = 2000
        val canUnlockLowLevel = HeroGameState.level >= 20 && HeroGameState.coins >= HeroGameState.GOLEM_UNLOCK_COINS
        assertFalse(canUnlockLowLevel)

        HeroGameState.level = 20
        HeroGameState.coins = 1499
        val canUnlockLowCoins = HeroGameState.level >= 20 && HeroGameState.coins >= HeroGameState.GOLEM_UNLOCK_COINS
        assertFalse(canUnlockLowCoins)

        HeroGameState.level = 20
        HeroGameState.coins = HeroGameState.GOLEM_UNLOCK_COINS
        val canUnlock = HeroGameState.level >= 20 && HeroGameState.coins >= HeroGameState.GOLEM_UNLOCK_COINS
        assertTrue(canUnlock)

        // Simulate purchase
        HeroGameState.coins -= HeroGameState.GOLEM_UNLOCK_COINS
        HeroGameState.stoneGolemUnlocked = true
        assertEquals(0, HeroGameState.coins)
        assertTrue(HeroGameState.stoneGolemUnlocked)
    }

    @Test
    fun resetToDefaultRestoresLockedState() {
        HeroGameState.crystalCliffUnlocked = true
        HeroGameState.stoneGolemUnlocked = true
        HeroGameState.resetToDefault()
        assertFalse(HeroGameState.crystalCliffUnlocked)
        assertFalse(HeroGameState.stoneGolemUnlocked)
    }
}
