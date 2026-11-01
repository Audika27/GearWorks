package com.Gearworks.game
import org.junit.Assert.*
import org.junit.Test
class CombatRewardsTest {
    @Test fun tenLevelsAboveReducesExpButStrongerMonstersDoNotPenalizeHero() {
        assertEquals(25, CombatRewards.experience(25, 10, 1))
        assertEquals(6, CombatRewards.experience(25, 11, 1))
        assertEquals(6, CombatRewards.experience(25, 26, 3))
        assertEquals(25, CombatRewards.experience(25, 1, 11))
        assertEquals(1, CombatRewards.experience(1, 11, 1))
        assertEquals(0, CombatRewards.experience(0, 11, 1))
    }
}
