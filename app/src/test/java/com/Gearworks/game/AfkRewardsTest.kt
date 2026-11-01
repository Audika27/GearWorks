package com.Gearworks.game

import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test

class AfkRewardsTest {
    @Before fun reset() { HeroGameState.resetToDefault() }
    @After fun restore() { HeroGameState.resetToDefault() }

    @Test fun experienceLevelsUpAndCarriesRemainderWithoutGrantingMaterialsOrCoins() {
        val coins = HeroGameState.coins
        HeroGameState.gainExperience(250)
        assertEquals(2, HeroGameState.level)
        assertEquals(150, HeroGameState.currentExp)
        assertEquals(160, HeroGameState.maxExp)
        assertEquals(coins, HeroGameState.coins)
        assertEquals(0, HeroGameState.collectedWood)
        assertEquals(0, HeroGameState.collectedOre)
    }

    @Test fun felledTreesGrantMaterialOnlyAfterFallingCompletes() {
        val world = ForestWorld()
        val tree = world.trees.first()
        repeat(tree.maxHp) { world.hitTree(tree) }
        assertEquals(0, HeroGameState.collectedWood)
        world.update(0.7f)
        assertEquals(tree.woodYield, HeroGameState.collectedWood)
        assertEquals(12 + tree.woodYield, HeroGameState.woodCount)
        world.update(0.1f)
        assertEquals(12 + tree.woodYield, HeroGameState.woodCount)
        assertEquals(0, HeroGameState.currentExp)
    }

    @Test fun forestKeepsClearWalkingSpaceWithEightDistinctTrees() {
        val world = ForestWorld()
        assertEquals(8, world.trees.size)
        assertEquals(8, world.trees.map { it.col to it.row }.distinct().size)
        assertTrue(world.isWalkable(3, 3))
        assertTrue(world.isWalkable(3, 2))
        assertTrue(world.isWalkable(4, 4))
    }
}
