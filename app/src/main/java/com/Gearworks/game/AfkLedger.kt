package com.Gearworks.game

enum class AfkSite { FOREST, MINING }

data class AfkReward(val wood: Int = 0, val ore: Int = 0, val stone: Int = 0, val experience: Int = 0) {
    fun apply() = synchronized(HeroGameState) {
        HeroGameState.grantMaterials(wood, ore, stone)
        if (experience > 0) {
            // Batasi perolehan EXP offline agar tidak melompati banyak level sekaligus (anti-level doubling)
            val safeExp = experience.coerceAtMost(HeroGameState.maxExp)
            HeroGameState.addExp(safeExp)
        }
    }
}

/** Wall-clock ledger; independent of the visible island and safe to resume after process death. */
class AfkLedger(
    var mode: AfkFocus = AfkFocus.OFF,
    var site: AfkSite = AfkSite.FOREST,
    var settledAt: Long,
    var carryMillis: Long = 0L,
    var intervalMillis: Long = 15000L
) {
    companion object {
        /** Maksimal akumulasi offline 2 jam untuk mencegah lonjakan reward & EXP berlebih saat update app */
        const val MAX_OFFLINE_MILLIS = 2 * 3600 * 1000L
    }

    fun settle(now: Long): AfkReward {
        if (now <= settledAt) return AfkReward()
        val elapsed = (now - settledAt).coerceIn(0L, MAX_OFFLINE_MILLIS)
        settledAt = now
        if (mode == AfkFocus.OFF) { carryMillis = 0; return AfkReward() }
        val total = carryMillis + elapsed
        val interval = intervalMillis.coerceAtLeast(1000L)
        val cycles = (total / interval).coerceAtMost(480L).toInt()
        carryMillis = total % interval
        return when {
            mode == AfkFocus.HUNT -> {
                // Dalam mode berburu offline, batasi perolehan EXP maksimal 1 level
                val exp = (cycles * 25).coerceAtMost(HeroGameState.maxExp)
                AfkReward(experience = exp)
            }
            site == AfkSite.MINING -> AfkReward(ore = cycles * 3, stone = cycles)
            else -> AfkReward(wood = cycles * 3)
        }
    }

    fun change(focus: AfkFocus, materialSite: AfkSite, now: Long, interval: Long): AfkReward {
        val previous = settle(now)
        if (mode == focus && site == materialSite && intervalMillis == interval) return previous
        mode = focus
        site = materialSite
        intervalMillis = interval.coerceAtLeast(1000L)
        carryMillis = 0
        return previous
    }
}
