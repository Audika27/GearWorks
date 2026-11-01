package com.Gearworks.game
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
class FactoryPurchaseTest {
    @Before fun reset() { HeroGameState.resetToDefault() }
    @After fun cleanup() { HeroGameState.resetToDefault() }
    @Test fun conveyorRequiresBothResourcesAndChargesOnlyOnSuccess() {
        val progress = FactoryProgress()
        HeroGameState.barCount = 20; HeroGameState.coins = 24
        assertFalse(progress.purchase(3)); assertEquals(20, HeroGameState.barCount); assertEquals(24, HeroGameState.coins)
        HeroGameState.coins = 100; HeroGameState.barCount = 2
        assertFalse(progress.purchase(3)); assertEquals(2, HeroGameState.barCount); assertEquals(100, HeroGameState.coins)
        HeroGameState.barCount = 20
        assertTrue(progress.purchase(3)); assertEquals(17, HeroGameState.barCount); assertEquals(75, HeroGameState.coins)
        assertEquals(1, progress.levels[3]); assertEquals(6, progress.barCost(3)); assertEquals(50, progress.coinCost(3))
    }
    @Test fun allMachinesRequireBothResourcesAndMaxedMachinesCannotSpend() {
        val progress = FactoryProgress()
        HeroGameState.barCount = 100; HeroGameState.coins = 1000
        progress.levels[3] = FactoryProgress.MAX_LEVEL
        assertFalse(progress.purchase(3)); assertEquals(100, HeroGameState.barCount); assertEquals(1000, HeroGameState.coins)
        for (index in 0..2) {
            HeroGameState.coins = 24
            assertFalse(progress.purchase(index))
            HeroGameState.coins = 1000
            assertTrue(progress.purchase(index))
            assertEquals(975, HeroGameState.coins)
        }
        assertEquals(91, HeroGameState.barCount)
    }
}
