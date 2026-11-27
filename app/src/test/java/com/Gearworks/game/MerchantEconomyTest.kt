package com.Gearworks.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MerchantEconomyTest {

    private class FakeWallet(
        override var coins: Int = 0,
        override var wood: Int = 0,
        override var stone: Int = 0,
        override var ore: Int = 0,
        override var ironBars: Int = 0,
        override var goldBars: Int = 0
    ) : MerchantWallet {
        val gear = mutableListOf<EquipmentItem>()

        override fun addCoins(amount: Int) {
            coins += amount
        }

        override fun spendCoins(amount: Int): Boolean {
            if (amount < 0 || coins < amount) return false
            coins -= amount
            return true
        }

        override fun addWood(amount: Int) {
            wood += amount
        }

        override fun addStone(amount: Int) {
            stone += amount
        }

        override fun addOre(amount: Int) {
            ore += amount
        }

        override fun removeWood(amount: Int): Boolean {
            if (amount < 0 || wood < amount) return false
            wood -= amount
            return true
        }

        override fun removeStone(amount: Int): Boolean {
            if (amount < 0 || stone < amount) return false
            stone -= amount
            return true
        }

        override fun removeOre(amount: Int): Boolean {
            if (amount < 0 || ore < amount) return false
            ore -= amount
            return true
        }

        override fun removeIronBars(amount: Int): Boolean {
            if (amount < 0 || ironBars < amount) return false
            ironBars -= amount
            return true
        }

        override fun removeGoldBars(amount: Int): Boolean {
            if (amount < 0 || goldBars < amount) return false
            goldBars -= amount
            return true
        }

        override fun spareGear(): List<EquipmentItem> = gear.filter { !it.isEquipped }

        override fun removeGear(itemId: String): Boolean {
            val item = gear.firstOrNull { it.id == itemId && !it.isEquipped } ?: return false
            return gear.remove(item)
        }
    }

    private fun gear(id: String, price: Int, equipped: Boolean = false): EquipmentItem =
        EquipmentItem(
            id = id,
            name = "Test $id",
            statBonus = 5,
            description = "test gear",
            iconAssetPath = "game/object/OTHER/EQUIPMENT/TOOLS/pedang kayu.png",
            price = price,
            tab = HeroTab.WEAPON,
            isEquipped = equipped
        )

    @Test
    fun buyWoodBundleSpendsCoinsAndAddsMaterials() {
        val wallet = FakeWallet(coins = 150)
        val manager = MerchantManager(wallet) { 0L }

        val result = manager.buy("buy_wood_50")

        assertTrue(result.success)
        assertEquals(0, wallet.coins)
        assertEquals(50, wallet.wood)
        assertEquals(-150, result.coinsDelta)
        assertEquals(50, result.itemDelta)
        assertEquals(0, result.newCoins)
    }

    @Test
    fun buyStoneAndOreBundlesAddCorrectMaterial() {
        val wallet = FakeWallet(coins = 370)
        val manager = MerchantManager(wallet) { 0L }

        assertTrue(manager.buy("buy_stone_30").success)
        assertTrue(manager.buy("buy_ore_20").success)

        assertEquals(30, wallet.stone)
        assertEquals(20, wallet.ore)
        assertEquals(0, wallet.wood)
        assertEquals(0, wallet.coins)
    }

    @Test
    fun buyQuantityMultipliesCostAndReward() {
        val wallet = FakeWallet(coins = 300)
        val manager = MerchantManager(wallet) { 0L }

        val result = manager.buy("buy_wood_50", quantity = 2)

        assertTrue(result.success)
        assertEquals(0, wallet.coins)
        assertEquals(100, wallet.wood)
        assertEquals(-300, result.coinsDelta)
        assertEquals(100, result.itemDelta)
    }

    @Test
    fun insufficientCoinsLeavesWalletUntouched() {
        val wallet = FakeWallet(coins = 100)
        val manager = MerchantManager(wallet) { 0L }

        val result = manager.buy("buy_wood_50")

        assertFalse(result.success)
        assertEquals(100, wallet.coins)
        assertEquals(0, wallet.wood)
        assertEquals(100, result.newCoins)
    }

    @Test
    fun unknownBuyIdFailsWithoutSpending() {
        val wallet = FakeWallet(coins = 500)
        val manager = MerchantManager(wallet) { 0L }

        val result = manager.buy("buy_unknown")

        assertFalse(result.success)
        assertEquals(500, wallet.coins)
    }

    @Test
    fun sellIronBarAddsCoinsAndRemovesMaterial() {
        val wallet = FakeWallet(coins = 0, ironBars = 3)
        val manager = MerchantManager(wallet) { 0L }

        val result = manager.sell("sell_iron_bar", quantity = 2)

        assertTrue(result.success)
        assertEquals(1, wallet.ironBars)
        assertEquals(50, wallet.coins)
        assertEquals(50, result.coinsDelta)
        assertEquals(-2, result.itemDelta)
    }

    @Test
    fun sellGoldBarUsesGoldPrice() {
        val wallet = FakeWallet(coins = 0, goldBars = 1)
        val manager = MerchantManager(wallet) { 0L }

        val result = manager.sell("sell_gold_bar")

        assertTrue(result.success)
        assertEquals(0, wallet.goldBars)
        assertEquals(150, wallet.coins)
    }

    @Test
    fun sellingMissingMaterialFailsWithoutPaying() {
        val wallet = FakeWallet(coins = 10, ironBars = 0)
        val manager = MerchantManager(wallet) { 0L }

        val result = manager.sell("sell_iron_bar")

        assertFalse(result.success)
        assertEquals(10, wallet.coins)
        assertEquals(0, wallet.ironBars)
    }

    @Test
    fun dailyDealIsHalfPriceAndRotatesByUtcDay() {
        val wallet = FakeWallet(coins = 1_000)
        var now = 0L
        val manager = MerchantManager(wallet) { now }

        val dayZero = manager.dailyDeal(now)
        assertTrue(dayZero.isDailyDeal)
        assertEquals(50, dayZero.discountPercent)
        assertEquals(75, dayZero.priceCoins)
        assertTrue(manager.buyOffers(now).any { it.id == dayZero.id })

        now += 86_400_000L
        val dayOne = manager.dailyDeal(now)
        assertTrue(dayOne.isDailyDeal)
        assertEquals(60, dayOne.priceCoins)
        assertTrue(dayZero.id != dayOne.id)
    }

    @Test
    fun dailyDealCanOnlyBeBoughtOncePerDay() {
        val wallet = FakeWallet(coins = 1_000)
        var now = 0L
        val manager = MerchantManager(wallet) { now }

        val deal = manager.dailyDeal(now)
        val first = manager.buy(deal.id)
        assertTrue(first.success)
        assertEquals(925, wallet.coins)
        assertEquals(50, wallet.wood)
        assertTrue(manager.isDailyDealPurchased(now))

        val second = manager.buy(deal.id)
        assertFalse(second.success)
        assertEquals(925, wallet.coins)
        assertEquals(50, wallet.wood)

        now += 86_400_000L
        assertFalse(manager.isDailyDealPurchased(now))
        val nextDeal = manager.dailyDeal(now)
        assertTrue(manager.buy(nextDeal.id).success)
    }

    @Test
    fun dailyDealRejectsQuantityAboveOne() {
        val wallet = FakeWallet(coins = 1_000)
        val manager = MerchantManager(wallet) { 0L }

        val result = manager.buy(manager.dailyDeal(0L).id, quantity = 2)

        assertFalse(result.success)
        assertEquals(1_000, wallet.coins)
        assertEquals(0, wallet.wood)
        assertFalse(manager.isDailyDealPurchased(0L))
    }

    @Test
    fun snapshotRestoreKeepsDailyDealPurchaseForSameDay() {
        val wallet = FakeWallet(coins = 1_000)
        var now = 86_400_000L * 5
        val manager = MerchantManager(wallet) { now }
        assertTrue(manager.buy(manager.dailyDeal(now).id).success)
        val saved = manager.snapshot

        val restored = MerchantManager(wallet) { now }
        restored.restore(saved)

        assertTrue(restored.isDailyDealPurchased(now))
        assertFalse(restored.isDailyDealPurchased(now + 86_400_000L))
    }

    @Test
    fun spareGearAppearsInSellOffersAndCanBeSold() {
        val wallet = FakeWallet(coins = 0)
        wallet.gear += gear("spare_sword", price = 40)
        val manager = MerchantManager(wallet) { 0L }

        val offers = manager.sellOffers()
        assertTrue(offers.any { it.id == "sell_gear_spare_sword" })

        val result = manager.sell("sell_gear_spare_sword")

        assertTrue(result.success)
        assertEquals(40, wallet.coins)
        assertTrue(wallet.gear.isEmpty())
        assertEquals(40, result.coinsDelta)
    }

    @Test
    fun equippedGearIsNotOfferedOrSold() {
        val wallet = FakeWallet(coins = 0)
        wallet.gear += gear("worn_sword", price = 50, equipped = true)
        val manager = MerchantManager(wallet) { 0L }

        assertTrue(manager.sellOffers().none { it.id == "sell_gear_worn_sword" })
        val result = manager.sell("sell_gear_worn_sword")

        assertFalse(result.success)
        assertEquals(0, wallet.coins)
        assertEquals(1, wallet.gear.size)
    }

    @Test
    fun sellGearWithUnknownIdFails() {
        val wallet = FakeWallet(coins = 7)
        val manager = MerchantManager(wallet) { 0L }

        val result = manager.sellGear("missing_gear")

        assertFalse(result.success)
        assertEquals(7, wallet.coins)
    }

    @Test
    fun restoreClampsInvalidNegativeDay() {
        val wallet = FakeWallet()
        val manager = MerchantManager(wallet) { 0L }

        manager.restore(MerchantSaveState(lastDailyDealEpochDay = -99L))

        assertEquals(-1L, manager.snapshot.lastDailyDealEpochDay)
        assertNotNull(manager.buyOffers(0L).firstOrNull { it.isDailyDeal })
    }
}
