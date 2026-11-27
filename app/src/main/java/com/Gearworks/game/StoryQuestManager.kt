package com.Gearworks.game

/**
 * Tipe event gameplay yang bisa memajukan objective story.
 *
 * Event sengaja berupa data murni supaya logic quest bisa dites tanpa Android.
 */
enum class StoryEventType {
    WOOD_COLLECTED,
    STONE_MINED,
    IRON_ORE_MINED,
    IRON_BAR_PRODUCED,
    MACHINE_UPGRADED,
    GEAR_CRAFTED,
    GEAR_EQUIPPED,
    MONSTER_DEFEATED,
    HERO_LEVEL_REACHED
}

data class StoryEvent(
    val type: StoryEventType,
    val amount: Int = 1,
    val machineKey: String? = null,
    val gearTier: EquipmentTier? = null,
    val gearTab: HeroTab? = null,
    val isBoss: Boolean = false
)

/** Model siap pakai untuk HUD/dialog Gemini. */
data class QuestObjective(
    val id: String,
    val description: String,
    val current: Int,
    val target: Int,
    val isCompleted: Boolean = current >= target
)

/** Model chapter yang dikonsumsi StoryDialog/HUD. */
data class StoryChapter(
    val chapterNumber: Int,
    val title: String,
    val dialogueIntro: List<String>,
    val objectives: List<QuestObjective>,
    val rewardCoins: Int,
    val rewardExp: Int,
    val rewardTitle: String?,
    val isClaimed: Boolean
)

data class StoryReward(
    val coins: Int = 0,
    val exp: Int = 0,
    val ironBars: Int = 0,
    val goldBars: Int = 0,
    val title: String? = null
)

data class StoryClaimResult(
    val success: Boolean,
    val message: String,
    val reward: StoryReward? = null,
    val nextChapter: StoryChapter? = null
)

/** Snapshot persistensi; aman disimpan sebagai JSON di LocalGameStore. */
data class StorySaveState(
    val chapterIndex: Int = 0,
    val objectiveProgress: Map<String, Int> = emptyMap(),
    val claimedChapters: Set<Int> = emptySet(),
    /** Scene VN yang sudah selesai; dipakai untuk once-only + replay. */
    val seenScenes: Set<String> = emptySet(),
    /** Flag pilihan cerita, mis. ch1_confront / mera_named. */
    val storyFlags: Map<String, Int> = emptyMap(),
    /** Affinity per karakter, disimpan sebagai nama enum StorySpeaker. */
    val affinity: Map<String, Int> = emptyMap()
)

/**
 * State dunia nyata yang dipakai untuk menyelaraskan objective absolut saat
 * chapter baru dimulai. Contoh: hero sudah level 5 atau conveyor sudah level 3
 * sebelum chapter terkait aktif.
 */
data class StoryWorldState(
    val machineLevels: Map<String, Int> = emptyMap(),
    val heroLevel: Int = 1,
    val gear: List<EquipmentItem> = emptyList()
)

interface StoryRewardSink {
    fun grant(reward: StoryReward)
}

object NoOpStoryRewardSink : StoryRewardSink {
    override fun grant(reward: StoryReward) = Unit
}

/**
 * Engine story/questline. Hanya mengurus progress, validasi claim, dan transisi
 * chapter. Efek hadiah diserahkan ke [StoryRewardSink] agar bisa dites.
 */
class StoryQuestManager(
    private val rewardSink: StoryRewardSink = NoOpStoryRewardSink,
    private val specs: List<ChapterSpec> = defaultChapters()
) {
    companion object {
        const val CHAPTER_COUNT = 4

        private fun defaultChapters(): List<ChapterSpec> = listOf(
            ChapterSpec(
                number = 1,
                title = "Warisan Sang Pandai Besi",
                intro = listOf(
                    "Kakek Smith: Jadi ini penerus bengkel tempa kuno kita...",
                    "Kakek Smith: Mulailah dari hutan. Kumpulkan kayu, lalu hidupkan Smelter.",
                    "Kakek Smith: Setelah itu, tempa pedang kayu pertamamu. Aku akan menunggu di sini."
                ),
                objectives = listOf(
                    ObjectiveSpec("ch1_wood", "Tebang 25 Kayu di Forest", 25, StoryEventType.WOOD_COLLECTED),
                    ObjectiveSpec("ch1_smelter", "Nyalakan Smelter ke Level 1", 1, StoryEventType.MACHINE_UPGRADED,
                        machineKey = "smelter", absolute = true),
                    ObjectiveSpec("ch1_wooden_sword", "Tempa Wooden Sword", 1, StoryEventType.GEAR_CRAFTED,
                        gearTier = EquipmentTier.WOOD, gearTab = HeroTab.WEAPON)
                ),
                rewardCoins = 75,
                rewardExp = 50,
                rewardTitle = "Apprentice Smith"
            ),
            ChapterSpec(
                number = 2,
                title = "Menggali Reruntuhan Batu & Gua",
                intro = listOf(
                    "Kakek Smith: Hutan saja tidak cukup. Gua tambang menyimpan batu dan bijih besi.",
                    "Kakek Smith: Tempa kapak serta armor batu, lalu kuatkan dirimu sampai Level 5.",
                    "Kakek Smith: Setelah itu, pedagang keliling Barnaby akan menemukan jalan ke bengkel kita."
                ),
                objectives = listOf(
                    ObjectiveSpec("ch2_stone", "Tambang 30 Batu di Mining Zone", 30, StoryEventType.STONE_MINED),
                    ObjectiveSpec("ch2_stone_axe", "Tempa Stone Axe", 1, StoryEventType.GEAR_CRAFTED,
                        gearTier = EquipmentTier.STONE, gearTab = HeroTab.AXE),
                    ObjectiveSpec("ch2_stone_armor", "Tempa Stone Armor", 1, StoryEventType.GEAR_CRAFTED,
                        gearTier = EquipmentTier.STONE, gearTab = HeroTab.ARMOR),
                    ObjectiveSpec("ch2_level", "Capai Hero Level 5", 5, StoryEventType.HERO_LEVEL_REACHED,
                        absolute = true)
                ),
                rewardCoins = 200,
                rewardIronBars = 3
            ),
            ChapterSpec(
                number = 3,
                title = "Revolusi Besi & Otomasi Pabrik",
                intro = listOf(
                    "Kakek Smith: Bengkel kita mulai hidup lagi. Sekarang saatnya otomasi.",
                    "Kakek Smith: Naikkan Conveyor dan Smelter ke Level 3, lalu tambang 20 Iron Ore di gua tambang.",
                    "Kakek Smith: Uji tempaan itu di Monster Zone. Kalahkan lima monster hutan."
                ),
                objectives = listOf(
                    ObjectiveSpec("ch3_conveyor", "Upgrade Conveyor ke Level 3", 3, StoryEventType.MACHINE_UPGRADED,
                        machineKey = "conveyor", absolute = true),
                    ObjectiveSpec("ch3_smelter", "Upgrade Smelter ke Level 3", 3, StoryEventType.MACHINE_UPGRADED,
                        machineKey = "smelter", absolute = true),
                    ObjectiveSpec("ch3_ore", "Tambang 20 Iron Ore di Gua Tambang", 20, StoryEventType.IRON_ORE_MINED),
                    ObjectiveSpec("ch3_monsters", "Kalahkan 5 Monster Hutan", 5, StoryEventType.MONSTER_DEFEATED)
                ),
                rewardCoins = 500,
                rewardGoldBars = 5,
                rewardTitle = "Ironclad Artisan"
            ),
            ChapterSpec(
                number = 4,
                title = "Kilauan Emas Sang Legenda",
                intro = listOf(
                    "Kakek Smith: Api tempaanmu sudah cukup panas untuk mengolah emas.",
                    "Kakek Smith: Naikkan Forge ke Level 6 dan tempa perlengkapan tier emas.",
                    "Kakek Smith: Di dasar reruntuhan, Stone Golem Boss menunggu untuk dikalahkan."
                ),
                objectives = listOf(
                    ObjectiveSpec("ch4_forge", "Upgrade Forge ke Level 6", 6, StoryEventType.MACHINE_UPGRADED,
                        machineKey = "forge", absolute = true),
                    ObjectiveSpec("ch4_gold_gear", "Tempa 1 Perlengkapan Tier Emas", 1, StoryEventType.GEAR_CRAFTED,
                        gearTier = EquipmentTier.GOLD),
                    ObjectiveSpec("ch4_boss", "Kalahkan Stone Golem Boss", 1, StoryEventType.MONSTER_DEFEATED,
                        bossOnly = true)
                ),
                rewardCoins = 1000,
                rewardTitle = "Master of the Forge"
            )
        )
    }

    private var state = StorySaveState()

    /** Callback untuk UI; dipanggil setiap progress/chapter berubah. */
    var onChanged: ((StoryChapter?) -> Unit)? = null

    /** Dipasang layer gameplay supaya objective absolut bisa disinkronkan. */
    var worldStateProvider: (() -> StoryWorldState)? = null

    val snapshot: StorySaveState
        @Synchronized get() = state

    val activeChapter: StoryChapter?
        @Synchronized get() = chapters().getOrNull(state.chapterIndex)

    val readyToClaim: Boolean
        @Synchronized get() = activeChapter?.objectives?.all { it.isCompleted } == true

    val isMerchantUnlocked: Boolean
        @Synchronized get() = state.claimedChapters.contains(2) || state.chapterIndex >= 2

    /** Semua chapter dengan progress saat ini; claimed chapter tampil penuh. */
    @Synchronized
    fun chapters(): List<StoryChapter> = specs.mapIndexed { index, spec ->
        val claimed = state.claimedChapters.contains(spec.number) || index < state.chapterIndex
        StoryChapter(
            chapterNumber = spec.number,
            title = spec.title,
            dialogueIntro = spec.intro,
            objectives = spec.objectives.map { objective ->
                val progress = when {
                    claimed -> objective.target
                    index == state.chapterIndex -> state.objectiveProgress[objective.id] ?: 0
                    else -> 0
                }.coerceIn(0, objective.target)
                QuestObjective(objective.id, objective.description, progress, objective.target)
            },
            rewardCoins = spec.rewardCoins,
            rewardExp = spec.rewardExp,
            rewardTitle = spec.rewardTitle,
            isClaimed = claimed
        )
    }

    /** Proses satu event gameplay. Event lama tidak dihitung ulang setelah chapter selesai. */
    @Synchronized
    fun onEvent(event: StoryEvent) {
        val index = state.chapterIndex
        val spec = specs.getOrNull(index) ?: return
        if (event.amount <= 0) return

        val progress = state.objectiveProgress.toMutableMap()
        var changed = false
        spec.objectives.forEach { objective ->
            if (!matches(objective, event)) return@forEach
            val current = progress[objective.id] ?: 0
            if (current >= objective.target) return@forEach
            val next = when {
                objective.absolute -> maxOf(current, event.amount)
                else -> current + event.amount
            }.coerceAtMost(objective.target)
            if (next != current) {
                progress[objective.id] = next
                changed = true
            }
        }
        if (changed) {
            state = state.copy(objectiveProgress = progress)
            notifyChanged()
        }
    }

    /**
     * Sinkronkan objective absolut dan gear yang sudah dimiliki dengan state
     * dunia saat ini. Dipanggil saat restore, setelah claim, atau manual oleh UI.
     */
    @Synchronized
    fun syncWorldState() {
        if (syncWorldStateLocked()) notifyChanged()
    }

    /** Claim hadiah chapter aktif. Hanya berhasil kalau semua objective selesai. */
    @Synchronized
    fun claimCurrentChapter(): StoryClaimResult {
        val spec = specs.getOrNull(state.chapterIndex)
            ?: return StoryClaimResult(false, "Semua chapter sudah selesai.")

        val chapter = chapters().getOrNull(state.chapterIndex)
        val unfinished = chapter?.objectives?.count { !it.isCompleted } ?: 0
        if (unfinished > 0) {
            return StoryClaimResult(false, "Masih ada $unfinished tujuan chapter yang belum selesai.")
        }

        val reward = StoryReward(
            coins = spec.rewardCoins,
            exp = spec.rewardExp,
            ironBars = spec.rewardIronBars,
            goldBars = spec.rewardGoldBars,
            title = spec.rewardTitle
        )
        val previous = state
        val nextIndex = (state.chapterIndex + 1).coerceAtMost(specs.size)
        state = state.copy(
            chapterIndex = nextIndex,
            claimedChapters = state.claimedChapters + spec.number
        )

        val applied = runCatching { rewardSink.grant(reward) }
        if (applied.isFailure) {
            state = previous
            return StoryClaimResult(
                false,
                "Hadiah gagal diberikan: ${applied.exceptionOrNull()?.message ?: "unknown error"}"
            )
        }

        // Chapter baru bisa langsung terpenuhi oleh progres yang sudah dimiliki.
        syncWorldStateLocked()
        notifyChanged()
        return StoryClaimResult(
            success = true,
            message = "Chapter ${spec.number} selesai! Hadiah diterima.",
            reward = reward,
            nextChapter = activeChapter
        )
    }

    @Synchronized
    fun restore(saved: StorySaveState?) {
        val source = saved ?: StorySaveState()
        val claimed = source.claimedChapters.filter { it in 1..specs.size }.toSet()
        // Jangan sampai chapter yang sudah diklaim bisa di-claim ulang dari save lama/korup.
        val highestClaimed = claimed.maxOrNull() ?: 0
        val chapterIndex = maxOf(
            source.chapterIndex.coerceIn(0, specs.size),
            highestClaimed.coerceAtMost(specs.size)
        )
        val validProgress = mutableMapOf<String, Int>()
        specs.forEach { spec ->
            spec.objectives.forEach { objective ->
                val value = source.objectiveProgress[objective.id] ?: return@forEach
                if (value > 0) {
                    validProgress[objective.id] = value.coerceIn(0, objective.target)
                }
            }
        }
        state = StorySaveState(
            chapterIndex = chapterIndex,
            objectiveProgress = validProgress,
            claimedChapters = claimed,
            seenScenes = source.seenScenes.filter { it.isNotBlank() && it.length <= 80 }.toSet(),
            storyFlags = source.storyFlags
                .filterKeys { it.isNotBlank() && it.length <= 80 }
                .mapValues { it.value.coerceIn(0, 9999) },
            affinity = source.affinity
                .filterKeys { it.isNotBlank() && it.length <= 40 }
                .mapValues { it.value.coerceIn(0, 100) }
        )
        syncWorldStateLocked()
        notifyChanged()
    }

    /**
     * Simpan state VN (scene yang sudah dilihat, flag, affinity) tanpa
     * menyentuh progress objective. Dipanggil StoryDirector.
     */
    @Synchronized
    fun updateVnState(
        seenScenes: Set<String>,
        storyFlags: Map<String, Int>,
        affinity: Map<String, Int>
    ) {
        if (state.seenScenes == seenScenes &&
            state.storyFlags == storyFlags &&
            state.affinity == affinity
        ) return
        state = state.copy(
            seenScenes = seenScenes,
            storyFlags = storyFlags,
            affinity = affinity
        )
    }

    @Synchronized
    fun reset() {
        state = StorySaveState()
        notifyChanged()
    }

    /** @return true kalau ada progress objective yang berubah. */
    private fun syncWorldStateLocked(): Boolean {
        val world = worldStateProvider?.invoke() ?: return false
        val spec = specs.getOrNull(state.chapterIndex) ?: return false
        val progress = state.objectiveProgress.toMutableMap()
        var changed = false

        spec.objectives.forEach { objective ->
            val isGear = objective.event == StoryEventType.GEAR_CRAFTED ||
                objective.event == StoryEventType.GEAR_EQUIPPED
            if (!objective.absolute && !isGear) return@forEach

            val value = when (objective.event) {
                StoryEventType.MACHINE_UPGRADED ->
                    objective.machineKey?.let { world.machineLevels[it] }
                StoryEventType.HERO_LEVEL_REACHED -> world.heroLevel
                StoryEventType.GEAR_CRAFTED, StoryEventType.GEAR_EQUIPPED -> world.gear.count { item ->
                    item.description.startsWith("Crafted in your factory") &&
                        (objective.event != StoryEventType.GEAR_EQUIPPED || item.isEquipped) &&
                        (objective.gearTier == null ||
                            EquipmentTier.of(item.id + item.iconAssetPath) == objective.gearTier) &&
                        (objective.gearTab == null || item.tab == objective.gearTab)
                }
                else -> null
            } ?: return@forEach

            val current = progress[objective.id] ?: 0
            val next = maxOf(current, value).coerceIn(0, objective.target)
            if (next != current) {
                progress[objective.id] = next
                changed = true
            }
        }

        if (changed) state = state.copy(objectiveProgress = progress)
        return changed
    }

    private fun matches(objective: ObjectiveSpec, event: StoryEvent): Boolean {
        if (objective.event != event.type) return false
        if (objective.machineKey != null && objective.machineKey != event.machineKey) return false
        if (objective.gearTier != null && objective.gearTier != event.gearTier) return false
        if (objective.gearTab != null && objective.gearTab != event.gearTab) return false
        if (objective.bossOnly && !event.isBoss) return false
        return true
    }

    private fun notifyChanged() {
        onChanged?.invoke(chapters().getOrNull(state.chapterIndex))
    }
}

data class ObjectiveSpec(
    val id: String,
    val description: String,
    val target: Int,
    val event: StoryEventType,
    val machineKey: String? = null,
    val gearTier: EquipmentTier? = null,
    val gearTab: HeroTab? = null,
    val bossOnly: Boolean = false,
    val absolute: Boolean = false
)

data class ChapterSpec(
    val number: Int,
    val title: String,
    val intro: List<String>,
    val objectives: List<ObjectiveSpec>,
    val rewardCoins: Int = 0,
    val rewardExp: Int = 0,
    val rewardIronBars: Int = 0,
    val rewardGoldBars: Int = 0,
    val rewardTitle: String? = null
)

/** Sink produksi: menerapkan hadiah ke state game nyata. */
object GameStoryRewardSink : StoryRewardSink {
    override fun grant(reward: StoryReward) {
        synchronized(HeroGameState) {
            HeroGameState.coins += reward.coins
            if (reward.ironBars > 0) HeroGameState.barCount += reward.ironBars
            if (reward.goldBars > 0) HeroGameState.goldCount += reward.goldBars
            if (!reward.title.isNullOrBlank()) HeroGameState.playerTitle = reward.title
            if (reward.exp > 0) HeroGameState.gainExperience(reward.exp)
        }
    }
}

/** Facade yang dipakai gameplay dan UI. */
object GameStory {
    val manager = StoryQuestManager(GameStoryRewardSink)

    /** Engine VN; state-nya ikut tersimpan lewat manager.updateVnState(). */
    val director = StoryDirector(StoryScenes.all).also { engine ->
        engine.onPersist = { seen, flags, affinity ->
            manager.updateVnState(seen, flags, affinity)
        }
    }

    fun restore(saved: StorySaveState?) {
        manager.restore(saved)
        director.restore(saved)
    }

    fun resetAll() {
        manager.reset()
        director.reset()
    }

    fun syncWorldState() = manager.syncWorldState()

    private fun dispatch(event: StoryEvent) {
        manager.onEvent(event)
        director.onEvent(event)
    }

    fun onWoodCollected(amount: Int) {
        if (amount > 0) dispatch(StoryEvent(StoryEventType.WOOD_COLLECTED, amount))
    }

    fun onStoneMined(amount: Int) {
        if (amount > 0) dispatch(StoryEvent(StoryEventType.STONE_MINED, amount))
    }

    fun onIronOreMined(amount: Int) {
        if (amount > 0) dispatch(StoryEvent(StoryEventType.IRON_ORE_MINED, amount))
    }

    fun onIronBarProduced(amount: Int) {
        if (amount > 0) dispatch(StoryEvent(StoryEventType.IRON_BAR_PRODUCED, amount))
    }

    fun onMachineUpgraded(machineKey: String, newLevel: Int) {
        if (newLevel > 0) {
            dispatch(StoryEvent(StoryEventType.MACHINE_UPGRADED, newLevel, machineKey = machineKey))
        }
    }

    fun onGearCrafted(item: EquipmentItem) {
        dispatch(
            StoryEvent(
                StoryEventType.GEAR_CRAFTED,
                gearTier = EquipmentTier.of(item.id + item.iconAssetPath),
                gearTab = item.tab
            )
        )
    }

    fun onGearEquipped(item: EquipmentItem) {
        dispatch(
            StoryEvent(
                StoryEventType.GEAR_EQUIPPED,
                gearTier = EquipmentTier.of(item.id + item.iconAssetPath),
                gearTab = item.tab
            )
        )
    }

    fun onMonsterDefeated(level: Int, isBoss: Boolean = false) {
        if (level > 0) {
            dispatch(StoryEvent(StoryEventType.MONSTER_DEFEATED, 1, isBoss = isBoss))
        }
    }

    fun onHeroLevelReached(level: Int) {
        if (level > 0) dispatch(StoryEvent(StoryEventType.HERO_LEVEL_REACHED, level))
    }

    val isMerchantUnlocked: Boolean get() = manager.isMerchantUnlocked
}
