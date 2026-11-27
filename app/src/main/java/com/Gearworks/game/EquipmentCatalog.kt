package com.Gearworks.game

enum class EquipmentTier(
    val suffix: String,
    val power: Int,
    val swingDuration: Float = 0.90f,
    val miningSwingDuration: Float = 0.75f,
    val crystalMiningSwingDuration: Float = 1.05f
) {
    WOOD("KAYU", 1, 0.90f, 0.75f, 1.25f),
    STONE("BATU", 2, 0.75f, 0.62f, 0.90f),
    IRON("IRON", 3, 0.60f, 0.50f, 0.75f),
    GOLD("GOLD", 4, 0.50f, 0.40f, 0.60f);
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
    fun animationDirectories(role: String, tier: EquipmentTier, armored: Boolean = false, preferred: String? = null): List<String> {
        val prefix = if (armored && role == "PEDANG") "ARMOR KAYU + PEDANG" else role
        val suffixes = if (tier == EquipmentTier.IRON) (if (preferred == "BESI") listOf("BESI", "IRON") else listOf("IRON", "BESI")) else listOf(tier.suffix)
        if (armored && role in listOf("KAPAK", "PICKAXE")) {
            val armoredRole = if (role == "KAPAK") "AXE" else "PICKAXE"
            return suffixes.map { "VERSI ANIMASI $armoredRole $it + ARMOR KAYU" } +
                "VERSI ANIMASI $armoredRole KAYU + ARMOR KAYU"
        }
        return suffixes.map { "VERSI ANIMASI $prefix $it" } + "VERSI ANIMASI $prefix KAYU"
    }

    fun appearanceKey(item: EquipmentItem?, armor: EquipmentItem?): String =
        "${item?.id}:${item?.iconAssetPath}:${armor?.id}:${armor?.iconAssetPath}"

    fun characterDirectories(role: String, item: EquipmentItem?, armor: EquipmentItem?): List<String> {
        val sources = if (item == null) listOf(if (armor == null) "VERSI KOSONGAN" else "VERSI ARMOR KAYU")
            else animationDirectories(role, EquipmentTier.of(item.id), armor != null,
                if ("besi" in item.iconAssetPath.lowercase()) "BESI" else null)
        return if (armor == null) sources else sources.map {
            "EQUIPPED/ARMOR_${EquipmentTier.of(armor.id + armor.iconAssetPath).name}/$it"
        }
    }

    fun craftedBonus(assetPath: String, upgradeLevel: Int): Int = EquipmentTier.of(assetPath).power * 5 + (upgradeLevel - 1).coerceAtLeast(0) * 2

    fun statDescription(assetPath: String, upgradeLevel: Int): String {
        val bonus = craftedBonus(assetPath, upgradeLevel)
        val path = assetPath.lowercase()
        return when {
            "armor" in path -> "DEF +$bonus"
            "pickaxe" in path -> "MINING POWER +$bonus"
            "kapak" in path -> "CHOP POWER +$bonus"
            else -> "ATK +$bonus"
        }
    }

    fun statDescription(item: EquipmentItem): String {
        val bonus = if (item.statBonus > 0 || item.tab in listOf(HeroTab.WEAPON, HeroTab.ARMOR)) item.statBonus
            else craftedBonus(item.iconAssetPath, 1)
        return when (item.tab) {
            HeroTab.WEAPON -> "ATK +$bonus"
            HeroTab.ARMOR -> "DEF +$bonus"
            HeroTab.AXE -> "CHOP POWER +$bonus"
            HeroTab.PICKAXE -> "MINING POWER +$bonus"
        }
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
            craftedBonus(assetPath, upgradeLevel),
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
