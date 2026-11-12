package com.Gearworks.game

/**
 * State machine cerita bergaya visual novel.
 *
 * Director hanya mengurus urutan scene, trigger, pilihan, flag, dan affinity.
 * Renderer (StoryOverlayView) cukup mendengarkan callback dan memanggil
 * [advance] / [choose].
 */
class StoryDirector(
    private val scenes: List<StoryScene>
) {
    private val sceneById = scenes.associateBy { it.id }
    private val seen = mutableSetOf<String>()
    private val flags = mutableMapOf<String, Int>()
    private val affinity = mutableMapOf<StorySpeaker, Int>()
    private val queue = ArrayDeque<String>()

    private var activeScene: StoryScene? = null
    private var beatIndex = 0
    private var pendingReply: StoryBeat.Say? = null
    private var attached = false
    private var blocked = false

    /** Dipanggil saat scene mulai; renderer menampilkan overlay. */
    var onSceneStarted: ((StoryScene) -> Unit)? = null

    /** Dipanggil setiap beat baru; renderer menggambar dialog/pilihan. */
    var onBeat: ((StoryBeat) -> Unit)? = null

    /** Dipanggil saat scene selesai; renderer menyembunyikan overlay. */
    var onSceneEnded: ((StoryScene) -> Unit)? = null

    /** Dipanggil saat ada perubahan state yang perlu disimpan. */
    var onStateChanged: (() -> Unit)? = null

    /** Callback opsional untuk bark non-blocking. */
    var onBark: ((StoryBark) -> Unit)? = null

    /** Sink persistence; dipasang oleh GameStory supaya director tetap pure. */
    var onPersist: ((Set<String>, Map<String, Int>, Map<String, Int>) -> Unit)? = null

    val currentScene: StoryScene?
        get() = activeScene

    val currentBeat: StoryBeat?
        get() = pendingReply ?: activeScene?.beats?.getOrNull(beatIndex)

    val isPlaying: Boolean
        get() = activeScene != null

    @Synchronized
    fun attach() {
        attached = true
        drainQueue()
    }

    @Synchronized
    fun detach() {
        attached = false
    }

    /** Block scene saat navigasi/teleport; queue tetap jalan setelah unblock. */
    @Synchronized
    fun setBlocked(value: Boolean) {
        blocked = value
        if (!value) drainQueue()
    }

    @Synchronized
    fun hasSeen(sceneId: String): Boolean = seen.contains(sceneId)

    /** True kalau chapter ini punya scene claim yang belum pernah dimainkan. */
    @Synchronized
    fun hasPendingClaimScene(chapter: Int): Boolean = scenes.any { scene ->
        scene.trigger.type == StoryTriggerType.CHAPTER_CLAIM &&
            scene.trigger.chapter == chapter &&
            !(scene.once && seen.contains(scene.id)) &&
            conditionsPass(scene.conditions)
    }

    @Synchronized
    fun seenScenes(): Set<String> = seen.toSet()

    @Synchronized
    fun flag(key: String): Int = flags[key] ?: 0

    @Synchronized
    fun affinityOf(speaker: StorySpeaker): Int = affinity[speaker] ?: 0

    @Synchronized
    fun restore(state: StorySaveState?) {
        // Restore hanya menyentuh progres cerita; playback yang mungkin masih
        // tertinggal dari activity sebelumnya harus direset supaya scene baru
        // tidak menumpuk di belakang overlay yang sudah mati.
        activeScene = null
        beatIndex = 0
        pendingReply = null
        queue.clear()
        seen.clear()
        seen.addAll(state?.seenScenes.orEmpty())
        flags.clear()
        flags.putAll(state?.storyFlags.orEmpty())
        affinity.clear()
        state?.affinity.orEmpty().forEach { (key, value) ->
            StorySpeaker.entries.firstOrNull { it.name == key }?.let { affinity[it] = value }
        }
    }

    @Synchronized
    fun reset() {
        activeScene = null
        beatIndex = 0
        pendingReply = null
        queue.clear()
        seen.clear()
        flags.clear()
        affinity.clear()
        persist()
    }

    /**
     * Mulai scene manual. Kalau ada scene lain yang aktif, scene ini masuk queue.
     * @return true kalau scene valid dan dijadwalkan/diputar.
     */
    @Synchronized
    fun startScene(sceneId: String, force: Boolean = false): Boolean {
        val scene = sceneById[sceneId] ?: return false
        if (!force && scene.once && seen.contains(scene.id)) return false
        if (!conditionsPass(scene.conditions)) return false
        if (activeScene?.id == scene.id) return false
        if (queue.contains(scene.id)) return false

        if (!attached || blocked || activeScene != null) {
            queue.addLast(scene.id)
            return true
        }
        begin(scene)
        return true
    }

    @Synchronized
    fun advance() {
        val scene = activeScene ?: return
        if (pendingReply != null) {
            // choose() sudah menaikkan beatIndex ke beat setelah pilihan;
            // jangan dinaikkan lagi atau satu beat akan terlewat.
            pendingReply = null
            showCurrentBeat()
            return
        }

        val beat = scene.beats.getOrNull(beatIndex) ?: run {
            finishScene(scene)
            return
        }
        if (beat is StoryBeat.Choose) return // pilihan wajib dipilih

        beatIndex++
        if (beatIndex >= scene.beats.size) {
            finishScene(scene)
        } else {
            showCurrentBeat()
        }
    }

    @Synchronized
    fun choose(index: Int) {
        val scene = activeScene ?: return
        val beat = scene.beats.getOrNull(beatIndex) as? StoryBeat.Choose ?: return
        val choice = beat.options.getOrNull(index) ?: return
        if (!conditionsPass(choice.requires)) return

        applyEffects(choice.effects)
        beatIndex++
        persist()

        if (choice.reply != null && choice.replySpeaker != null) {
            pendingReply = StoryBeat.Say(
                speaker = choice.replySpeaker,
                expression = choice.replyExpression,
                text = choice.reply
            )
            showCurrentBeat()
        } else if (beatIndex >= scene.beats.size) {
            finishScene(scene)
        } else {
            showCurrentBeat()
        }
    }

    /** Lewati dialog sampai pilihan berikutnya atau akhir scene. */
    @Synchronized
    fun skipScene() {
        val scene = activeScene ?: return
        if (!scene.skippable || !seen.contains(scene.id)) return
        pendingReply = null
        while (activeScene?.id == scene.id) {
            val beat = scene.beats.getOrNull(beatIndex)
            if (beat == null) {
                finishScene(scene)
                break
            }
            if (beat is StoryBeat.Choose) {
                showCurrentBeat()
                break
            }
            beatIndex++
        }
    }

    @Synchronized
    fun isChoiceAvailable(choice: StoryChoice): Boolean = conditionsPass(choice.requires)

    @Synchronized
    fun onEvent(event: StoryEvent) {
        enqueueMatching { scene ->
            scene.trigger.type == StoryTriggerType.EVENT && eventMatches(scene.trigger, event)
        }
        drainQueue()
    }

    @Synchronized
    fun onChapterStart(chapter: Int) {
        enqueueMatching { scene ->
            scene.trigger.type == StoryTriggerType.CHAPTER_START && scene.trigger.chapter == chapter
        }
        drainQueue()
    }

    @Synchronized
    fun onChapterClaim(chapter: Int) {
        enqueueMatching { scene ->
            scene.trigger.type == StoryTriggerType.CHAPTER_CLAIM && scene.trigger.chapter == chapter
        }
        drainQueue()
    }

    @Synchronized
    fun onZoneEntered(zone: ActiveZone) {
        enqueueMatching { scene ->
            scene.trigger.type == StoryTriggerType.ZONE_ENTER && scene.trigger.zone == zone
        }
        drainQueue()
    }

    fun onGameStart() {
        enqueueMatching { scene -> scene.trigger.type == StoryTriggerType.GAME_START }
        drainQueue()
    }

    fun bark(speaker: StorySpeaker, expression: String, text: String, durationMs: Long = 3200L) {
        onBark?.invoke(StoryBark(speaker, expression, text, durationMs))
    }

    private fun begin(scene: StoryScene) {
        activeScene = scene
        beatIndex = 0
        pendingReply = null
        onSceneStarted?.invoke(scene)
        showCurrentBeat()
    }

    private fun showCurrentBeat() {
        val scene = activeScene ?: return
        pendingReply?.let { reply ->
            onBeat?.invoke(reply)
            return
        }
        val beat = scene.beats.getOrNull(beatIndex)
        if (beat == null) {
            finishScene(scene)
            return
        }
        onBeat?.invoke(beat)
    }

    private fun finishScene(scene: StoryScene) {
        if (scene.once) seen.add(scene.id)
        activeScene = null
        beatIndex = 0
        pendingReply = null
        persist()
        onSceneEnded?.invoke(scene)

        scene.nextSceneId?.let { next ->
            val nextScene = sceneById[next]
            if (nextScene != null && !(nextScene.once && seen.contains(nextScene.id))) {
                queue.addFirst(next)
            }
        }
        drainQueue()
    }

    private fun drainQueue() {
        if (!attached || blocked || activeScene != null) return
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            val scene = sceneById[id] ?: continue
            if (scene.once && seen.contains(id)) continue
            if (!conditionsPass(scene.conditions)) continue
            begin(scene)
            return
        }
    }

    private fun enqueueMatching(predicate: (StoryScene) -> Boolean) {
        scenes.forEach { scene ->
            if (!predicate(scene)) return@forEach
            if (scene.once && seen.contains(scene.id)) return@forEach
            if (!conditionsPass(scene.conditions)) return@forEach
            if (activeScene?.id == scene.id || queue.contains(scene.id)) return@forEach
            queue.addLast(scene.id)
        }
    }

    private fun eventMatches(trigger: StoryTrigger, event: StoryEvent): Boolean {
        if (trigger.event != event.type) return false
        if (trigger.machineKey != null && trigger.machineKey != event.machineKey) return false
        if (trigger.gearTier != null && trigger.gearTier != event.gearTier) return false
        if (trigger.gearTab != null && trigger.gearTab != event.gearTab) return false
        if (event.amount < trigger.minAmount) return false
        return true
    }

    private fun conditionsPass(conditions: List<StoryCondition>): Boolean =
        conditions.all { (flags[it.flag] ?: 0) >= it.minValue }

    private fun applyEffects(effects: List<StoryEffect>) {
        effects.forEach { effect ->
            when (effect) {
                is StoryEffect.SetFlag -> flags[effect.key] = effect.value
                is StoryEffect.AddAffinity -> {
                    val next = (affinity[effect.speaker] ?: 0) + effect.amount
                    affinity[effect.speaker] = next.coerceIn(0, 100)
                }
            }
        }
    }

    private fun persist() {
        val seenSnapshot = seen.toSet()
        val flagSnapshot = flags.toMap()
        val affinitySnapshot = affinity.mapKeys { it.key.name }
        onPersist?.invoke(seenSnapshot, flagSnapshot, affinitySnapshot)
        onStateChanged?.invoke()
    }
}
