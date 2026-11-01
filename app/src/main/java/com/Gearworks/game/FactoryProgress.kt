package com.Gearworks.game

/** Stable save keys keep machine levels independent of their display order. */
class FactoryProgress {
    companion object {
        const val MAX_LEVEL = 10
        val MACHINE_KEYS = listOf("smelter", "forge", "saw", "conveyor")
    }
    val levels = IntArray(MACHINE_KEYS.size)

    fun snapshot(): Map<String, Int> = MACHINE_KEYS.mapIndexed { index, key ->
        key to levels[index].coerceIn(0, MAX_LEVEL)
    }.toMap()

    fun restore(saved: Map<String, Int>) {
        MACHINE_KEYS.forEachIndexed { index, key ->
            levels[index] = (saved[key] ?: 0).coerceIn(0, MAX_LEVEL)
        }
    }
}
