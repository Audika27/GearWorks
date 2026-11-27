package com.Gearworks.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryQuestTest {

    private class RecordingSink : StoryRewardSink {
        var reward: StoryReward? = null
        override fun grant(reward: StoryReward) {
            this.reward = reward
        }
    }

    private fun completeChapterOne(manager: StoryQuestManager) {
        manager.onEvent(StoryEvent(StoryEventType.WOOD_COLLECTED, 25))
        manager.onEvent(StoryEvent(StoryEventType.MACHINE_UPGRADED, 1, machineKey = "smelter"))
        manager.onEvent(
            StoryEvent(
                StoryEventType.GEAR_CRAFTED,
                gearTier = EquipmentTier.WOOD,
                gearTab = HeroTab.WEAPON
            )
        )
    }

    @Test
    fun chapterOneCompletesAndGrantsReward() {
        val sink = RecordingSink()
        val manager = StoryQuestManager(sink)

        assertEquals(1, manager.activeChapter?.chapterNumber)
        completeChapterOne(manager)

        assertTrue(manager.readyToClaim)
        val result = manager.claimCurrentChapter()

        assertTrue(result.success)
        assertEquals(75, sink.reward?.coins)
        assertEquals(50, sink.reward?.exp)
        assertEquals("Apprentice Smith", sink.reward?.title)
        assertEquals(2, manager.activeChapter?.chapterNumber)
        assertTrue(manager.snapshot.claimedChapters.contains(1))
    }

    @Test
    fun eventsFromWrongTierOrMachineDoNotAdvanceObjectives() {
        val manager = StoryQuestManager()

        manager.onEvent(StoryEvent(StoryEventType.GEAR_CRAFTED, gearTier = EquipmentTier.STONE, gearTab = HeroTab.AXE))
        manager.onEvent(StoryEvent(StoryEventType.MACHINE_UPGRADED, 3, machineKey = "forge"))

        val chapter = manager.activeChapter!!
        assertEquals(0, chapter.objectives.first { it.id == "ch1_wooden_sword" }.current)
        assertEquals(0, chapter.objectives.first { it.id == "ch1_smelter" }.current)
    }

    @Test
    fun chapterTwoUnlocksMerchantAndUsesAbsoluteLevelProgress() {
        val sink = RecordingSink()
        val manager = StoryQuestManager(sink)
        completeChapterOne(manager)
        manager.claimCurrentChapter()

        manager.onEvent(StoryEvent(StoryEventType.STONE_MINED, 30))
        manager.onEvent(
            StoryEvent(StoryEventType.GEAR_CRAFTED, gearTier = EquipmentTier.STONE, gearTab = HeroTab.AXE)
        )
        manager.onEvent(
            StoryEvent(StoryEventType.GEAR_CRAFTED, gearTier = EquipmentTier.STONE, gearTab = HeroTab.ARMOR)
        )
        manager.onEvent(StoryEvent(StoryEventType.HERO_LEVEL_REACHED, 3))
        manager.onEvent(StoryEvent(StoryEventType.HERO_LEVEL_REACHED, 5))

        val levelObjective = manager.activeChapter!!.objectives.first { it.id == "ch2_level" }
        assertEquals(5, levelObjective.current)
        assertTrue(manager.readyToClaim)

        val result = manager.claimCurrentChapter()
        assertTrue(result.success)
        assertEquals(200, sink.reward?.coins)
        assertEquals(3, sink.reward?.ironBars)
        assertTrue(manager.isMerchantUnlocked)
        assertEquals(3, manager.activeChapter?.chapterNumber)
    }

    @Test
    fun cannotClaimBeforeAllObjectivesComplete() {
        val manager = StoryQuestManager()
        manager.onEvent(StoryEvent(StoryEventType.WOOD_COLLECTED, 10))

        val result = manager.claimCurrentChapter()

        assertFalse(result.success)
        assertNull(result.reward)
        assertEquals(1, manager.activeChapter?.chapterNumber)
    }

    @Test
    fun snapshotRestoresProgress() {
        val first = StoryQuestManager()
        first.onEvent(StoryEvent(StoryEventType.WOOD_COLLECTED, 10))
        val saved = first.snapshot

        val second = StoryQuestManager()
        second.restore(saved)

        assertEquals(10, second.activeChapter!!.objectives.first { it.id == "ch1_wood" }.current)
        assertEquals(1, second.activeChapter?.chapterNumber)
    }

    @Test
    fun bossObjectiveIgnoresRegularMonsterKills() {
        val manager = StoryQuestManager(
            specs = listOf(
                ChapterSpec(
                    number = 1,
                    title = "Boss Test",
                    intro = emptyList(),
                    objectives = listOf(
                        ObjectiveSpec("boss", "Kalahkan Boss", 1, StoryEventType.MONSTER_DEFEATED, bossOnly = true)
                    )
                )
            )
        )

        manager.onEvent(StoryEvent(StoryEventType.MONSTER_DEFEATED, isBoss = false))
        assertFalse(manager.readyToClaim)

        manager.onEvent(StoryEvent(StoryEventType.MONSTER_DEFEATED, isBoss = true))
        assertTrue(manager.readyToClaim)
    }

    @Test
    fun completedChapterCannotBeClaimedTwice() {
        val manager = StoryQuestManager()
        completeChapterOne(manager)
        manager.claimCurrentChapter()

        val secondClaim = manager.claimCurrentChapter()

        assertFalse(secondClaim.success)
        assertEquals(2, manager.activeChapter?.chapterNumber)
    }

    @Test
    fun syncWorldStateCompletesAbsoluteMachineObjective() {
        val manager = StoryQuestManager(
            specs = listOf(
                ChapterSpec(
                    number = 1,
                    title = "Machine Sync",
                    intro = emptyList(),
                    objectives = listOf(
                        ObjectiveSpec(
                            "conv", "Upgrade Conveyor ke Level 3", 3,
                            StoryEventType.MACHINE_UPGRADED, machineKey = "conveyor", absolute = true
                        )
                    )
                )
            )
        )
        manager.worldStateProvider = { StoryWorldState(machineLevels = mapOf("conveyor" to 3)) }

        manager.syncWorldState()

        assertTrue(manager.readyToClaim)
        assertEquals(3, manager.activeChapter!!.objectives.first().current)
    }

    @Test
    fun restoreSyncsHeroLevelAndCraftedGear() {
        val manager = StoryQuestManager()
        val craftedAxe = EquipmentItem(
            id = "axe_stone_1",
            name = "Stone Axe",
            statBonus = 10,
            description = "Crafted in your factory. Level 1.",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/kapak batu.png",
            tab = HeroTab.AXE
        )
        val craftedArmor = EquipmentItem(
            id = "armor_stone_1",
            name = "Stone Armor",
            statBonus = 10,
            description = "Crafted in your factory. Level 1.",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/ARMOR/armor batu.png",
            tab = HeroTab.ARMOR
        )
        manager.worldStateProvider = {
            StoryWorldState(heroLevel = 5, gear = listOf(craftedAxe, craftedArmor))
        }

        manager.restore(StorySaveState(chapterIndex = 1))

        val chapter = manager.activeChapter!!
        assertEquals(2, chapter.chapterNumber)
        assertEquals(5, chapter.objectives.first { it.id == "ch2_level" }.current)
        assertTrue(chapter.objectives.first { it.id == "ch2_stone_axe" }.isCompleted)
        assertTrue(chapter.objectives.first { it.id == "ch2_stone_armor" }.isCompleted)
        assertEquals(0, chapter.objectives.first { it.id == "ch2_stone" }.current)
    }

    @Test
    fun restoreDoesNotReclaimAlreadyClaimedChapter() {
        val manager = StoryQuestManager()

        manager.restore(StorySaveState(chapterIndex = 0, claimedChapters = setOf(1, 2)))

        assertEquals(3, manager.activeChapter?.chapterNumber)
        assertTrue(manager.snapshot.claimedChapters.containsAll(setOf(1, 2)))
    }

    @Test
    fun starterGearDoesNotCountAsCraftedGear() {
        val manager = StoryQuestManager()
        val starterSword = EquipmentItem(
            id = "wooden_sword",
            name = "Wooden Sword",
            statBonus = 2,
            description = "A sturdy wooden training sword for beginner combat.",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/pedang kayu.png",
            tab = HeroTab.WEAPON
        )
        manager.worldStateProvider = { StoryWorldState(gear = listOf(starterSword)) }

        manager.restore(StorySaveState())

        assertEquals(0, manager.activeChapter!!.objectives.first { it.id == "ch1_wooden_sword" }.current)
    }

    @Test
    fun claimingChapterSyncsNextChapterWithExistingWorldState() {
        val manager = StoryQuestManager()
        completeChapterOne(manager)
        manager.worldStateProvider = { StoryWorldState(heroLevel = 5) }

        val result = manager.claimCurrentChapter()

        assertTrue(result.success)
        assertEquals(2, manager.activeChapter?.chapterNumber)
        assertEquals(5, manager.activeChapter!!.objectives.first { it.id == "ch2_level" }.current)
    }
}
