package com.Gearworks.game

enum class HeroTab {
    WEAPON,
    ARMOR,
    AXE,
    PICKAXE
}

data class EquipmentItem(
    val id: String,
    val name: String,
    val statBonus: Int, // ATK bonus for weapons, DEF bonus for armor
    val description: String,
    val iconAssetPath: String,
    val price: Int = 25,
    val tab: HeroTab = HeroTab.WEAPON,
    var isEquipped: Boolean = false
)

object HeroGameState {
    // =========================================================================
    // LEVELING & EXP SYSTEM (LOGIKA NAIK LEVEL)
    // =========================================================================
    var level: Int = 1
    var currentExp: Int = 0
    var maxExp: Int = 100
    var hp: Int = 100
    var maxHp: Int = 100
    var baseAtk: Int = 5
    var baseDef: Int = 2
    var coins: Int = 50
    var autoSellWeakGear: Boolean = false

    // Callback listeners untuk integrasi UI (toast, animasi naik level, efek partikel)
    var onLevelUp: ((newLevel: Int, hpGain: Int, atkGain: Int, defGain: Int) -> Unit)? = null
    var onExpGained: ((expAmount: Int, currentExp: Int, maxExp: Int) -> Unit)? = null

    /**
     * Hitung EXP yang dibutuhkan untuk naik ke level berikutnya.
     * Silakan modifikasi formula ini untuk mengatur tingkat kesulitan grinding!
     * Contoh: Level 1 -> 100 EXP, Level 2 -> 160 EXP (+60), Level 3 -> 240 EXP (+80)
     */
    fun calculateExpRequirement(lvl: Int): Int {
        return 100 + (lvl - 1) * 60
    }

    /**
     * Menambahkan EXP (dipanggil saat mengalahkan monster di Zona Monster).
     * Jika currentExp mencapai atau melewati maxExp, otomatis naik level!
     * @return true jika terjadi level up
     */
    fun addExp(amount: Int): Boolean {
        if (amount <= 0) return false
        currentExp += amount
        onExpGained?.invoke(amount, currentExp, maxExp)

        var didLevelUp = false
        while (currentExp >= maxExp) {
            currentExp -= maxExp
            levelUp()
            didLevelUp = true
        }
        return didLevelUp
    }

    /**
     * Eksekusi naik 1 level dan upgrade stat Hero:
     * - Level bertambah 1
     * - Max HP bertambah (+20) dan HP dipulihkan penuh (Full Heal)
     * - Base ATK bertambah (+2)
     * - Base DEF bertambah (+1)
     * - Max EXP diperbarui untuk level selanjutnya
     */
    fun levelUp() {
        level++
        val hpGain = 20
        val atkGain = 2
        val defGain = 1

        maxHp += hpGain
        hp = maxHp // Full heal saat naik level!
        baseAtk += atkGain
        baseDef += defGain
        maxExp = calculateExpRequirement(level)

        onLevelUp?.invoke(level, hpGain, atkGain, defGain)
    }

    /**
     * Cek apakah EXP Hero sudah memenuhi syarat untuk naik level
     */
    val canLevelUp: Boolean
        get() = currentExp >= maxExp

    var selectedTab: HeroTab = HeroTab.WEAPON

    // Equipped gear references
    var equippedWeapon: EquipmentItem? = null
    var equippedArmor: EquipmentItem? = null
    var equippedAxe: EquipmentItem? = null
    var equippedPickaxe: EquipmentItem? = null

    // Inventories
    val weaponInventory = mutableListOf<EquipmentItem>()
    val armorInventory = mutableListOf<EquipmentItem>()
    val axeInventory = mutableListOf<EquipmentItem>()
    val pickaxeInventory = mutableListOf<EquipmentItem>()

    init {
        resetToDefault()
    }

    fun resetToDefault() {
        level = 1
        currentExp = 0
        maxExp = calculateExpRequirement(1)
        hp = 100
        maxHp = 100
        baseAtk = 5
        baseDef = 2
        coins = 50
        autoSellWeakGear = false
        selectedTab = HeroTab.WEAPON

        // 1. Weapon Inventory (Provides +ATK effect)
        weaponInventory.clear()

        val ironSword = EquipmentItem(
            id = "iron_sword",
            name = "Iron Sword",
            statBonus = 5,
            description = "A perfectly crafted sword. The enemy must be in pain",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/pedang besi.png",
            price = 25,
            tab = HeroTab.WEAPON,
            isEquipped = false
        )

        val woodenSword = EquipmentItem(
            id = "wooden_sword",
            name = "Wooden Sword",
            statBonus = 2,
            description = "A sturdy wooden training sword for beginner combat.",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/pedang kayu.png",
            price = 10,
            tab = HeroTab.WEAPON,
            isEquipped = false
        )

        weaponInventory.add(ironSword)
        weaponInventory.add(woodenSword)
        equippedWeapon = null

        // 2. Armor Inventory (Provides +DEF effect)
        armorInventory.clear()

        val woodenArmor = EquipmentItem(
            id = "armor_kayu",
            name = "Wooden Armor",
            statBonus = 3, // DEF +3
            description = "Basic body armor crafted from sturdy forest bark. Increases DEF.",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/ARMOR/ARMOR BADAN KAYU.png",
            price = 20,
            tab = HeroTab.ARMOR,
            isEquipped = false
        )

        armorInventory.add(woodenArmor)
        equippedArmor = null // Initially unequipped so player can test equip

        // 3. Axe Inventory (Woodcutting tool, no +ATK)
        axeInventory.clear()

        val woodenAxe = EquipmentItem(
            id = "axe_kayu",
            name = "Wooden Axe",
            statBonus = 0,
            description = "Starter wooden axe designed specifically for chopping forest timber.",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/kapak kayu.png",
            price = 15,
            tab = HeroTab.AXE,
            isEquipped = true
        )

        val stoneAxe = EquipmentItem(
            id = "axe_batu",
            name = "Stone Axe",
            statBonus = 0,
            description = "Sturdy stone axe for higher woodcutting efficiency.",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/kapak batu.png",
            price = 30,
            tab = HeroTab.AXE,
            isEquipped = false
        )

        val ironAxe = EquipmentItem(
            id = "axe_besi",
            name = "Iron Axe",
            statBonus = 0,
            description = "High tier polished iron axe for rapid timber harvesting.",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/kapak besi.png",
            price = 50,
            tab = HeroTab.AXE,
            isEquipped = false
        )

        axeInventory.add(woodenAxe)
        axeInventory.add(stoneAxe)
        axeInventory.add(ironAxe)
        equippedAxe = woodenAxe

        // 4. Pickaxe Inventory (Mining tool)
        pickaxeInventory.clear()

        val woodenPickaxe = EquipmentItem(
            id = "pickaxe_kayu",
            name = "Wooden Pickaxe",
            statBonus = 0,
            description = "Starter wooden pickaxe designed for mining stone and breaking hard ores.",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/pickaxe kayu.png",
            price = 15,
            tab = HeroTab.PICKAXE,
            isEquipped = false
        )

        pickaxeInventory.add(woodenPickaxe)
        equippedPickaxe = null
    }

    // Weapons increase ATK
    val totalAtk: Int
        get() = baseAtk + (equippedWeapon?.statBonus ?: 0)

    // Armor increases DEF
    val totalDef: Int
        get() = baseDef + (equippedArmor?.statBonus ?: 0)

    fun equipItem(item: EquipmentItem) {
        when (item.tab) {
            HeroTab.WEAPON -> {
                weaponInventory.forEach { it.isEquipped = false }
                item.isEquipped = true
                equippedWeapon = item
            }
            HeroTab.ARMOR -> {
                armorInventory.forEach { it.isEquipped = false }
                item.isEquipped = true
                equippedArmor = item
            }
            HeroTab.AXE -> {
                axeInventory.forEach { it.isEquipped = false }
                item.isEquipped = true
                equippedAxe = item
            }
            HeroTab.PICKAXE -> {
                pickaxeInventory.forEach { it.isEquipped = false }
                item.isEquipped = true
                equippedPickaxe = item
            }
        }
    }

    fun unequipItem(item: EquipmentItem) {
        when (item.tab) {
            HeroTab.WEAPON -> {
                if (item == equippedWeapon) {
                    item.isEquipped = false
                    equippedWeapon = null
                }
            }
            HeroTab.ARMOR -> {
                if (item == equippedArmor) {
                    item.isEquipped = false
                    equippedArmor = null
                }
            }
            HeroTab.AXE -> {
                if (item == equippedAxe) {
                    item.isEquipped = false
                    equippedAxe = null
                }
            }
            HeroTab.PICKAXE -> {
                if (item == equippedPickaxe) {
                    item.isEquipped = false
                    equippedPickaxe = null
                }
            }
        }
    }

    fun toggleEquip(item: EquipmentItem) {
        if (item.isEquipped) {
            unequipItem(item)
        } else {
            equipItem(item)
        }
    }

    fun sellItem(item: EquipmentItem): Boolean {
        if (item.isEquipped) {
            unequipItem(item)
        }
        coins += item.price
        return when (item.tab) {
            HeroTab.WEAPON -> weaponInventory.remove(item)
            HeroTab.ARMOR -> armorInventory.remove(item)
            HeroTab.AXE -> axeInventory.remove(item)
            HeroTab.PICKAXE -> pickaxeInventory.remove(item)
        }
    }

    /**
     * Automatically sells weak unequipped gear
     */
    fun performAutoSellWeakGear(): Int {
        var totalCoinsEarned = 0

        val weakWeapons = weaponInventory.filter { !it.isEquipped && it.price <= 10 }
        for (item in weakWeapons) {
            totalCoinsEarned += item.price
            weaponInventory.remove(item)
        }

        val weakArmors = armorInventory.filter { !it.isEquipped && it.price <= 10 }
        for (item in weakArmors) {
            totalCoinsEarned += item.price
            armorInventory.remove(item)
        }

        val weakAxes = axeInventory.filter { !it.isEquipped && it.price <= 10 }
        for (item in weakAxes) {
            totalCoinsEarned += item.price
            axeInventory.remove(item)
        }

        val weakPickaxes = pickaxeInventory.filter { !it.isEquipped && it.price <= 10 }
        for (item in weakPickaxes) {
            totalCoinsEarned += item.price
            pickaxeInventory.remove(item)
        }

        coins += totalCoinsEarned
        return totalCoinsEarned
    }
}
