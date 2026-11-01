package com.Gearworks.game

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ForestWorldGrowthTest {
    @Test fun felledTreeDoesNotRegrowBeforeMinimumDelay() {
        val world = ForestWorld(Random(42))
        val tree = world.trees.first()
        repeat(tree.maxHp) { world.hitTree(tree) }
        world.update(0.7f)
        val wood = world.wood
        world.update(17.9f)
        assertEquals(0, tree.hp)
        assertEquals(wood, world.wood)
        assertTrue(tree.regrowTimer > 0f)
    }

    @Test fun regrowthAvoidsReservedAndOccupiedCellsAndGrowsGradually() {
        val world = ForestWorld(Random(7))
        val tree = world.trees.first()
        tree.hp = 0
        tree.regrowTimer = 0f
        for (row in 0 until ForestWorld.GRID) for (col in 0 until ForestWorld.GRID) {
            if (col != 4 || row != 4) world.reserve(col, row)
        }
        world.update(0.1f)
        assertEquals(4, tree.col)
        assertEquals(4, tree.row)
        assertEquals(0f, tree.growth, 0.0001f)
        assertFalse(tree.isChoppable)
        assertEquals(world.trees.size, world.trees.map { it.col to it.row }.distinct().size)
        world.update(1f)
        assertTrue(tree.growth in 0.19f..0.34f)
        assertFalse(tree.isChoppable)
        world.update(5f)
        assertTrue(tree.isChoppable)
    }

    @Test fun noTreeAppearsWhenEveryCellIsReserved() {
        val world = ForestWorld(Random(9))
        val tree = world.trees.first()
        tree.hp = 0
        tree.regrowTimer = 0f
        for (row in 0 until ForestWorld.GRID) for (col in 0 until ForestWorld.GRID) world.reserve(col, row)
        world.update(10f)
        assertEquals(0, tree.hp)
    }
}
