package com.Gearworks.game.gacha

import kotlin.random.Random

/** Sistem gacha kostum mandiri. Tidak mengubah senjata, kapak, atau pickaxe. */
enum class Rarity(val weight: Int, val label: String, val colorHex: Long) {
    COMMON(60, "COMMON", 0xFF9E9E9E),
    RARE(25, "RARE", 0xFF2196F3),
    EPIC(12, "EPIC", 0xFF9C27B0),
    LEGENDARY(3, "LEGENDARY", 0xFFFFD700)
}

data class Costume(
    val id: String,
    val name: String,
    val rarity: Rarity,
    /** Nama file di folder assets/gacha/armor */
    val assetFile: String,
    val description: String = ""
)

data class GachaResult(val costume: Costume, val isDuplicate: Boolean, val refundCoins: Int)

class GachaManager(
    private val random: Random = Random.Default,
    private val drawCost: Int = 100
) {
    val costumes: List<Costume> = listOf(
        Costume("wood", "Armor Kayu", Rarity.COMMON, "armor_kayu.png", "Armor pelindung berbahan kayu rimba kokoh."),
        Costume("stone", "Armor Batu", Rarity.COMMON, "armor_batu.png", "Perlindungan batu tambang tahan banting."),
        Costume("iron", "Armor Besi", Rarity.RARE, "armor_besi.png", "Zirah besi tempaan pandai besi sejati."),
        Costume("gold", "Armor Emas", Rarity.EPIC, "armor_emas.png", "Baju zirah emas berkilauan dengan aura agung."),
        Costume("forest", "Armor Hutan Legendaris", Rarity.LEGENDARY, "armor_hutan_concept.png", "Mahakarya roh penjaga hutan kuno.")
    )

    private val ownedIds = linkedSetOf<String>()
    val ownedCostumes: List<Costume> get() = costumes.filter { it.id in ownedIds }
    val ownedCostumeIds: Set<String> get() = ownedIds.toSet()

    fun drawCost(): Int = drawCost

    /** Panggil setelah saldo koin sudah dipastikan mencukupi dan dikurangi oleh pemanggil. */
    fun draw(): GachaResult {
        val rarity = rollRarity()
        val pool = costumes.filter { it.rarity == rarity }.ifEmpty { costumes }
        val prize = pool[random.nextInt(pool.size)]
        val duplicate = !ownedIds.add(prize.id)
        return GachaResult(prize, duplicate, if (duplicate) drawCost / 2 else 0)
    }

    fun owns(costumeId: String): Boolean = costumeId in ownedIds

    /** Untuk memulihkan koleksi dari penyimpanan lokal. */
    fun restoreOwned(ids: Collection<String>) {
        ownedIds.clear()
        ownedIds.addAll(ids.filter { id -> costumes.any { it.id == id } })
    }

    private fun rollRarity(): Rarity {
        val total = Rarity.entries.sumOf { it.weight }
        var roll = random.nextInt(total)
        for (rarity in Rarity.entries) {
            roll -= rarity.weight
            if (roll < 0) return rarity
        }
        return Rarity.COMMON
    }
}
