package com.Gearworks.game

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * MerchantDialog — UI modal toko pedagang keliling (Barnaby the Wandering Trader)
 * untuk Stage 4 Merchant. Mendukung 3 tab: Beli Bahan, Jual Olahan/Gear, dan Daily Special Deals.
 */
object MerchantDialog {

    private enum class MerchantTab { BUY, SELL, DAILY_DEAL }

    fun show(context: Context, onTransactionCompleted: (() -> Unit)? = null) {
        val dialog = AlertDialog.Builder(context).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        var currentTab = MerchantTab.BUY

        val scroll = ScrollView(context).apply {
            setBackgroundColor(Color.rgb(24, 21, 20))
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 36)
        }

        // ================= 1. HEADER (BARNABY & COINS WALLET) =================
        val headerCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(44, 34, 28))
            setPadding(24, 20, 24, 20)
        }

        val avatarImg = ImageView(context).apply {
            val size = (56 * context.resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply { rightMargin = 20 }
            setImageResource(R.drawable.logo_gearworks_emblem)
            setColorFilter(Color.rgb(255, 215, 90))
        }
        headerCard.addView(avatarImg)

        val headerInfo = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val traderTitleTv = TextView(context).apply {
            text = "🛒 BARNABY • THE WANDERING TRADER"
            textSize = 11f
            setTextColor(Color.rgb(255, 205, 90))
            typeface = Typeface.DEFAULT_BOLD
        }
        val traderSubtitleTv = TextView(context).apply {
            text = "Pedagang Keliling Kerajaan GearWorks"
            textSize = 13.5f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 4, 0, 0)
        }
        headerInfo.addView(traderTitleTv)
        headerInfo.addView(traderSubtitleTv)
        headerCard.addView(headerInfo)

        // Coin Badge
        val coinsBadge = TextView(context).apply {
            text = "💰 ${HeroGameState.coins}"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(255, 220, 70))
            setBackgroundColor(Color.rgb(30, 22, 18))
            setPadding(18, 12, 18, 12)
        }
        headerCard.addView(coinsBadge)
        root.addView(headerCard)

        // Container konten dinamis
        val tabContentContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 20, 0, 16)
        }

        // ================= 2. TAB SWITCHER =================
        val tabSwitcher = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 18, 0, 0)
        }

        val buyTabBtn = Button(context)
        val sellTabBtn = Button(context)
        val dealTabBtn = Button(context)

        fun updateTabs() {
            coinsBadge.text = "💰 ${HeroGameState.coins}"

            fun styleTab(btn: Button, isSelected: Boolean, label: String) {
                btn.text = label
                btn.textSize = 10.5f
                btn.typeface = Typeface.DEFAULT_BOLD
                if (isSelected) {
                    btn.setBackgroundColor(Color.rgb(180, 125, 45))
                    btn.setTextColor(Color.WHITE)
                } else {
                    btn.setBackgroundColor(Color.rgb(42, 33, 29))
                    btn.setTextColor(Color.rgb(200, 185, 175))
                }
                btn.layoutParams = LinearLayout.LayoutParams(0, (44 * context.resources.displayMetrics.density).toInt(), 1f).apply {
                    marginEnd = 6
                }
            }

            styleTab(buyTabBtn, currentTab == MerchantTab.BUY, "🌲 BELI BAHAN")
            styleTab(sellTabBtn, currentTab == MerchantTab.SELL, "💰 JUAL HASIL")
            styleTab(dealTabBtn, currentTab == MerchantTab.DAILY_DEAL, "⭐ DAILY DEAL")

            tabContentContainer.removeAllViews()
            val now = System.currentTimeMillis()

            when (currentTab) {
                MerchantTab.BUY -> {
                    val offers = GameMerchant.manager.buyOffers(now)
                    val noteTv = TextView(context).apply {
                        text = "📦 Bahan mentah untuk percepat upgrade & produksi:"
                        textSize = 11.5f
                        setTextColor(Color.rgb(215, 195, 175))
                        setPadding(4, 0, 0, 14)
                    }
                    tabContentContainer.addView(noteTv)

                    offers.forEach { item ->
                        val itemRow = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setBackgroundColor(Color.rgb(36, 28, 25))
                            setPadding(22, 16, 22, 16)
                            val lp = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = 12 }
                            layoutParams = lp
                        }

                        val infoCol = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        }

                        val nameTv = TextView(context).apply {
                            text = "${item.name} x${item.quantity}"
                            textSize = 13.5f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(Color.WHITE)
                        }

                        val priceTv = TextView(context).apply {
                            text = "Harga: 💰 ${item.priceCoins} Koin"
                            textSize = 11.5f
                            setTextColor(Color.rgb(255, 215, 80))
                            setPadding(0, 4, 0, 0)
                        }
                        infoCol.addView(nameTv)
                        infoCol.addView(priceTv)
                        itemRow.addView(infoCol)

                        val buyBtn = Button(context).apply {
                            text = "BELI"
                            textSize = 12f
                            typeface = Typeface.DEFAULT_BOLD
                            val canAfford = HeroGameState.coins >= item.priceCoins
                            setBackgroundColor(if (canAfford) Color.rgb(180, 120, 35) else Color.rgb(65, 55, 50))
                            setTextColor(if (canAfford) Color.WHITE else Color.rgb(160, 150, 145))
                            setOnClickListener {
                                val result = GameMerchant.manager.buy(item.id, 1)
                                if (result.success) {
                                    Toast.makeText(context, "Berhasil: ${result.message}", Toast.LENGTH_SHORT).show()
                                    onTransactionCompleted?.invoke()
                                    updateTabs()
                                } else {
                                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        itemRow.addView(buyBtn)
                        tabContentContainer.addView(itemRow)
                    }
                }

                MerchantTab.SELL -> {
                    val sellOffers = GameMerchant.manager.sellOffers()

                    val barHeader = TextView(context).apply {
                        text = "🏷️ JUAL HASIL BATANGAN PABRIK:"
                        textSize = 11.5f
                        setTextColor(Color.rgb(255, 215, 90))
                        typeface = Typeface.DEFAULT_BOLD
                        setPadding(4, 0, 0, 10)
                    }
                    tabContentContainer.addView(barHeader)

                    sellOffers.forEach { offer ->
                        val itemRow = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setBackgroundColor(Color.rgb(36, 28, 25))
                            setPadding(22, 16, 22, 16)
                            val lp = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { bottomMargin = 12 }
                            layoutParams = lp
                        }

                        val infoCol = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        }

                        val ownedCount = if (offer.id == "sell_iron_bar") HeroGameState.barCount else HeroGameState.goldCount

                        val nameTv = TextView(context).apply {
                            text = "${offer.name} (Tersedia: $ownedCount)"
                            textSize = 13.5f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(Color.WHITE)
                        }
                        val priceTv = TextView(context).apply {
                            text = "Dihargai: +💰 ${offer.priceCoins} Koin per bar"
                            textSize = 11.5f
                            setTextColor(Color.rgb(110, 240, 130))
                            setPadding(0, 4, 0, 0)
                        }
                        infoCol.addView(nameTv)
                        infoCol.addView(priceTv)
                        itemRow.addView(infoCol)

                        val sellBtn = Button(context).apply {
                            text = "JUAL 1"
                            textSize = 12f
                            typeface = Typeface.DEFAULT_BOLD
                            val canSell = ownedCount > 0
                            setBackgroundColor(if (canSell) Color.rgb(60, 140, 70) else Color.rgb(55, 50, 48))
                            setTextColor(if (canSell) Color.WHITE else Color.rgb(160, 150, 145))
                            setOnClickListener {
                                val result = GameMerchant.manager.sell(offer.id, 1)
                                if (result.success) {
                                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                    onTransactionCompleted?.invoke()
                                    updateTabs()
                                } else {
                                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        itemRow.addView(sellBtn)
                        tabContentContainer.addView(itemRow)
                    }

                    // Section Jual Gear Cadangan
                    val gearHeader = TextView(context).apply {
                        text = "⚔️ JUAL PERLENGKAPAN CADANGAN:"
                        textSize = 11.5f
                        setTextColor(Color.rgb(255, 215, 90))
                        typeface = Typeface.DEFAULT_BOLD
                        setPadding(4, 14, 0, 10)
                    }
                    tabContentContainer.addView(gearHeader)

                    val spares = GameMerchantWallet.spareGear()
                    if (spares.isEmpty()) {
                        val emptyTv = TextView(context).apply {
                            text = "Tidak ada gear cadangan yang tidak terpakai."
                            textSize = 12f
                            setTextColor(Color.rgb(180, 170, 165))
                            setPadding(12, 10, 12, 16)
                        }
                        tabContentContainer.addView(emptyTv)
                    } else {
                        spares.forEach { gear ->
                            val gearRow = LinearLayout(context).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER_VERTICAL
                                setBackgroundColor(Color.rgb(32, 26, 24))
                                setPadding(20, 14, 20, 14)
                                val lp = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply { bottomMargin = 10 }
                                layoutParams = lp
                            }

                            val infoCol = LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                            }

                            val nameTv = TextView(context).apply {
                                text = "${gear.name} (+${gear.statBonus})"
                                textSize = 13f
                                typeface = Typeface.DEFAULT_BOLD
                                setTextColor(Color.rgb(230, 225, 215))
                            }
                            val priceTv = TextView(context).apply {
                                text = "Harga Jual: +💰 ${maxOf(1, gear.price)} Koin"
                                textSize = 11.5f
                                setTextColor(Color.rgb(110, 240, 130))
                                setPadding(0, 3, 0, 0)
                            }
                            infoCol.addView(nameTv)
                            infoCol.addView(priceTv)
                            gearRow.addView(infoCol)

                            val sellGearBtn = Button(context).apply {
                                text = "JUAL"
                                textSize = 11.5f
                                setBackgroundColor(Color.rgb(150, 70, 50))
                                setTextColor(Color.WHITE)
                                setOnClickListener {
                                    val result = GameMerchant.manager.sellGear(gear.id)
                                    if (result.success) {
                                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                        onTransactionCompleted?.invoke()
                                        updateTabs()
                                    } else {
                                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                            gearRow.addView(sellGearBtn)
                            tabContentContainer.addView(gearRow)
                        }
                    }
                }

                MerchantTab.DAILY_DEAL -> {
                    val deal = GameMerchant.manager.dailyDeal(now)
                    val isPurchased = GameMerchant.manager.isDailyDealPurchased(now)

                    val dealCard = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setBackgroundColor(Color.rgb(48, 38, 26))
                        setPadding(26, 22, 26, 22)
                    }

                    val badgeRow = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }

                    val promoBadge = TextView(context).apply {
                        text = "🔥 DISKON 50% SPESIAL HARI INI"
                        textSize = 11f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.rgb(255, 240, 100))
                        setBackgroundColor(Color.rgb(180, 50, 30))
                        setPadding(12, 6, 12, 6)
                    }
                    badgeRow.addView(promoBadge)
                    dealCard.addView(badgeRow)

                    val dealNameTv = TextView(context).apply {
                        text = "${deal.name} x${deal.quantity}"
                        textSize = 16f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.WHITE)
                        setPadding(0, 14, 0, 4)
                    }
                    dealCard.addView(dealNameTv)

                    val normalPrice = (deal.priceCoins * 2)
                    val priceDescTv = TextView(context).apply {
                        text = "Harga Normal: 💰 $normalPrice Koin ➔ Diskon Spesial: 💰 ${deal.priceCoins} Koin!"
                        textSize = 12f
                        setTextColor(Color.rgb(255, 215, 80))
                        setPadding(0, 0, 0, 18)
                    }
                    dealCard.addView(priceDescTv)

                    val buyDealBtn = Button(context).apply {
                        if (isPurchased) {
                            text = "✓ TELAH DIBELI HARI INI"
                            setBackgroundColor(Color.rgb(65, 58, 54))
                            setTextColor(Color.rgb(170, 165, 160))
                            isEnabled = false
                        } else {
                            val canAfford = HeroGameState.coins >= deal.priceCoins
                            text = "BELI PENAWARAN HARIAN (💰 ${deal.priceCoins})"
                            setBackgroundColor(if (canAfford) Color.rgb(215, 140, 30) else Color.rgb(65, 55, 50))
                            setTextColor(if (canAfford) Color.WHITE else Color.rgb(170, 160, 155))
                            typeface = Typeface.DEFAULT_BOLD
                            setOnClickListener {
                                val result = GameMerchant.manager.buy(deal.id, 1)
                                if (result.success) {
                                    Toast.makeText(context, "Selamat! ${result.message}", Toast.LENGTH_LONG).show()
                                    onTransactionCompleted?.invoke()
                                    updateTabs()
                                } else {
                                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            (50 * context.resources.displayMetrics.density).toInt()
                        )
                    }
                    dealCard.addView(buyDealBtn)
                    tabContentContainer.addView(dealCard)
                }
            }
        }

        buyTabBtn.setOnClickListener { currentTab = MerchantTab.BUY; updateTabs() }
        sellTabBtn.setOnClickListener { currentTab = MerchantTab.SELL; updateTabs() }
        dealTabBtn.setOnClickListener { currentTab = MerchantTab.DAILY_DEAL; updateTabs() }

        tabSwitcher.addView(buyTabBtn)
        tabSwitcher.addView(sellTabBtn)
        tabSwitcher.addView(dealTabBtn)

        root.addView(tabSwitcher)
        root.addView(tabContentContainer)

        // Tombol Tutup
        val closeBtn = Button(context).apply {
            text = "TUTUP TOKO"
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(Color.rgb(190, 180, 170))
            setOnClickListener { dialog.dismiss() }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (44 * context.resources.displayMetrics.density).toInt()
            ).apply { topMargin = 6 }
            layoutParams = lp
        }
        root.addView(closeBtn)

        scroll.addView(root)
        dialog.setView(scroll)
        updateTabs()
        dialog.show()
    }
}
