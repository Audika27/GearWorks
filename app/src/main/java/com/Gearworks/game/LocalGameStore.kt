package com.Gearworks.game

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local save only. Online/database ownership can replace this boundary later. */
class LocalGameStore(context: Context, preferencesName: String = "gearworks_local_progress") {
    val factoryProgress = FactoryProgress()
    var forestProgress: ForestProgress? = null
    var visibleZone: ActiveZone = ActiveZone.FOREST
    var storyState: StorySaveState? = null
    var merchantState: MerchantSaveState? = null
    var hasSeenPrologue: Boolean
        get() = preferences.getBoolean("has_seen_prologue", false)
        set(value) = preferences.edit().putBoolean("has_seen_prologue", value).apply()
    private val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)

    fun restore(now: Long): AfkLedger {
        runCatching {
            preferences.getString("factory_progress", null)?.let { raw ->
                val saved = JSONObject(raw)
                factoryProgress.restore(FactoryProgress.MACHINE_KEYS.associateWith { saved.optInt(it, 0) })
            }
        }
        val raw = preferences.getString("snapshot", null) ?: return AfkLedger(settledAt = now).also { HeroGameState.afkFocus = it.mode }
        return try {
            val data = JSONObject(raw)
            visibleZone = runCatching { ActiveZone.valueOf(data.optString("zone", "FOREST")) }.getOrDefault(ActiveZone.FOREST)
            storyState = runCatching { data.optJSONObject("story")?.let { decodeStory(it) } }.getOrNull()
            merchantState = runCatching { data.optJSONObject("merchant")?.let { decodeMerchant(it) } }.getOrNull()
            hasSeenPrologue = data.optBoolean("prologue", hasSeenPrologue)
            val factory = data.optJSONObject("factory")
            if (factory != null) factoryProgress.restore(FactoryProgress.MACHINE_KEYS.associateWith { key ->
                factory.optInt(key, factoryProgress.snapshot().getValue(key))
            })
            forestProgress = data.optJSONObject("forest")?.let { runCatching { decodeForest(it) }.getOrNull() }
            val stats = data.getJSONObject("stats")
            HeroGameState.level = stats.getInt("level")
            HeroGameState.currentExp = stats.getInt("exp")
            HeroGameState.maxExp = stats.getInt("maxExp").coerceAtLeast(1)
            HeroGameState.hp = stats.getInt("hp")
            HeroGameState.maxHp = stats.getInt("maxHp")
            HeroGameState.baseAtk = stats.getInt("atk")
            HeroGameState.baseDef = stats.getInt("def")
            HeroGameState.coins = stats.getInt("coins")
            HeroGameState.woodCount = stats.getInt("wood")
            HeroGameState.oreCount = stats.getInt("ore")
            HeroGameState.stoneCount = stats.getInt("stone")
            HeroGameState.barCount = stats.getInt("bar")
            HeroGameState.goldCount = stats.getInt("gold")
            HeroGameState.crystalCount = stats.optInt("crystal", 0)
            HeroGameState.playerTitle = stats.optString("title", "")
            data.optString("playerName", "").takeIf { it.isNotBlank() }?.let {
                HeroGameState.playerName = it
            }
            HeroGameState.autoSellWeakGear = data.optBoolean("autoSell", false)
            HeroGameState.crystalCliffUnlocked = data.optBoolean("crystalCliffUnlocked", false)
            HeroGameState.stoneGolemUnlocked = data.optBoolean("stoneGolemUnlocked", false)
            for (tab in HeroTab.values()) {
                val saved = data.getJSONObject("equipment").getJSONArray(tab.name)
                val inventory = EquipmentCatalog.inventory(tab)
                inventory.clear()
                for (i in 0 until saved.length()) {
                    val item = saved.getJSONObject(i)
                    inventory.add(EquipmentItem(item.getString("id"), item.getString("name"), item.getInt("bonus"),
                        item.getString("description"), item.getString("asset"), item.getInt("price"), tab, item.optBoolean("equipped")))
                }
                val equipped = inventory.firstOrNull { it.isEquipped }
                when (tab) {
                    HeroTab.WEAPON -> HeroGameState.equippedWeapon = equipped
                    HeroTab.ARMOR -> HeroGameState.equippedArmor = equipped
                    HeroTab.AXE -> HeroGameState.equippedAxe = equipped
                    HeroTab.PICKAXE -> HeroGameState.equippedPickaxe = equipped
                }
            }
            // A closed app cannot finish the death animation; resume at the safe destination.
            if (HeroGameState.hp <= 0) {
                visibleZone = ActiveZone.FOREST
                HeroGameState.hp = HeroGameState.maxHp
            }
            val job = data.getJSONObject("afk")
            AfkLedger(AfkFocus.valueOf(job.getString("mode")), AfkSite.valueOf(job.getString("site")),
                job.getLong("settledAt"), job.optLong("carry", 0), job.optLong("interval", 15000)).also {
                HeroGameState.afkFocus = it.mode
                it.settle(now).apply()
            }
        } catch (_: Exception) {
            // Leave a malformed save intact for recovery; start a fresh job without retroactive rewards.
            AfkLedger(settledAt = now).also { HeroGameState.afkFocus = it.mode }
        }
    }

    fun save(ledger: AfkLedger, durable: Boolean = false) = synchronized(HeroGameState) {
        val stats = JSONObject()
        val numbers = mapOf("level" to HeroGameState.level, "exp" to HeroGameState.currentExp, "maxExp" to HeroGameState.maxExp,
            "hp" to HeroGameState.hp, "maxHp" to HeroGameState.maxHp, "atk" to HeroGameState.baseAtk, "def" to HeroGameState.baseDef,
            "coins" to HeroGameState.coins, "wood" to HeroGameState.woodCount, "ore" to HeroGameState.oreCount,
            "stone" to HeroGameState.stoneCount, "bar" to HeroGameState.barCount, "gold" to HeroGameState.goldCount, "crystal" to HeroGameState.crystalCount)
        numbers.forEach { (key, value) -> stats.put(key, value) }
        stats.put("title", HeroGameState.playerTitle)
        val equipment = JSONObject()
        for (tab in HeroTab.values()) {
            val items = JSONArray()
            // Taruh item yang sedang di-equip di urutan pertama agar trigger DB membaca item aktif
            EquipmentCatalog.inventory(tab).toList().sortedByDescending { it.isEquipped }.forEach { item ->
                items.put(JSONObject().put("id", item.id).put("name", item.name).put("bonus", item.statBonus)
                    .put("description", item.description).put("asset", item.iconAssetPath).put("price", item.price).put("equipped", item.isEquipped))
            }
            equipment.put(tab.name, items)
        }
        val job = JSONObject().put("mode", ledger.mode.name).put("site", ledger.site.name).put("settledAt", ledger.settledAt)
            .put("carry", ledger.carryMillis).put("interval", ledger.intervalMillis)
        val factory = JSONObject()
        factoryProgress.snapshot().forEach { (key, level) -> factory.put(key, level) }
        val data = JSONObject().put("version", 3).put("stats", stats).put("equipment", equipment).put("afk", job)
            .put("autoSell", HeroGameState.autoSellWeakGear)
            .put("crystalCliffUnlocked", HeroGameState.crystalCliffUnlocked)
            .put("stoneGolemUnlocked", HeroGameState.stoneGolemUnlocked)
            .put("zone", visibleZone.name).put("factory", factory)
        storyState?.let { data.put("story", encodeStory(it)) }
        merchantState?.let { data.put("merchant", encodeMerchant(it)) }
        data.put("prologue", hasSeenPrologue)
        data.put("playerName", HeroGameState.playerName)
        forestProgress?.let { data.put("forest", encodeForest(it)) }
        val editor = preferences.edit().putString("snapshot", data.toString())
            .putString("factory_progress", factory.toString())
        if (durable) editor.commit() else editor.apply()
        Unit
    }
    /** Validate a cloud backup fully before changing any local state. */
    fun validateCloudSnapshot(raw: String) {
        require(raw.toByteArray(Charsets.UTF_8).size <= 262144) { "Save terlalu besar" }
        val data = JSONObject(raw)
        require(data.getInt("version") in 1..3) { "Versi save belum didukung" }
        ActiveZone.valueOf(data.optString("zone", "FOREST"))
        val stats = data.getJSONObject("stats")
        listOf("level", "exp", "maxExp", "hp", "maxHp", "atk", "def", "coins", "wood", "ore", "stone", "bar", "gold")
            .forEach { require(stats.getInt(it) >= 0) { "Data $it tidak valid" } }
        require(stats.getInt("level") >= 1 && stats.getInt("maxExp") > 0 && stats.getInt("maxHp") > 0)
        require(stats.getInt("hp") <= stats.getInt("maxHp"))
        require(stats.optString("title", "").length <= 80)
        val equipment = data.getJSONObject("equipment")
        HeroTab.values().forEach { tab ->
            val items = equipment.getJSONArray(tab.name)
            require(items.length() <= 1000)
            var equipped = 0
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                listOf("id", "name", "description", "asset").forEach { require(item.getString(it).length <= 2048) }
                item.getInt("bonus"); item.getInt("price")
                if (item.optBoolean("equipped")) equipped++
            }
            require(equipped <= 1)
        }
        data.optJSONObject("factory")?.let { factory ->
            FactoryProgress.MACHINE_KEYS.forEach { require(factory.optInt(it, 0) in 0..FactoryProgress.MAX_LEVEL) }
        }
        data.optJSONObject("story")?.let { validateStory(it) }
        data.optJSONObject("merchant")?.let { validateMerchant(it) }
        val job = data.getJSONObject("afk")
        AfkFocus.valueOf(job.getString("mode")); AfkSite.valueOf(job.getString("site"))
        require(job.getLong("settledAt") >= 0 && job.optLong("carry", 0) >= 0 && job.optLong("interval", 15000) >= 1000)
        data.optJSONObject("forest")?.let { forest ->
            val snapshot = decodeForest(forest)
            val tempWorld = ForestWorld()
            snapshot.restore(tempWorld, HeroController(tempWorld))
        }
    }

    var lastCloudRevision: Long
        get() = preferences.getLong("cloud_revision", 0L)
        set(value) {
            preferences.edit().putLong("cloud_revision", value).apply()
        }

    fun exportCloudSnapshot(): String = preferences.getString("snapshot", null) ?: error("Belum ada save lokal")

    fun hasRestoreBackup(): Boolean = preferences.contains("before_cloud_restore")

    fun restorePreviousLocalBackup() {
        val previous = preferences.getString("before_cloud_restore", null) ?: error("Tidak ada cadangan perangkat")
        // Swap current and previous so recovery itself can also be undone.
        importCloudSnapshot(previous)
    }

    /** Caller stops normal checkpointing and restarts the game immediately after success. */
    fun importCloudSnapshot(raw: String) {
        validateCloudSnapshot(raw)
        val old = preferences.getString("snapshot", null)
        val data = JSONObject(raw)
        val edit = preferences.edit().putString("snapshot", raw)
        if (old != null) edit.putString("before_cloud_restore", old)
        val factory = data.optJSONObject("factory")
        if (factory == null) edit.remove("factory_progress") else edit.putString("factory_progress", factory.toString())
        check(edit.commit()) { "Tidak bisa menyimpan data ke perangkat" }
    }

    private fun encodeStory(saved: StorySaveState): JSONObject {
        val progress = JSONObject()
        saved.objectiveProgress.forEach { (key, value) -> progress.put(key, value) }
        val claimed = JSONArray()
        saved.claimedChapters.sorted().forEach { claimed.put(it) }
        val seen = JSONArray()
        saved.seenScenes.sorted().forEach { seen.put(it) }
        val flags = JSONObject()
        saved.storyFlags.forEach { (key, value) -> flags.put(key, value) }
        val affinity = JSONObject()
        saved.affinity.forEach { (key, value) -> affinity.put(key, value) }
        return JSONObject()
            .put("chapterIndex", saved.chapterIndex)
            .put("progress", progress)
            .put("claimed", claimed)
            .put("seenScenes", seen)
            .put("flags", flags)
            .put("affinity", affinity)
    }

    private fun decodeStory(data: JSONObject): StorySaveState {
        val progress = mutableMapOf<String, Int>()
        data.optJSONObject("progress")?.let { saved ->
            val keys = saved.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                progress[key] = saved.optInt(key, 0)
            }
        }
        val claimed = mutableSetOf<Int>()
        data.optJSONArray("claimed")?.let { saved ->
            for (index in 0 until saved.length()) claimed.add(saved.optInt(index))
        }
        val seen = mutableSetOf<String>()
        data.optJSONArray("seenScenes")?.let { saved ->
            for (index in 0 until saved.length()) {
                saved.optString(index, "").takeIf { it.isNotBlank() }?.let { seen.add(it) }
            }
        }
        val flags = mutableMapOf<String, Int>()
        data.optJSONObject("flags")?.let { saved ->
            val keys = saved.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                flags[key] = saved.optInt(key, 0)
            }
        }
        val affinity = mutableMapOf<String, Int>()
        data.optJSONObject("affinity")?.let { saved ->
            val keys = saved.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                affinity[key] = saved.optInt(key, 0)
            }
        }
        return StorySaveState(
            chapterIndex = data.optInt("chapterIndex", 0),
            objectiveProgress = progress,
            claimedChapters = claimed,
            seenScenes = seen,
            storyFlags = flags,
            affinity = affinity
        )
    }

    private fun validateStory(data: JSONObject) {
        require(data.optInt("chapterIndex", 0) in 0..StoryQuestManager.CHAPTER_COUNT)
        data.optJSONObject("progress")?.let { progress ->
            val keys = progress.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                require(key.length <= 80)
                require(progress.optInt(key, 0) >= 0)
            }
        }
        data.optJSONArray("claimed")?.let { claimed ->
            require(claimed.length() <= StoryQuestManager.CHAPTER_COUNT)
            for (index in 0 until claimed.length()) {
                require(claimed.optInt(index) in 1..StoryQuestManager.CHAPTER_COUNT)
            }
        }
        data.optJSONArray("seenScenes")?.let { seen ->
            require(seen.length() <= 500)
            for (index in 0 until seen.length()) {
                val id = seen.optString(index, "")
                require(id.length in 1..80)
            }
        }
        data.optJSONObject("flags")?.let { flags ->
            require(flags.length() <= 200)
            val keys = flags.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                require(key.length in 1..80)
                require(flags.optInt(key, 0) in 0..9999)
            }
        }
        data.optJSONObject("affinity")?.let { affinity ->
            require(affinity.length() <= 20)
            val keys = affinity.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                require(key.length in 1..40)
                require(affinity.optInt(key, 0) in 0..100)
            }
        }
    }

    private fun encodeMerchant(saved: MerchantSaveState): JSONObject =
        JSONObject().put("lastDailyDealEpochDay", saved.lastDailyDealEpochDay)

    private fun decodeMerchant(data: JSONObject): MerchantSaveState =
        MerchantSaveState(data.optLong("lastDailyDealEpochDay", -1L))

    private fun validateMerchant(data: JSONObject) {
        require(data.optLong("lastDailyDealEpochDay", -1L) >= -1L)
    }

    private fun encodeForest(saved: ForestProgress): JSONObject {
        val trees = JSONArray()
        saved.trees.forEach { tree -> trees.put(JSONObject().put("col", tree.col).put("row", tree.row)
            .put("type", tree.type.name).put("hp", tree.hp).put("growth", tree.growth)
            .put("speed", tree.growthSpeed).put("regrow", tree.regrow).put("falling", tree.falling)
            .put("fall", tree.fallProgress).put("direction", tree.fallDirection)) }
        val brain = JSONObject().put("target", saved.brain.target).put("path", JSONArray(saved.brain.path))
            .put("swing", saved.brain.swing).put("retry", saved.brain.retry).put("hit", saved.brain.hit).put("felled", saved.brain.felled)
        return JSONObject().put("x", saved.x).put("y", saved.y).put("state", saved.state.name)
            .put("facing", saved.facing).put("time", saved.animTime).put("trees", trees).put("brain", brain)
    }

    private fun decodeForest(data: JSONObject): ForestProgress {
        val trees = data.getJSONArray("trees")
        val brain = data.getJSONObject("brain")
        val path = brain.getJSONArray("path")
        return ForestProgress(data.getDouble("x").toFloat(), data.getDouble("y").toFloat(), HeroState.valueOf(data.getString("state")),
            data.getBoolean("facing"), data.getDouble("time").toFloat(), (0 until trees.length()).map { index ->
                val tree = trees.getJSONObject(index)
                TreeProgress(tree.getInt("col"), tree.getInt("row"), TreeType.valueOf(tree.getString("type")), tree.getInt("hp"),
                    tree.getDouble("growth").toFloat(), tree.getDouble("speed").toFloat(), tree.getDouble("regrow").toFloat(),
                    tree.getBoolean("falling"), tree.getDouble("fall").toFloat(), tree.getDouble("direction").toFloat())
            }, LumberjackProgress(brain.getInt("target"), (0 until path.length()).map { path.getInt(it) },
                brain.getDouble("swing").toFloat(), brain.getDouble("retry").toFloat(), brain.getBoolean("hit"), brain.getBoolean("felled")))
    }

}
