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
    @Volatile var playerName: String = "Hero"
    @Volatile var playerTitle: String = ""
    @Volatile var afkFocus = AfkFocus.MATERIAL
    @Volatile var collectedWood = 0
    @Volatile var collectedOre = 0
    @Volatile var collectedStone = 0
    @Volatile var collectedCrystal = 0

    @Synchronized fun receiveDamage(rawDamage: Int): Int {
        require(rawDamage >= 0)
        if (rawDamage == 0 || hp <= 0) return 0
        val damage = (rawDamage - totalDef / 2).coerceAtLeast(1).coerceAtMost(hp)
        hp -= damage
        return damage
    }

    @Synchronized fun grantMaterials(wood: Int = 0, ore: Int = 0, stone: Int = 0, crystal: Int = 0) {
        require(wood >= 0 && ore >= 0 && stone >= 0 && crystal >= 0)
        woodCount += wood
        oreCount += ore
        stoneCount += stone
        crystalCount += crystal
        collectedWood += wood
        collectedOre += ore
        collectedStone += stone
        collectedCrystal += crystal
    }

    fun gainExperience(amount: Int) {
        require(amount >= 0)
        addExp(amount)
    }

    var level: Int = 1
    var currentExp: Int = 0
    var maxExp: Int = 100
    var hp: Int = 100
    var maxHp: Int = 100
    var baseAtk: Int = 5
    var baseDef: Int = 2
    var coins: Int = 50
    var autoSellWeakGear: Boolean = false

    // Zone Unlock Progression
    @Volatile var crystalCliffUnlocked: Boolean = false  // Req: Level 10 + 250 Coins
    @Volatile var stoneGolemUnlocked: Boolean = false    // Req: Level 20 + 500 Coins

    // Material Inventory (shared across Home Factory, Forest Zone, and Mining Zone)
    var oreCount: Int = 12    // Pure Iron Ore ("PURE IRON ORE MINED BY FREEPORT")
    var woodCount: Int = 12   // Tree Trunk ("A TREE TRUNK. LOOKS REALLY THICK.")
    var barCount: Int = 12    // Iron Ingot ("IRON INGOT. I WONDER IF THEY'LL SELL FOR A HIGH PRICE?")
    var stoneCount: Int = 12  // Pebble Stone ("A VERY ORDINARY PEBBLE")
    var goldCount: Int = 0    // Gold Bar
    var crystalCount: Int = 0 // Crystal Ore ("RAW CRYSTAL ORE FROM CRYSTAL CLIFF")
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
    @Synchronized fun addExp(amount: Int): Boolean {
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
        GameStory.onHeroLevelReached(level)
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
        playerName = "Hero"
        playerTitle = ""
        afkFocus = AfkFocus.MATERIAL
        collectedWood = 0
        collectedOre = 0
        collectedStone = 0
        level = 1
        currentExp = 0
        maxExp = calculateExpRequirement(1)
        hp = 100
        maxHp = 100
        baseAtk = 5
        baseDef = 2
        coins = 50
        autoSellWeakGear = false
        crystalCliffUnlocked = false
        stoneGolemUnlocked = false

        oreCount = 12
        woodCount = 12
        barCount = 12
        stoneCount = 12
        goldCount = 0
        crystalCount = 0
        collectedCrystal = 0

        selectedTab = HeroTab.WEAPON

        // 1. Weapon Inventory (Provides +ATK effect)
        weaponInventory.clear()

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

        axeInventory.add(woodenAxe)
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
        GameStory.onGearEquipped(item)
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
