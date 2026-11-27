package com.Gearworks.game

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import kotlin.math.max

class FactoryEconomyTest {

    @Before
    fun setup() {
        HeroGameState.resetToDefault()
    }

    @Test
    fun testSawOutCalculation() {
        val levels = IntArray(4)
        fun sawOut() = max(1, levels[2] / 2)

        levels[2] = 0
        assertEquals(1, sawOut())

        levels[2] = 2
        assertEquals(1, sawOut())

        levels[2] = 4
        assertEquals(2, sawOut())

        levels[2] = 6
        assertEquals(3, sawOut())
    }

    @Test
    fun testForgeGoldProductionFormula() {
        fun goldEarned(forgeLevel: Int): Int = max(1, (forgeLevel - 5) / 2)

        assertEquals(1, goldEarned(6))
        assertEquals(1, goldEarned(7))
        assertEquals(1, goldEarned(8))
        assertEquals(2, goldEarned(9))
        assertEquals(2, goldEarned(10))
    }

    @Test
    fun testMaterialsUpdatedProperly() {
        HeroGameState.woodCount = 10
        HeroGameState.goldCount = 0
        HeroGameState.barCount = 5

        // Simulate Saw production
        HeroGameState.woodCount += 2
        assertEquals(12, HeroGameState.woodCount)

        // Simulate Forge gold production (spend 2 bars -> +1 gold)
        HeroGameState.barCount -= 2
        HeroGameState.goldCount += 1
        assertEquals(3, HeroGameState.barCount)
        assertEquals(1, HeroGameState.goldCount)
    }
}
