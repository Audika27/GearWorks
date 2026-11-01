package com.Gearworks.game

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local save only. Online/database ownership can replace this boundary later. */
class LocalGameStore(context: Context) {
    val factoryProgress = FactoryProgress()
    var visibleZone: ActiveZone = ActiveZone.FOREST
    private val preferences = context.getSharedPreferences("gearworks_local_progress", Context.MODE_PRIVATE)

    fun restore(now: Long): AfkLedger {
        val raw = preferences.getString("snapshot", null) ?: return AfkLedger(settledAt = now).also { HeroGameState.afkFocus = it.mode }
        return try {
            val data = JSONObject(raw)
            visibleZone = runCatching { ActiveZone.valueOf(data.optString("zone", "FOREST")) }.getOrDefault(ActiveZone.FOREST)
            val factory = data.optJSONObject("factory")
            factoryProgress.restore(FactoryProgress.MACHINE_KEYS.associateWith { factory?.optInt(it, 0) ?: 0 })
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
            HeroGameState.autoSellWeakGear = data.optBoolean("autoSell", false)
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
            "stone" to HeroGameState.stoneCount, "bar" to HeroGameState.barCount, "gold" to HeroGameState.goldCount)
        numbers.forEach { (key, value) -> stats.put(key, value) }
        val equipment = JSONObject()
        for (tab in HeroTab.values()) {
            val items = JSONArray()
            EquipmentCatalog.inventory(tab).toList().forEach { item ->
                items.put(JSONObject().put("id", item.id).put("name", item.name).put("bonus", item.statBonus)
                    .put("description", item.description).put("asset", item.iconAssetPath).put("price", item.price).put("equipped", item.isEquipped))
            }
            equipment.put(tab.name, items)
        }
        val job = JSONObject().put("mode", ledger.mode.name).put("site", ledger.site.name).put("settledAt", ledger.settledAt)
            .put("carry", ledger.carryMillis).put("interval", ledger.intervalMillis)
        val factory = JSONObject()
        factoryProgress.snapshot().forEach { (key, level) -> factory.put(key, level) }
        val data = JSONObject().put("version", 2).put("stats", stats).put("equipment", equipment).put("afk", job)
            .put("autoSell", HeroGameState.autoSellWeakGear).put("zone", visibleZone.name).put("factory", factory)
        val editor = preferences.edit().putString("snapshot", data.toString())
        if (durable) editor.commit() else editor.apply()
        Unit
    }
}
