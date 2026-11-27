package com.Gearworks.game

object CombatRewards {
    /** Overleveled heroes earn 25% EXP from monsters at least ten levels below. */
    fun experience(base: Int, heroLevel: Int, monsterLevel: Int): Int = when {
        base <= 0 -> 0
        heroLevel - monsterLevel >= 10 -> (base / 4).coerceAtLeast(1)
        else -> base
    }
}
