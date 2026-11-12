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
    @Test fun stoneGolemKillsWeakArmorsButIsWinnableWithIronGearAtLevel20() {
        assertEquals(40f, ZoneGdxScreen.BOSS_RESPAWN_COOLDOWN_SECONDS, 0.01f)
        assertEquals(20, ZoneGdxScreen.BOSS_LEVEL)
        assertEquals(760, ZoneGdxScreen.BOSS_MAX_HP)

        fun simulateFightDamage(armorPath: String?, craftLevel: Int = 1, p1Hits: Int, p2Hits: Int): Int {
            HeroGameState.resetToDefault()
            repeat(19) { HeroGameState.levelUp() }
            if (armorPath != null) {
                HeroGameState.equipItem(EquipmentCatalog.grantCrafted(armorPath, craftLevel)!!)
            }
            var total = 0
            repeat(p1Hits) { total += HeroGameState.receiveDamage(ZoneGdxScreen.BOSS_PHASE1_RAW_DAMAGE) }
            repeat(p2Hits) { total += HeroGameState.receiveDamage(ZoneGdxScreen.BOSS_PHASE2_RAW_DAMAGE) }
            return total
        }

        // Level 20 hero has 480 maxHp
        // No armor, Wooden armor, and Stone armor all succumb over a 760 HP boss fight
        assertEquals(480, simulateFightDamage(null, 1, p1Hits = 7, p2Hits = 10))
        assertEquals(480, simulateFightDamage("game/object/OTHER/EQUIPMENT/ARMOR/ARMOR BADAN KAYU.png", 3, p1Hits = 8, p2Hits = 11))
        assertEquals(480, simulateFightDamage("game/object/OTHER/EQUIPMENT/ARMOR/ARMOR BADAN BATU.png", 3, p1Hits = 8, p2Hits = 11))

        // Crafted Iron Armor (Lv.3 required by factory upgrades) + Iron Sword (~8 P1 + 10 P2 hits) survives with real tension
        val ironDamageTaken = simulateFightDamage("game/object/OTHER/EQUIPMENT/ARMOR/ARMOR BADAN BESI.png", 3, p1Hits = 8, p2Hits = 10)
        assertTrue(ironDamageTaken in 380 until 480)
        assertTrue(HeroGameState.hp > 0)
    }
    @Test fun stoneGolemResetsToFullHpAfter10SecondsWithoutDamage() {
        assertEquals(10f, ZoneGdxScreen.BOSS_RESET_NO_DAMAGE_SECONDS, 0.01f)
        assertFalse(ZoneGdxScreen.shouldResetBossHp(300, 760, 9.9f))
        assertTrue(ZoneGdxScreen.shouldResetBossHp(300, 760, 10f))
        assertFalse(ZoneGdxScreen.shouldResetBossHp(760, 760, 15f))
        assertFalse(ZoneGdxScreen.shouldResetBossHp(0, 760, 15f))
    }
}
