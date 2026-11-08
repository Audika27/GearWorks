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
    @Test fun armorMaterialChangesAppearanceWithoutChangingWeaponTier() {
        val sword = EquipmentCatalog.grantCrafted("game/object/OTHER/EQUIPMENT/TOOLS/pedang gold.png", 1)!!
        val keys = mutableSetOf<String>()
        for ((asset, tier) in listOf("BATU" to "STONE", "BESI" to "IRON", "EMAS" to "GOLD")) {
            val armor = EquipmentCatalog.grantCrafted("game/object/OTHER/EQUIPMENT/ARMOR/ARMOR BADAN $asset.png", 1)!!
            val directory = EquipmentCatalog.characterDirectories("PEDANG", sword, armor).first()
            assertEquals("EQUIPPED/ARMOR_$tier/VERSI ANIMASI ARMOR KAYU + PEDANG GOLD", directory)
            keys.add(EquipmentCatalog.appearanceKey(sword, armor))
            assertEquals("EQUIPPED/ARMOR_$tier/VERSI ARMOR KAYU", EquipmentCatalog.characterDirectories("PEDANG", null, armor).first())
        }
        assertEquals(3, keys.size)
        assertEquals("VERSI ANIMASI PEDANG GOLD", EquipmentCatalog.characterDirectories("PEDANG", sword, null).first())
    }
    @Test fun gatheringToolsKeepTheirTierWhenArmorChanges() {
        val armor = EquipmentCatalog.grantCrafted("game/object/OTHER/EQUIPMENT/ARMOR/ARMOR BADAN BATU.png", 1)!!
        for ((asset, role, suffix) in listOf(Triple("kapak besi", "KAPAK", "BESI"), Triple("pickaxe gold", "PICKAXE", "GOLD"))) {
            val tool = EquipmentCatalog.grantCrafted("game/object/OTHER/EQUIPMENT/TOOLS/$asset.png", 1)!!
            assertEquals("EQUIPPED/ARMOR_STONE/VERSI ANIMASI ${if (role == "KAPAK") "AXE" else role} $suffix + ARMOR KAYU", EquipmentCatalog.characterDirectories(role, tool, armor).first())
            assertNotEquals(EquipmentCatalog.appearanceKey(tool, null), EquipmentCatalog.appearanceKey(tool, armor))
        }
    }
    @Test fun heroToolStatsMatchFactoryBonus() {
        val axe = EquipmentCatalog.grantCrafted("game/object/OTHER/EQUIPMENT/TOOLS/kapak batu.png", 3)!!
        val pickaxe = EquipmentCatalog.grantCrafted("game/object/OTHER/EQUIPMENT/TOOLS/pickaxe besi.png", 2)!!
        assertEquals(EquipmentCatalog.statDescription(axe.iconAssetPath, 3), EquipmentCatalog.statDescription(axe))
        assertEquals(EquipmentCatalog.statDescription(pickaxe.iconAssetPath, 2), EquipmentCatalog.statDescription(pickaxe))
        assertEquals("CHOP POWER +14", EquipmentCatalog.statDescription(HeroGameState.axeInventory.first()))
    }
}
