package com.Gearworks.game

/** Stable save keys keep machine levels independent of their display order. */
class FactoryProgress {
    companion object {
        const val MAX_LEVEL = 10
        val MACHINE_KEYS = listOf("smelter", "forge", "saw", "conveyor")
    }
    val levels = IntArray(MACHINE_KEYS.size)

    fun barCost(index: Int): Int = 3 * (levels[index] + 1)
    fun coinCost(index: Int): Int = 25 * (levels[index] + 1)
    fun canUpgrade(index: Int, bars: Int, coins: Int): Boolean =
        levels[index] < MAX_LEVEL && bars >= barCost(index) && coins >= coinCost(index)

    /** One transaction: an unaffordable upgrade never spends either resource. */
    fun purchase(index: Int): Boolean = synchronized(HeroGameState) {
        if (!canUpgrade(index, HeroGameState.barCount, HeroGameState.coins)) return false
        HeroGameState.barCount -= barCost(index)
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
