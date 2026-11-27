package com.Gearworks.game

/**
 * Data model untuk story layer bergaya visual novel.
 *
 * Semua class di file ini sengaja bebas Android supaya bisa dites di JVM
 * dan supaya konten cerita tidak tergantung pada renderer.
 */

enum class StorySpeaker(val fallbackName: String) {
    HERO("Hero"),
    SMITH("Kakek Smith"),
    MERA("Mera"),
    BARNABY("Barnaby"),
    ARDAN("Ardan"),
    SHADOW("???"),
    NARRATOR("")
}

enum class StorySide {
    LEFT,
    RIGHT,
    CENTER,
    AUTO
}

sealed interface StoryBeat {
    data class Say(
        val speaker: StorySpeaker,
        val expression: String = "neutral",
        val text: String,
        val side: StorySide = StorySide.AUTO
    ) : StoryBeat

    data class Narrate(
        val text: String
    ) : StoryBeat

    data class Choose(
        val prompt: String,
        val options: List<StoryChoice>
    ) : StoryBeat
}

data class StoryChoice(
    val text: String,
    val effects: List<StoryEffect> = emptyList(),
    val replySpeaker: StorySpeaker? = null,
    val replyExpression: String = "neutral",
    val reply: String? = null,
    val requires: List<StoryCondition> = emptyList()
)

sealed interface StoryEffect {
    data class SetFlag(val key: String, val value: Int = 1) : StoryEffect
    data class AddAffinity(val speaker: StorySpeaker, val amount: Int) : StoryEffect
}

data class StoryCondition(
    val flag: String,
    val minValue: Int = 1
)

enum class StoryTriggerType {
    MANUAL,
    GAME_START,
    CHAPTER_START,
    CHAPTER_CLAIM,
    ZONE_ENTER,
    EVENT
}

data class StoryTrigger(
    val type: StoryTriggerType = StoryTriggerType.MANUAL,
    val chapter: Int = 0,
    val zone: ActiveZone? = null,
    val event: StoryEventType? = null,
    val machineKey: String? = null,
    val gearTier: EquipmentTier? = null,
    val gearTab: HeroTab? = null,
    val minAmount: Int = 1
)

data class StoryScene(
    val id: String,
    val chapter: Int,
    val title: String,
    val background: String,
    val beats: List<StoryBeat>,
    val trigger: StoryTrigger = StoryTrigger(),
    val conditions: List<StoryCondition> = emptyList(),
    val once: Boolean = true,
    val skippable: Boolean = true,
    /** Scene linear yang otomatis diputar setelah scene ini selesai. */
    val nextSceneId: String? = null
)

/** Dialog pendek non-blocking yang muncul saat gameplay. */
data class StoryBark(
    val speaker: StorySpeaker,
    val expression: String = "neutral",
    val text: String,
    val durationMs: Long = 3200L
)

/** Ganti placeholder nama pemain di naskah. */
fun String.resolveStoryText(): String {
    if (!contains("{player}")) return this
    val name = HeroGameState.playerName.takeIf { it.isNotBlank() } ?: "Hero"
    return replace("{player}", name)
}

fun StorySpeaker.displayName(): String = when (this) {
    StorySpeaker.HERO -> HeroGameState.playerName.takeIf { it.isNotBlank() } ?: fallbackName
    StorySpeaker.SHADOW -> "???"
    StorySpeaker.NARRATOR -> ""
    else -> fallbackName
}
