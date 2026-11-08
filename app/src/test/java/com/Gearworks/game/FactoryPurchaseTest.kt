package com.Gearworks.game
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test

class FactoryPurchaseTest {
    @Before fun reset() { HeroGameState.resetToDefault() }
    @After fun cleanup() { HeroGameState.resetToDefault() }

    @Test fun conveyorRequiresCoinsOnlyAndChargesOnlyOnSuccess() {
        val progress = FactoryProgress()
        HeroGameState.barCount = 10; HeroGameState.coins = 50
        // Cost is 75, player only has 50 coins -> fails, no coins or bars spent
        assertFalse(progress.purchase(3))
        assertEquals(10, HeroGameState.barCount)
        assertEquals(50, HeroGameState.coins)

        HeroGameState.coins = 100
        // Now player has 100 coins -> succeeds, costs 75 coins, barCount remains 10
        assertTrue(progress.purchase(3))
        assertEquals(10, HeroGameState.barCount)
        assertEquals(25, HeroGameState.coins)
        assertEquals(1, progress.levels[3])
        assertEquals(0, progress.barCost(3))
        assertEquals(150, progress.coinCost(3))
    }

    @Test fun allMachinesRequireCoinsOnlyAndMaxedMachinesCannotSpend() {
        val progress = FactoryProgress()
        HeroGameState.barCount = 50; HeroGameState.coins = 1000
        progress.levels[3] = FactoryProgress.MAX_LEVEL
        assertFalse(progress.purchase(3))
        assertEquals(50, HeroGameState.barCount)
        assertEquals(1000, HeroGameState.coins)

        for (index in 0..2) {
            HeroGameState.coins = 50
            assertFalse(progress.purchase(index))
            HeroGameState.coins = 1000
            assertTrue(progress.purchase(index))
            assertEquals(925, HeroGameState.coins)
        }
        // Bars are untouched
        assertEquals(50, HeroGameState.barCount)
    }
}
