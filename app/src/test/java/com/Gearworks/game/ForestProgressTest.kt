package com.Gearworks.game
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
class ForestProgressTest {
    @Before fun reset() { HeroGameState.resetToDefault() }
    @After fun cleanup() { HeroGameState.resetToDefault() }
    @Test fun reopeningMidChopKeepsTargetTreeDamageAndSwingWithoutDoubleHit() {
        val world = ForestWorld(); val controller = HeroController(world)
        world.hero.x = 3.5f; world.hero.y = 2.5f
        for (i in 0..1000) { controller.update(0.02f); if (controller.checkpoint().hit) break }
        assertTrue(controller.checkpoint().hit)
        val saved = ForestProgress.capture(world, controller)
        val restored = ForestWorld(); val resumed = HeroController(restored)
        saved.restore(restored, resumed)
        assertEquals(HeroState.CHOPPING, restored.hero.state)
        assertEquals(saved.brain, resumed.checkpoint())
        assertEquals(world.trees.map { it.hp }, restored.trees.map { it.hp })
        val target = saved.brain.target; val hp = restored.trees[target].hp
        controller.update(0.04f); resumed.update(0.04f)
        assertEquals(hp, restored.trees[target].hp)
        assertEquals(controller.checkpoint(), resumed.checkpoint())
        assertEquals(world.hero.x, restored.hero.x, 0.001f)
    }
    @Test fun damagedAndRegrowingTreesKeepTheirLocationsAndTimers() {
        val world = ForestWorld(); val controller = HeroController(world)
        world.trees[0].apply { hp = 0; growth = 0.3f; regrowTimer = 12f }
        world.trees[1].apply { hp = 7 }
        val saved = ForestProgress.capture(world, controller)
        val restored = ForestWorld(); saved.restore(restored, HeroController(restored))
        assertEquals(saved.trees, ForestProgress.capture(restored, HeroController(restored)).trees)
    }

    @Test fun axeSpeedVariesByEquipmentTier() {
        HeroGameState.equippedAxe = null
        assertEquals(0.90f, HeroController.currentSwingSeconds(), 0.001f)

        HeroGameState.equippedAxe = EquipmentItem("axe_kayu", "Kapak Kayu", 1, "Desc", "kapak_kayu.png", tab = HeroTab.AXE)
        assertEquals(0.90f, HeroController.currentSwingSeconds(), 0.001f)

        HeroGameState.equippedAxe = EquipmentItem("axe_stone", "Kapak Batu", 2, "Desc", "kapak_batu.png", tab = HeroTab.AXE)
        assertEquals(0.75f, HeroController.currentSwingSeconds(), 0.001f)

        HeroGameState.equippedAxe = EquipmentItem("axe_besi", "Kapak Besi", 3, "Desc", "kapak_besi.png", tab = HeroTab.AXE)
        assertEquals(0.60f, HeroController.currentSwingSeconds(), 0.001f)

        HeroGameState.equippedAxe = EquipmentItem("axe_gold", "Kapak Emas", 4, "Desc", "kapak_emas.png", tab = HeroTab.AXE)
        assertEquals(0.50f, HeroController.currentSwingSeconds(), 0.001f)
    }

    @Test fun pickaxeSpeedVariesByEquipmentTier() {
        HeroGameState.equippedPickaxe = null
        assertEquals(0.75f, MiningZoneManager.currentMiningSwingSeconds(), 0.001f)

        HeroGameState.equippedPickaxe = EquipmentItem("pickaxe_kayu", "Beliung Kayu", 1, "Desc", "pickaxe_kayu.png", tab = HeroTab.PICKAXE)
        assertEquals(0.75f, MiningZoneManager.currentMiningSwingSeconds(), 0.001f)

        HeroGameState.equippedPickaxe = EquipmentItem("pickaxe_stone", "Beliung Batu", 2, "Desc", "pickaxe_batu.png", tab = HeroTab.PICKAXE)
        assertEquals(0.62f, MiningZoneManager.currentMiningSwingSeconds(), 0.001f)

        HeroGameState.equippedPickaxe = EquipmentItem("pickaxe_besi", "Beliung Besi", 3, "Desc", "pickaxe_besi.png", tab = HeroTab.PICKAXE)
        assertEquals(0.50f, MiningZoneManager.currentMiningSwingSeconds(), 0.001f)

        HeroGameState.equippedPickaxe = EquipmentItem("pickaxe_gold", "Beliung Emas", 4, "Desc", "pickaxe_emas.png", tab = HeroTab.PICKAXE)
        assertEquals(0.40f, MiningZoneManager.currentMiningSwingSeconds(), 0.001f)
    }
}
