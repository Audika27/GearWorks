package com.Gearworks.game

import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test

class HeroDamageTest {
    @Before fun setup() { HeroGameState.resetToDefault() }
    @After fun restore() { HeroGameState.resetToDefault() }
    @Test fun actualDamageRespectsDefenseAndCanReduceHpToZero() {
        HeroGameState.hp = 5
        val actual = HeroGameState.receiveDamage(100)
        assertEquals(5, actual)
        assertEquals(0, HeroGameState.hp)
        assertEquals(0, HeroGameState.receiveDamage(100))
    }
    @Test fun armorReducesDamageAndRespawnUsesClearForestTile() {
        val without = HeroGameState.receiveDamage(12)
        HeroGameState.hp = HeroGameState.maxHp
        val armor = EquipmentCatalog.grantCrafted("game/object/OTHER/EQUIPMENT/ARMOR/ARMOR BADAN KAYU.png", 1)!!
        HeroGameState.equipItem(armor)
        assertTrue(HeroGameState.receiveDamage(12) < without)
        HeroGameState.hp = 0
        val forest = ForestWorld()
        HeroRespawn.inForest(forest)
        assertEquals(HeroGameState.maxHp, HeroGameState.hp)
        assertTrue(forest.isWalkable(forest.hero.x.toInt(), forest.hero.y.toInt()))
        assertEquals(HeroState.IDLE, forest.hero.state)
    }
    @Test fun factoryStatPreviewMatchesGrantedEquipmentBonus() {
        val path = "game/object/OTHER/EQUIPMENT/TOOLS/pedang gold.png"
        val preview = EquipmentCatalog.craftedBonus(path, 3)
        val item = EquipmentCatalog.grantCrafted(path, 3)!!
        assertEquals(preview, item.statBonus)
        assertEquals("ATK +$preview", EquipmentCatalog.statDescription(path, 3))
    }
    @Test fun heroPassivelyRegeneratesSmallHpWhenNotInCombat() {
        HeroGameState.hp = 50
        HeroGameState.receiveDamage(10)
        val hpAfterHit = HeroGameState.hp

        // Immediately after taking damage (< 3s), no regen
        HeroGameState.updateRegen(1f)
        assertEquals(hpAfterHit, HeroGameState.hp)

        // After 3 seconds of not taking damage, small passive regen triggers
        HeroGameState.lastDamageTimeMs = System.currentTimeMillis() - 3500L
        HeroGameState.updateRegen(1f)
        assertTrue(HeroGameState.hp > hpAfterHit)
        assertTrue(HeroGameState.hp <= hpAfterHit + 3) // small gentle regen ~1.5 HP/s

        // When dead (hp = 0), regen is disabled
        HeroGameState.hp = 0
        HeroGameState.updateRegen(1f)
        assertEquals(0, HeroGameState.hp)

        // When maxHp reached, does not exceed maxHp
        HeroGameState.hp = HeroGameState.maxHp
        HeroGameState.updateRegen(1f)
        assertEquals(HeroGameState.maxHp, HeroGameState.hp)
    }
}
