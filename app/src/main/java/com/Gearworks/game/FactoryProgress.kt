package com.Gearworks.game

/** Stable save keys keep machine levels independent of their display order. */
class FactoryProgress {
    companion object {
        const val MAX_LEVEL = 10
        val MACHINE_KEYS = listOf("smelter", "forge", "saw", "conveyor")
    }
    val levels = IntArray(MACHINE_KEYS.size)

    fun barCost(index: Int): Int = 0
    fun coinCost(index: Int): Int = 75 * (levels[index] + 1)
    fun canUpgrade(index: Int, bars: Int = HeroGameState.barCount, coins: Int = HeroGameState.coins): Boolean =
        levels[index] < MAX_LEVEL && coins >= coinCost(index)

    /** One transaction: an unaffordable upgrade never spends coins. */
    fun purchase(index: Int): Boolean = synchronized(HeroGameState) {
        if (!canUpgrade(index, HeroGameState.barCount, HeroGameState.coins)) return false
        HeroGameState.coins -= coinCost(index)
        levels[index]++
        true
    }

    fun snapshot(): Map<String, Int> = MACHINE_KEYS.mapIndexed { index, key ->
        key to levels[index].coerceIn(0, MAX_LEVEL)
    }.toMap()

    fun restore(saved: Map<String, Int>) {
        MACHINE_KEYS.forEachIndexed { index, key ->
            levels[index] = (saved[key] ?: 0).coerceIn(0, MAX_LEVEL)
        }
    }
}
