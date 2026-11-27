package com.Gearworks.game

/** Model item merchant yang dipakai langsung oleh MerchantDialog. */
data class MerchantItem(
    val id: String,
    val name: String,
    val iconResId: Int,
    val priceCoins: Int,
    val quantity: Int,
    val isDailyDeal: Boolean = false,
    val discountPercent: Int = 0
)

data class MerchantResult(
    val success: Boolean,
    val message: String,
    val coinsDelta: Int = 0,
    val itemDelta: Int = 0,
    val itemId: String? = null,
    val newCoins: Int = 0
)

/** Snapshot harian merchant; disimpan opsional di LocalGameStore v3. */
data class MerchantSaveState(
    val lastDailyDealEpochDay: Long = -1L
)

/**
 * Batas ekonomi yang dipakai MerchantManager. Implementasi produksi memakai
 * HeroGameState; unit test memakai fake wallet supaya tidak menyentuh Android.
 */
interface MerchantWallet {
    val coins: Int
    val wood: Int
    val stone: Int
    val ore: Int
    val ironBars: Int
    val goldBars: Int

    fun addCoins(amount: Int)
    fun spendCoins(amount: Int): Boolean
    fun addWood(amount: Int)
    fun addStone(amount: Int)
    fun addOre(amount: Int)
    fun removeWood(amount: Int): Boolean
    fun removeStone(amount: Int): Boolean
    fun removeOre(amount: Int): Boolean
    fun removeIronBars(amount: Int): Boolean
    fun removeGoldBars(amount: Int): Boolean
    fun spareGear(): List<EquipmentItem>
    fun removeGear(itemId: String): Boolean
}

/** Wallet nyata yang membaca/menulis state game. */
object GameMerchantWallet : MerchantWallet {
    override val coins: Int get() = HeroGameState.coins
    override val wood: Int get() = HeroGameState.woodCount
    override val stone: Int get() = HeroGameState.stoneCount
    override val ore: Int get() = HeroGameState.oreCount
    override val ironBars: Int get() = HeroGameState.barCount
    override val goldBars: Int get() = HeroGameState.goldCount

    override fun addCoins(amount: Int) {
        if (amount > 0) HeroGameState.coins += amount
    }

    override fun spendCoins(amount: Int): Boolean = synchronized(HeroGameState) {
        if (amount < 0 || HeroGameState.coins < amount) {
            false
        } else {
            HeroGameState.coins -= amount
            true
        }
    }

    override fun addWood(amount: Int) {
        if (amount > 0) HeroGameState.grantMaterials(wood = amount)
    }

    override fun addStone(amount: Int) {
        if (amount > 0) HeroGameState.grantMaterials(stone = amount)
    }

    override fun addOre(amount: Int) {
        if (amount > 0) HeroGameState.grantMaterials(ore = amount)
    }

    override fun removeWood(amount: Int): Boolean = synchronized(HeroGameState) {
        if (amount < 0 || HeroGameState.woodCount < amount) false
        else { HeroGameState.woodCount -= amount; true }
    }

    override fun removeStone(amount: Int): Boolean = synchronized(HeroGameState) {
        if (amount < 0 || HeroGameState.stoneCount < amount) false
        else { HeroGameState.stoneCount -= amount; true }
    }

    override fun removeOre(amount: Int): Boolean = synchronized(HeroGameState) {
        if (amount < 0 || HeroGameState.oreCount < amount) false
        else { HeroGameState.oreCount -= amount; true }
    }

    override fun removeIronBars(amount: Int): Boolean = synchronized(HeroGameState) {
        if (amount < 0 || HeroGameState.barCount < amount) false
        else { HeroGameState.barCount -= amount; true }
    }

    override fun removeGoldBars(amount: Int): Boolean = synchronized(HeroGameState) {
        if (amount < 0 || HeroGameState.goldCount < amount) false
        else { HeroGameState.goldCount -= amount; true }
    }

    override fun spareGear(): List<EquipmentItem> =
        HeroTab.values().flatMap { EquipmentCatalog.inventory(it) }.filter { !it.isEquipped }

    override fun removeGear(itemId: String): Boolean = synchronized(HeroGameState) {
        HeroTab.values().forEach { tab ->
            val inventory = EquipmentCatalog.inventory(tab)
            val item = inventory.firstOrNull { it.id == itemId } ?: return@forEach
            if (!item.isEquipped) return inventory.remove(item)
        }
        false
    }
}

/**
 * Logic merchant: katalog beli/jual, daily deal deterministik berdasarkan tanggal,
 * validasi koin/material, dan pencatatan pembelian daily deal.
 */
class MerchantManager(
    private val wallet: MerchantWallet,
    private val clock: () -> Long = System::currentTimeMillis
) {
    companion object {
        private const val DAY_MS = 86_400_000L

        private val BUY_CATALOG = listOf(
            MerchantItem("buy_wood_50", "Bundle Kayu Hutan (50)", 0, 150, 50),
            MerchantItem("buy_stone_30", "Bongkahan Batu Tambang (30)", 0, 120, 30),
            MerchantItem("buy_ore_20", "Biji Besi Mentah (20)", 0, 250, 20)
        )

        private val SELL_CATALOG = listOf(
            MerchantItem("sell_iron_bar", "Jual 1 Iron Bar", 0, 25, 1),
            MerchantItem("sell_gold_bar", "Jual 1 Gold Bar", 0, 150, 1)
        )
    }

    private var state = MerchantSaveState()

    val snapshot: MerchantSaveState
        @Synchronized get() = state

    val coins: Int get() = wallet.coins

    /** Tab Beli: tiga bundle dasar + daily deal hari ini. */
    @Synchronized
    fun buyOffers(now: Long = clock()): List<MerchantItem> =
        BUY_CATALOG + listOfNotNull(dailyDeal(now))

    /** Tab Jual: batangan + semua gear cadangan yang tidak sedang dipakai. */
    @Synchronized
    fun sellOffers(): List<MerchantItem> =
        SELL_CATALOG + wallet.spareGear().map { item ->
            MerchantItem(
                id = "sell_gear_${item.id}",
                name = item.name,
                iconResId = 0,
                priceCoins = maxOf(1, item.price),
                quantity = 1
            )
        }

    /** Daily deal berotasi tiap hari UTC dan diskon 50%. */
    @Synchronized
    fun dailyDeal(now: Long = clock()): MerchantItem {
        val day = epochDay(now)
        val base = BUY_CATALOG[Math.floorMod(day, BUY_CATALOG.size.toLong()).toInt()]
        return base.copy(
            id = "daily_${base.id}",
            priceCoins = (base.priceCoins * 50 / 100).coerceAtLeast(1),
            isDailyDeal = true,
            discountPercent = 50
        )
    }

    @Synchronized
    fun isDailyDealPurchased(now: Long = clock()): Boolean =
        state.lastDailyDealEpochDay == epochDay(now)

    /** quantity = jumlah bundle yang dibeli. */
    @Synchronized
    fun buy(id: String, quantity: Int = 1): MerchantResult {
        val amount = quantity.coerceAtLeast(1)
        val todayDeal = dailyDeal()
        val offer = when {
            id == todayDeal.id -> todayDeal
            else -> BUY_CATALOG.firstOrNull { it.id == id }
        } ?: return MerchantResult(false, "Barang merchant tidak ditemukan.", newCoins = wallet.coins)

        if (offer.isDailyDeal && amount != 1) {
            return MerchantResult(
                false,
                "Penawaran harian hanya bisa dibeli 1 paket per hari.",
                newCoins = wallet.coins
            )
        }
        if (offer.isDailyDeal && isDailyDealPurchased()) {
            return MerchantResult(false, "Penawaran harian sudah dibeli hari ini.", newCoins = wallet.coins)
        }

        val totalCost = offer.priceCoins * amount
        if (wallet.coins < totalCost) {
            return MerchantResult(
                false,
                "Koin tidak cukup. Butuh $totalCost koin.",
                newCoins = wallet.coins
            )
        }
        if (!wallet.spendCoins(totalCost)) {
            return MerchantResult(false, "Transaksi gagal: koin tidak cukup.", newCoins = wallet.coins)
        }

        val itemAmount = offer.quantity * amount
        when {
            offer.id.contains("wood") -> wallet.addWood(itemAmount)
            offer.id.contains("stone") -> wallet.addStone(itemAmount)
            offer.id.contains("ore") -> wallet.addOre(itemAmount)
        }

        if (offer.isDailyDeal) {
            state = state.copy(lastDailyDealEpochDay = epochDay(clock()))
        }

        return MerchantResult(
            success = true,
            message = "Membeli ${offer.name} x$amount.",
            coinsDelta = -totalCost,
            itemDelta = itemAmount,
            itemId = offer.id,
            newCoins = wallet.coins
        )
    }

    /** quantity = jumlah unit batangan yang dijual. */
    @Synchronized
    fun sell(id: String, quantity: Int = 1): MerchantResult {
        if (id.startsWith("sell_gear_")) {
            return sellGear(id.removePrefix("sell_gear_"))
        }

        val amount = quantity.coerceAtLeast(1)
        val offer = SELL_CATALOG.firstOrNull { it.id == id }
            ?: return MerchantResult(false, "Barang jual tidak ditemukan.", newCoins = wallet.coins)

        val removed = when (offer.id) {
            "sell_iron_bar" -> wallet.removeIronBars(amount)
            "sell_gold_bar" -> wallet.removeGoldBars(amount)
            else -> false
        }
        if (!removed) {
            return MerchantResult(false, "Material tidak cukup untuk dijual.", newCoins = wallet.coins)
        }

        val earned = offer.priceCoins * amount
        wallet.addCoins(earned)
        return MerchantResult(
            success = true,
            message = "Menjual ${offer.name} x$amount.",
            coinsDelta = earned,
            itemDelta = -amount,
            itemId = offer.id,
            newCoins = wallet.coins
        )
    }

    /** Jual satu gear cadangan berdasarkan id EquipmentItem. */
    @Synchronized
    fun sellGear(itemId: String): MerchantResult {
        val item = wallet.spareGear().firstOrNull { it.id == itemId }
            ?: return MerchantResult(false, "Gear cadangan tidak ditemukan.", newCoins = wallet.coins)
        val price = maxOf(1, item.price)
        if (!wallet.removeGear(itemId)) {
            return MerchantResult(false, "Gear gagal dijual.", newCoins = wallet.coins)
        }
        wallet.addCoins(price)
        return MerchantResult(
            success = true,
            message = "Menjual ${item.name}.",
            coinsDelta = price,
            itemDelta = -1,
            itemId = item.id,
            newCoins = wallet.coins
        )
    }

    @Synchronized
    fun restore(saved: MerchantSaveState?) {
        state = MerchantSaveState(
            lastDailyDealEpochDay = (saved?.lastDailyDealEpochDay ?: -1L).coerceAtLeast(-1L)
        )
    }

    @Synchronized
    fun reset() {
        state = MerchantSaveState()
    }

    private fun epochDay(now: Long): Long = Math.floorDiv(now, DAY_MS)
}

/** Facade yang dipakai UI dan GameActivity. */
object GameMerchant {
    val manager = MerchantManager(GameMerchantWallet)

    fun restore(saved: MerchantSaveState?) = manager.restore(saved)
}
