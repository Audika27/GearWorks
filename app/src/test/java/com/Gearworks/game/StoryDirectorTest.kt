package com.Gearworks.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryDirectorTest {

    private fun say(
        speaker: StorySpeaker = StorySpeaker.HERO,
        text: String = "halo"
    ) = StoryBeat.Say(speaker, "neutral", text)

    private fun scene(
        id: String,
        beats: List<StoryBeat>,
        trigger: StoryTrigger = StoryTrigger(),
        conditions: List<StoryCondition> = emptyList(),
        once: Boolean = true,
        skippable: Boolean = true,
        nextSceneId: String? = null
    ) = StoryScene(
        id = id,
        chapter = 1,
        title = id,
        background = "forge",
        beats = beats,
        trigger = trigger,
        conditions = conditions,
        once = once,
        skippable = skippable,
        nextSceneId = nextSceneId
    )

    @Test
    fun sceneStartsOnlyWhenDirectorIsAttached() {
        val director = StoryDirector(listOf(scene("a", listOf(say()))))
        var started = 0
        director.onSceneStarted = { started++ }

        assertTrue(director.startScene("a"))
        assertFalse(director.isPlaying)
        assertEquals(0, started)

        director.attach()

        assertTrue(director.isPlaying)
        assertEquals("a", director.currentScene?.id)
        assertEquals(1, started)
    }

    @Test
    fun advanceFinishesSceneAndChainsNextScene() {
        val director = StoryDirector(
            listOf(
                scene("a", listOf(say(text = "1"), say(text = "2")), nextSceneId = "b"),
                scene("b", listOf(say(text = "3")))
            )
        )
        val beats = mutableListOf<StoryBeat>()
        director.onBeat = { beats.add(it) }
        director.attach()
        director.startScene("a")

        director.advance()
        director.advance()

        assertTrue(director.hasSeen("a"))
        assertEquals("b", director.currentScene?.id)
        assertEquals(3, beats.size)
    }

    @Test
    fun onceOnlySceneDoesNotReplayUnlessForced() {
        val director = StoryDirector(listOf(scene("a", listOf(say()))))
        director.attach()
        director.startScene("a")
        director.advance()
        assertTrue(director.hasSeen("a"))
        assertFalse(director.isPlaying)

        assertFalse(director.startScene("a"))
        assertTrue(director.startScene("a", force = true))
        assertTrue(director.isPlaying)
    }

    @Test
    fun choiceAppliesFlagAndAffinityThenShowsReply() {
        val choice = StoryChoice(
            text = "Percaya",
            effects = listOf(
                StoryEffect.SetFlag("trust", 2),
                StoryEffect.AddAffinity(StorySpeaker.SMITH, 3)
            ),
            replySpeaker = StorySpeaker.SMITH,
            replyExpression = "warm",
            reply = "Bagus."
        )
        val director = StoryDirector(
            listOf(
                scene(
                    "a",
                    listOf(
                        StoryBeat.Choose("Pilih", listOf(choice)),
                        say(text = "selesai")
                    )
                )
            )
        )
        director.attach()
        director.startScene("a")

        director.choose(0)

        assertEquals(2, director.flag("trust"))
        assertEquals(3, director.affinityOf(StorySpeaker.SMITH))
        val reply = director.currentBeat as StoryBeat.Say
        assertEquals(StorySpeaker.SMITH, reply.speaker)
        assertEquals("Bagus.", reply.text)

        director.advance()
        assertEquals("selesai", (director.currentBeat as StoryBeat.Say).text)
    }

    @Test
    fun lockedChoiceIsUnavailableAndCannotBeChosen() {
        val locked = StoryChoice(
            text = "Rahasia",
            requires = listOf(StoryCondition("found_secret", 1))
        )
        val director = StoryDirector(
            listOf(
                scene(
                    "a",
                    listOf(StoryBeat.Choose("Pilih", listOf(locked)), say(text = "akhir"))
                )
            )
        )
        director.attach()
        director.startScene("a")

        assertFalse(director.isChoiceAvailable(locked))
        director.choose(0)
        assertTrue(director.currentBeat is StoryBeat.Choose)
        assertEquals(0, director.flag("found_secret"))
    }

    @Test
    fun affinityIsClampedToHundred() {
        val director = StoryDirector(
            listOf(
                scene(
                    "a",
                    listOf(
                        StoryBeat.Choose(
                            "Pilih",
                            listOf(
                                StoryChoice(
                                    text = "Sangat percaya",
                                    effects = listOf(StoryEffect.AddAffinity(StorySpeaker.MERA, 150))
                                )
                            )
                        )
                    )
                )
            )
        )
        director.attach()
        director.startScene("a")
        director.choose(0)

        assertEquals(100, director.affinityOf(StorySpeaker.MERA))
    }

    @Test
    fun eventTriggerMatchesMachineKeyAndMinAmount() {
        val director = StoryDirector(
            listOf(
                scene(
                    "smelter",
                    listOf(say()),
                    trigger = StoryTrigger(
                        type = StoryTriggerType.EVENT,
                        event = StoryEventType.MACHINE_UPGRADED,
                        machineKey = "smelter",
                        minAmount = 2
                    )
                )
            )
        )
        director.attach()

        director.onEvent(StoryEvent(StoryEventType.MACHINE_UPGRADED, 2, machineKey = "forge"))
        assertFalse(director.isPlaying)

        director.onEvent(StoryEvent(StoryEventType.MACHINE_UPGRADED, 1, machineKey = "smelter"))
        assertFalse(director.isPlaying)

        director.onEvent(StoryEvent(StoryEventType.MACHINE_UPGRADED, 2, machineKey = "smelter"))
        assertTrue(director.isPlaying)
    }

    @Test
    fun blockedDirectorQueuesSceneUntilUnblocked() {
        val director = StoryDirector(listOf(scene("a", listOf(say()))))
        director.attach()
        director.setBlocked(true)

        assertTrue(director.startScene("a"))
        assertFalse(director.isPlaying)

        director.setBlocked(false)
        assertTrue(director.isPlaying)
    }

    @Test
    fun skipSceneStopsAtChoiceWhenSceneWasSeen() {
        val director = StoryDirector(
            listOf(
                scene(
                    "a",
                    listOf(
                        say(text = "1"),
                        say(text = "2"),
                        StoryBeat.Choose("Pilih", listOf(StoryChoice("Lanjut"))),
                        say(text = "3")
                    )
                )
            )
        )
        director.restore(StorySaveState(seenScenes = setOf("a")))
        director.attach()
        director.startScene("a", force = true)

        director.skipScene()
        assertTrue(director.currentBeat is StoryBeat.Choose)

        director.choose(0)
        assertEquals("3", (director.currentBeat as StoryBeat.Say).text)

        director.skipScene()
        assertFalse(director.isPlaying)
    }

    @Test
    fun skipSceneIgnoredOnFirstPlaythrough() {
        val director = StoryDirector(
            listOf(scene("a", listOf(say(text = "1"), say(text = "2"))))
        )
        director.attach()
        director.startScene("a")

        director.skipScene()

        assertTrue(director.isPlaying)
        assertEquals("1", (director.currentBeat as StoryBeat.Say).text)
    }

    @Test
    fun claimSceneIsPendingUntilPlayed() {
        val director = StoryDirector(
            listOf(
                scene(
                    "outro",
                    listOf(say()),
                    trigger = StoryTrigger(StoryTriggerType.CHAPTER_CLAIM, chapter = 1)
                )
            )
        )

        assertTrue(director.hasPendingClaimScene(1))
        assertFalse(director.hasPendingClaimScene(2))

        director.attach()
        director.onChapterClaim(1)
        assertTrue(director.isPlaying)
        director.advance()

        assertFalse(director.hasPendingClaimScene(1))
    }

    @Test
    fun restoreClearsPlaybackAndRestoresVnState() {
        val director = StoryDirector(listOf(scene("a", listOf(say()))))
        director.attach()
        director.startScene("a")
        assertTrue(director.isPlaying)

        director.restore(
            StorySaveState(
                seenScenes = setOf("b"),
                storyFlags = mapOf("trust" to 2),
                affinity = mapOf("MERA" to 7)
            )
        )

        assertFalse(director.isPlaying)
        assertTrue(director.hasSeen("b"))
        assertFalse(director.hasSeen("a"))
        assertEquals(2, director.flag("trust"))
        assertEquals(7, director.affinityOf(StorySpeaker.MERA))
    }

    @Test
    fun resetClearsVnState() {
        val director = StoryDirector(listOf(scene("a", listOf(say()))))
        director.restore(
            StorySaveState(
                seenScenes = setOf("a"),
                storyFlags = mapOf("trust" to 1),
                affinity = mapOf("SMITH" to 4)
            )
        )

        director.reset()

        assertFalse(director.hasSeen("a"))
        assertEquals(0, director.flag("trust"))
        assertEquals(0, director.affinityOf(StorySpeaker.SMITH))
    }

    @Test
    fun mvpScriptHasUniqueIdsAndAllSixCharacters() {
        val scenes = StoryScenes.all
        assertEquals(scenes.size, scenes.map { it.id }.toSet().size)

        val speakers = scenes.flatMap { scene ->
            scene.beats.flatMap { beat ->
                when (beat) {
                    is StoryBeat.Say -> listOf(beat.speaker)
                    is StoryBeat.Choose -> beat.options.mapNotNull { it.replySpeaker }
                    is StoryBeat.Narrate -> emptyList()
                }
            }
        }.toSet()

        assertTrue(speakers.containsAll(
            listOf(
                StorySpeaker.HERO,
                StorySpeaker.SMITH,
                StorySpeaker.MERA,
                StorySpeaker.SHADOW,
                StorySpeaker.BARNABY,
                StorySpeaker.ARDAN
            )
        ))
        assertEquals("ch1_intro", scenes.first { it.id == "prologue_awakening" }.nextSceneId)
        assertNull(scenes.first { it.id == "ch1_outro" }.nextSceneId)
    }

    @Test
    fun playerPlaceholderUsesHeroName() {
        val previous = HeroGameState.playerName
        try {
            HeroGameState.playerName = "Budi"
            assertEquals("Halo Budi", "Halo {player}".resolveStoryText())
            assertEquals("Tanpa placeholder", "Tanpa placeholder".resolveStoryText())
        } finally {
            HeroGameState.playerName = previous
        }
    }
}
