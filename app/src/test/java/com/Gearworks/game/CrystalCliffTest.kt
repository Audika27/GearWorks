package com.Gearworks.game

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class CrystalCliffTest {

    @Before
    fun setUp() {
        HeroGameState.resetToDefault()
    }

    @After
    fun tearDown() {
        HeroGameState.resetToDefault()
    }

    @Test
    fun heroWithoutPickaxeCannotMineCrystal() {
        HeroGameState.equippedPickaxe = null
        val canMine = HeroGameState.equippedPickaxe?.let {
            EquipmentTier.of(it.id) != EquipmentTier.WOOD
        } ?: false

        assertFalse("Hero without pickaxe must not be able to mine crystal", canMine)
    }

    @Test
    fun heroWithWoodenPickaxeCannotMineCrystal() {
        val woodenPickaxe = EquipmentItem(
            id = "pickaxe_wood",
            name = "Wooden Pickaxe",
            statBonus = 5,
            description = "A basic wooden pickaxe",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/pickaxe kayu.png",
            tab = HeroTab.PICKAXE
        )
        HeroGameState.equipItem(woodenPickaxe)

        assertEquals(EquipmentTier.WOOD, EquipmentTier.of(HeroGameState.equippedPickaxe?.id))

        val canMine = HeroGameState.equippedPickaxe?.let {
            EquipmentTier.of(it.id) != EquipmentTier.WOOD
        } ?: false

        assertFalse("Hero with wooden pickaxe must not be able to mine crystal", canMine)
    }

    @Test
    fun heroWithStonePickaxeOrHigherCanMineCrystal() {
        val stonePickaxe = EquipmentItem(
            id = "pickaxe_stone",
            name = "Stone Pickaxe",
            statBonus = 10,
            description = "A solid stone pickaxe",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/pickaxe batu.png",
            tab = HeroTab.PICKAXE
        )
        HeroGameState.equipItem(stonePickaxe)
        assertEquals(EquipmentTier.STONE, EquipmentTier.of(HeroGameState.equippedPickaxe?.id))

        val canMineWithStone = HeroGameState.equippedPickaxe?.let {
            EquipmentTier.of(it.id) != EquipmentTier.WOOD
        } ?: false
        assertTrue("Hero with stone pickaxe should be able to mine crystal", canMineWithStone)

        val ironPickaxe = EquipmentItem(
            id = "pickaxe_iron",
            name = "Iron Pickaxe",
            statBonus = 15,
            description = "A sturdy iron pickaxe",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/pickaxe iron.png",
            tab = HeroTab.PICKAXE
        )
        HeroGameState.equipItem(ironPickaxe)
        val canMineWithIron = HeroGameState.equippedPickaxe?.let {
            EquipmentTier.of(it.id) != EquipmentTier.WOOD
        } ?: false
        assertTrue("Hero with iron pickaxe should be able to mine crystal", canMineWithIron)
    }

    @Test
    fun crystalMiningSwingDurationIsSlowerThanIronMining() {
        // STONE
        assertTrue(
            "Stone pickaxe swing in crystal cliff must be slower than iron mine",
            EquipmentTier.STONE.crystalMiningSwingDuration > EquipmentTier.STONE.miningSwingDuration
        )
        assertEquals(0.90f, EquipmentTier.STONE.crystalMiningSwingDuration, 0.01f)
        assertEquals(0.62f, EquipmentTier.STONE.miningSwingDuration, 0.01f)

        // IRON
        assertTrue(
            "Iron pickaxe swing in crystal cliff must be slower than iron mine",
            EquipmentTier.IRON.crystalMiningSwingDuration > EquipmentTier.IRON.miningSwingDuration
        )
        assertEquals(0.75f, EquipmentTier.IRON.crystalMiningSwingDuration, 0.01f)
        assertEquals(0.50f, EquipmentTier.IRON.miningSwingDuration, 0.01f)

        // GOLD
        assertTrue(
            "Gold pickaxe swing in crystal cliff must be slower than iron mine",
            EquipmentTier.GOLD.crystalMiningSwingDuration > EquipmentTier.GOLD.miningSwingDuration
        )
        assertEquals(0.60f, EquipmentTier.GOLD.crystalMiningSwingDuration, 0.01f)
        assertEquals(0.40f, EquipmentTier.GOLD.miningSwingDuration, 0.01f)
    }

    @Test
    fun crystalOreSmeltingYieldsGoldBars() {
        // Hero has 10 crystal ore, 0 gold bars
        HeroGameState.crystalCount = 10
        HeroGameState.goldCount = 0

        // Smelter cycle: 2 crystal ore -> 1 gold bar
        val furnaceCapacity = 5
        val crystalBarsProduced = Math.min(furnaceCapacity, HeroGameState.crystalCount / 2)

        assertEquals(5, crystalBarsProduced)

        HeroGameState.crystalCount -= crystalBarsProduced * 2
        HeroGameState.goldCount += crystalBarsProduced

        assertEquals(0, HeroGameState.crystalCount)
        assertEquals(5, HeroGameState.goldCount)
    }

    @Test
    fun grantMaterialsUpdatesCrystalCount() {
        HeroGameState.crystalCount = 0
        HeroGameState.grantMaterials(crystal = 6)
        assertEquals(6, HeroGameState.crystalCount)
        assertEquals(6, HeroGameState.collectedCrystal)
    }

    @Test
    fun activeZoneIncludesCrystal() {
        val zone = ActiveZone.valueOf("CRYSTAL")
        assertEquals(ActiveZone.CRYSTAL, zone)
    }
}
