package com.Gearworks.game

enum class EquipmentTier(val suffix: String, val power: Int) {
    WOOD("KAYU", 1), STONE("BATU", 2), IRON("IRON", 3), GOLD("GOLD", 4);
    companion object {
        fun of(id: String?): EquipmentTier {
            val value = id.orEmpty().lowercase()
            return when {
                "gold" in value || "emas" in value -> GOLD
                "iron" in value || "besi" in value || "silver" in value -> IRON
                "stone" in value || "batu" in value -> STONE
                else -> WOOD
            }
        }
    }
}

object EquipmentCatalog {
    fun animationDirectories(role: String, tier: EquipmentTier, armored: Boolean = false): List<String> {
        val prefix = if (armored && role == "PEDANG") "ARMOR KAYU + PEDANG" else role
        val suffixes = if (tier == EquipmentTier.IRON) listOf("IRON", "BESI") else listOf(tier.suffix)
        return suffixes.map { "VERSI ANIMASI $prefix $it" } + "VERSI ANIMASI $prefix KAYU"
    }

    fun grantCrafted(assetPath: String, upgradeLevel: Int): EquipmentItem? {
        val path = assetPath.lowercase()
        val tab = when {
            "pickaxe" in path -> HeroTab.PICKAXE
            "kapak" in path -> HeroTab.AXE
            "pedang" in path -> HeroTab.WEAPON
            "armor" in path -> HeroTab.ARMOR
            else -> return null
        }
        val tier = EquipmentTier.of(path)
        val label = when (tab) { HeroTab.WEAPON -> "Sword"; HeroTab.ARMOR -> "Armor"; HeroTab.AXE -> "Axe"; HeroTab.PICKAXE -> "Pickaxe" }
        val item = EquipmentItem("${tab.name.lowercase()}_${tier.name.lowercase()}_${System.nanoTime()}",
            "${tier.name.lowercase().replaceFirstChar { it.uppercase() }} $label",
            tier.power * 5 + (upgradeLevel - 1).coerceAtLeast(0) * 2,
            "Crafted in your factory. Level $upgradeLevel.", assetPath, tier.power * 15, tab)
        inventory(tab).add(item)
        return item
    }

    fun inventory(tab: HeroTab): MutableList<EquipmentItem> = when (tab) {
        HeroTab.WEAPON -> HeroGameState.weaponInventory
        HeroTab.ARMOR -> HeroGameState.armorInventory
        HeroTab.AXE -> HeroGameState.axeInventory
        HeroTab.PICKAXE -> HeroGameState.pickaxeInventory
    }
}
