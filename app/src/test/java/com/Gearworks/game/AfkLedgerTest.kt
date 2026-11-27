package com.Gearworks.game

import org.junit.Assert.*
import org.junit.Test

class AfkLedgerTest {
    @Test fun offNeverGrantsRewardsForTimeOutsideApp() {
        val ledger = AfkLedger(settledAt = 1000L)
        assertEquals(AfkReward(), ledger.settle(86401000L))
    }
    @Test fun offlineCollectionPreservesRemainderAndCannotBeClaimedTwice() {
        val ledger = AfkLedger(AfkFocus.MATERIAL, AfkSite.FOREST, 1000L)
        assertEquals(AfkReward(wood = 6), ledger.settle(36000L))
        assertEquals(5000L, ledger.carryMillis)
        assertEquals(AfkReward(), ledger.settle(36000L))
        assertEquals(AfkReward(wood = 3), ledger.settle(46000L))
    }
    @Test fun switchingToHuntDoesNotTurnOldMaterialTimeIntoExperience() {
        val ledger = AfkLedger(AfkFocus.MATERIAL, AfkSite.MINING, 0L, intervalMillis = 12000L)
        assertEquals(AfkReward(ore = 6, stone = 2), ledger.change(AfkFocus.HUNT, AfkSite.MINING, 25000L, 10000L))
        assertEquals(AfkReward(experience = 25), ledger.settle(35000L))
        assertEquals(AfkReward(), ledger.change(AfkFocus.OFF, AfkSite.MINING, 35000L, 10000L))
        assertEquals(AfkReward(), ledger.settle(100000L))
    }
    @Test fun repeatingSelectionKeepsCompletedWorkAndBackwardClockGrantsNothing() {
        val ledger = AfkLedger(AfkFocus.MATERIAL, AfkSite.FOREST, 1000L)
        ledger.change(AfkFocus.MATERIAL, AfkSite.FOREST, 11000L, 15000L)
        assertEquals(AfkReward(), ledger.settle(500L))
        assertEquals(AfkReward(wood = 3), ledger.settle(16000L))
    }

    @Test fun offlineTimeIsCappedAtTwoHoursToPreventRunawayRewards() {
        val ledger = AfkLedger(AfkFocus.MATERIAL, AfkSite.FOREST, 0L, intervalMillis = 15000L)
        // 10 days offline
        val reward = ledger.settle(10 * 24 * 3600 * 1000L)
        // Capped to at most 480 cycles (2 hours * 4 cycles/min) -> 480 * 3 wood = 1440 wood
        assertEquals(480 * 3, reward.wood)
    }

    @Test fun offlineHuntExperienceIsCappedAndNeverExceedsMaxExp() {
        HeroGameState.level = 10
        HeroGameState.maxExp = 640
        val ledger = AfkLedger(AfkFocus.HUNT, AfkSite.FOREST, 0L, intervalMillis = 10000L)
        // Days offline
        val reward = ledger.settle(5 * 86400 * 1000L)
        assertTrue("EXP must not exceed HeroGameState.maxExp", reward.experience <= HeroGameState.maxExp)
    }
}
