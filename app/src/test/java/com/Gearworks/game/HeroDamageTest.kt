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
        HeroGameState.equipItem(HeroGameState.armorInventory.first())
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
}
