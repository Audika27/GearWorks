package com.Gearworks.game

import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test

class EquipmentSyncTest {
    @Before fun setup() { HeroGameState.resetToDefault() }
    @After fun restore() { HeroGameState.resetToDefault() }
    @Test fun craftedGoldSwordAppearsInHeroAndUsesGoldAnimationTier() {
        val before = HeroGameState.weaponInventory.size
        val item = EquipmentCatalog.grantCrafted("game/object/OTHER/EQUIPMENT/TOOLS/pedang gold.png", 1)!!
        assertEquals(before + 1, HeroGameState.weaponInventory.size)
        HeroGameState.equipItem(item)
        assertSame(item, HeroGameState.equippedWeapon)
        assertEquals(EquipmentTier.GOLD, EquipmentTier.of(HeroGameState.equippedWeapon?.id))
        assertEquals("VERSI ANIMASI ARMOR KAYU + PEDANG GOLD",
            EquipmentCatalog.animationDirectories("PEDANG", EquipmentTier.of(item.id), true).first())
    }
    @Test fun ironAliasesResolveToSameTierAcrossAllEquipmentScreens() {
        assertEquals(EquipmentTier.IRON, EquipmentTier.of("axe_besi"))
        assertEquals(EquipmentTier.IRON, EquipmentTier.of("pickaxe_iron_123"))
        assertEquals(EquipmentTier.IRON, EquipmentTier.of("iron_sword"))
    }
}
