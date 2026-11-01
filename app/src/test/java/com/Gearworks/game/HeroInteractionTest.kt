package com.Gearworks.game

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class HeroInteractionTest {
    private fun singleTreeWorld(): ForestWorld {
        HeroGameState.equippedAxe = null
        val world = ForestWorld(Random(42))
        world.trees.drop(1).forEach { it.hp = 0; it.regrowTimer = 10000f }
        world.hero.x = 1.5f
        world.hero.y = 0.5f
        return world
    }

    @Test fun heroMustApproachTrunkBeforeFirstHit() {
        val world = singleTreeWorld()
        val tree = world.trees.first()
        val controller = HeroController(world)
        var hit = false
        repeat(200) {
            controller.update(0.02f)
            if (tree.hp < tree.maxHp) {
                val distance = abs(world.hero.x - tree.col - 0.5f) + abs(world.hero.y - tree.row - 0.5f)
                assertTrue(distance <= HeroController.CHOP_REACH + 0.001f)
                hit = true
            }
        }
        assertTrue("Hero should reach and strike the tree", hit)
    }

    @Test fun woodenAxeNeedsMoreThanTenSecondsButFinishesTree() {
        val world = singleTreeWorld()
        val tree = world.trees.first()
        val controller = HeroController(world)
        repeat(500) { controller.update(0.02f) }
        assertTrue("A wooden axe should still be chopping after ten seconds", tree.hp > 0)
        repeat(500) { controller.update(0.02f) }
        assertEquals(0, tree.hp)
    }
    @Test fun impactDamageAndSoundWaitForForwardStrikeAndOccurOncePerSwing() {
        val world = singleTreeWorld()
        val controller = HeroController(world)
        val tree = world.trees.first()
        var impacts = 0
        var sounds = 0
        world.onImpactSparks = { _, _ -> impacts++ }
        world.onChopSound = { sounds++ }
        repeat(100) {
            if (world.hero.state != HeroState.CHOPPING) controller.update(0.02f)
        }
        assertEquals(HeroState.CHOPPING, world.hero.state)
        controller.update(HeroController.SWING_SECONDS * 0.63f)
        assertEquals(tree.maxHp, tree.hp)
        assertEquals(0, impacts)
        controller.update(0.02f)
        val progress = world.hero.animTime / HeroController.SWING_SECONDS
        assertEquals(3, HeroController.chopFrameIndex(progress))
        assertEquals(tree.maxHp - 1, tree.hp)
        assertEquals(1, impacts)
        assertEquals(1, sounds)
        controller.update(0.10f)
        assertEquals(1, impacts)
        assertEquals(1, sounds)
    }
}
