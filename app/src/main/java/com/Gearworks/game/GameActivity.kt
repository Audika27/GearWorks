package com.Gearworks.game

import android.animation.Animator
import android.app.AlertDialog
import android.content.Intent
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import org.json.JSONObject
import java.util.concurrent.Executors
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class GameActivity : AndroidApplication() {
    private lateinit var game: GearWorksGame
    private lateinit var heroScreenView: HeroScreenView
    private lateinit var factoryScreenView: FactoryScreenView
    private lateinit var localStore: LocalGameStore
    private lateinit var authStore: AuthSessionStore
    private lateinit var afkLedger: AfkLedger
    private val afkHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var checkpointTicks = 0
    private val cloudApi = SupabaseCloud()
    private val cloudExecutor = Executors.newSingleThreadExecutor()
    private var cloudSession: SupabaseCloud.Session? = null
    @Volatile private var sessionRefreshInFlight = false
    private var cloudRestorePending = false
    private val afkTick = object : Runnable {
        override fun run() {
            afkLedger.settle(System.currentTimeMillis()).apply()
            val newInterval = intervalForAfk(afkLedger.mode, afkLedger.site)
            if (afkLedger.intervalMillis != newInterval) {
                afkLedger.carryMillis = afkLedger.carryMillis * newInterval / afkLedger.intervalMillis.coerceAtLeast(1)
                afkLedger.intervalMillis = newInterval
            }
            localStore.visibleZone = game.activeZone
            checkpointTicks++
            if (checkpointTicks % 5 == 0) saveProgress()
            factoryScreenView.invalidate()
            afkHandler.postDelayed(this, 1000L)
        }
    }
    private var panelAnimator: ValueAnimator? = null
    private var heroTransitionRunning = false
    private lateinit var transitionShield: View
    private lateinit var travelOverlay: ZoneTravelOverlay

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val config = AndroidApplicationConfiguration().apply {
            useImmersiveMode = true
            useGL30 = false
            useAccelerometer = false
            useCompass = false
        }
        localStore = LocalGameStore(this)
        authStore = AuthSessionStore(this)
        cloudSession = authStore.load()
        HeroGameState.playerName = authStore.savedPlayerName()
        refreshCloudSessionIfNeeded()
        afkLedger = localStore.restore(System.currentTimeMillis())
        GameStory.manager.worldStateProvider = {
            StoryWorldState(
                machineLevels = localStore.factoryProgress.snapshot(),
                heroLevel = HeroGameState.level,
                gear = HeroTab.values().flatMap { EquipmentCatalog.inventory(it).toList() }
            )
        }
        GameStory.restore(localStore.storyState)
        GameMerchant.restore(localStore.merchantState)
        saveProgress()
        game = GearWorksGame(localStore.forestProgress).apply { activeZone = localStore.visibleZone }
        val startupVeil = HeroRevealView(this)
        startupVeil.onRevealFinished = {
            if (!localStore.hasSeenPrologue) {
                PrologueDialog.show(this) {
                    localStore.hasSeenPrologue = true
                    saveProgress(durable = true)
                }
            }
        }
        game.onFirstFrame = {
            runOnUiThread { startupVeil.reveal(game.heroRevealX, game.heroRevealY) }
        }
        val gameView = initializeForView(game, config)
        heroScreenView = HeroScreenView(this).apply { visibility = View.GONE }
        factoryScreenView = FactoryScreenView(this).apply {
            factoryProgress = localStore.factoryProgress
            onUpgradeCompleted = {
                localStore.visibleZone = game.activeZone
                saveProgress(durable = true)
            }
            homeVisible = { !game.heroOverlayVisible || heroTransitionRunning }
            homeReveal = { game.forestScreen?.homeReveal ?: 0f }
            menuTitleMotion = { game.compactTitleMotion }
            menuBodyMotion = { game.compactBodyMotion }
            zoneVisible = { game.menuZone }
            activeDestination = {
                game.zoneScreen?.currentDestinationIndex ?: when (game.activeZone) {
                    ActiveZone.MINING -> 0
                    ActiveZone.MONSTER -> 2
                    ActiveZone.CRYSTAL -> 3
                    else -> 1
                }
            }
            onSelectDestination = { index -> travelToZone(index) }
            onSelectFocus = { focus -> changeAfkFocus(focus) }
            onNavigateHome = { goPage(false) }
        }

        game.scenePanelTop = {
            1640f * (1f - factoryScreenView.panelExpansion) + factoryScreenView.panelOffsetY +
                1374f * (1f - (game.forestScreen?.homeReveal ?: 0f))
        }

        game.onHeroDefeated = { runOnUiThread { respawnInForest() } }
        game.onOpenHeroScreen = { runOnUiThread { showHero() } }
        game.onNavigateHome = { runOnUiThread { goPage(false) } }
        game.onNavigateZone = { runOnUiThread { goPage(true) } }
        game.onNavigateToHero = { runOnUiThread { showHero() } }
        game.onNavigateToForest = { runOnUiThread { goPage(false) } }
        game.onNavigateToZone = { runOnUiThread { goPage(true) } }
        game.onOpenFactoryScreen = { runOnUiThread { expandFactory(1f) } }
        game.onToggleZonePanel = { runOnUiThread { expandFactory(if (factoryScreenView.panelExpansion < 0.5f) 1f else 0f) } }
        factoryScreenView.onClose = {
            expandFactory(if (factoryScreenView.panelExpansion < 0.5f) 1f else 0f)
        }
        factoryScreenView.onNavigateHero = { showHero() }
        factoryScreenView.onNavigateZone = { goPage(true) }
        heroScreenView.onCloudAccount = { openCloudAccount() }
        heroScreenView.onNavigateHome = { goPage(false) }
        heroScreenView.onNavigateZone = { goPage(true) }
        heroScreenView.onOpenLeaderboard = { LeaderboardDialog.show(this) }
        heroScreenView.onOpenChat = { GlobalChatDialog.show(this, cloudSession) }
        heroScreenView.cloudSessionProvider = { cloudSession }

        travelOverlay = ZoneTravelOverlay(this).apply { game = this@GameActivity.game; visibility = View.GONE }
        transitionShield = View(this).apply {
            visibility = View.GONE
            isClickable = true
        }
        setContentView(FrameLayout(this).apply {
            val full = FrameLayout.LayoutParams(-1, -1)
            addView(gameView, full)
            addView(factoryScreenView, FrameLayout.LayoutParams(-1, -1))
            addView(heroScreenView, FrameLayout.LayoutParams(-1, -1))
            addView(travelOverlay, FrameLayout.LayoutParams(-1, -1))
            addView(transitionShield, FrameLayout.LayoutParams(-1, -1))
            addView(startupVeil, FrameLayout.LayoutParams(-1, -1))
        })
    }

    private fun lockNavigation() {
        game.navigationLocked = true
        factoryScreenView.panelAnimating = true
    }

    private fun finishNavigation() {
        factoryScreenView.panelAnimating = false
        game.navigationLocked = false
    }

    private fun animateValue(start: Float, target: Float, durationMs: Long = 620L,
                             update: (Float) -> Unit, after: () -> Unit) {
        if (start == target) { update(target); after(); return }
        panelAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = durationMs
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { update(it.animatedValue as Float); factoryScreenView.invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { update(target); after() }
            })
            start()
        }
    }

    private fun expandFactory(target: Float) {
        if (game.navigationLocked) return
        lockNavigation()
        animateValue(factoryScreenView.panelExpansion, target,
            update = { factoryScreenView.panelExpansion = it }, after = { finishNavigation() })
    }

    private fun fadeHero(entering: Boolean, after: () -> Unit) {
        lockNavigation()
        heroTransitionRunning = true
        transitionShield.visibility = View.VISIBLE
        heroScreenView.alpha = if (entering) 0f else 1f
        heroScreenView.visibility = View.VISIBLE
        heroScreenView.invalidate()
        // Keep the destination world and its panel painted underneath the full-screen Hero.
        factoryScreenView.invalidate()
        animateValue(if (entering) 0f else 1f, if (entering) 1f else 0f, 450L,
            update = { heroScreenView.alpha = it }, after = {
                after()
                heroTransitionRunning = false
                transitionShield.visibility = View.GONE
                factoryScreenView.invalidate()
                finishNavigation()
            })
    }

    private fun showHero() {
        if (game.navigationLocked || game.heroOverlayVisible) return
        game.heroOverlayVisible = true
        Gdx.app.postRunnable { Gdx.input.inputProcessor = null }
        fadeHero(entering = true) {
            // Reset the underlying panel only after Hero has become fully opaque.
            factoryScreenView.panelExpansion = 0f
            factoryScreenView.panelOffsetY = 0f
            game.zoneScreen?.let { it.panelExpansion = 0f; it.panelOffsetY = 0f }
        }
    }

    private fun goPage(toZone: Boolean) {
        if (game.navigationLocked) return
        if (game.heroOverlayVisible) {
            game.menuZone = toZone
            fadeHero(entering = false) {
                game.heroOverlayVisible = false
                heroScreenView.visibility = View.GONE
                heroScreenView.alpha = 1f
            }
            return
        }
        if (game.menuZone == toZone) return
        lockNavigation()
        // The world, native panel, header background and navigation never switch surfaces.
        // Only the content and heading leave and enter inside their existing clips.
        animateValue(0f, 1f, 420L, update = { game.compactMenuMotion = it }, after = {
            game.menuZone = toZone
            animateValue(1f, 0f, 460L, update = { game.compactMenuMotion = it },
                after = { finishNavigation() })
        })
    }

    private fun respawnInForest() {
        if (isFinishing || isDestroyed) return
        if (game.navigationLocked) {
            afkHandler.postDelayed({ respawnInForest() }, 100L)
            return
        }
        game.heroOverlayVisible = false
        heroScreenView.visibility = View.GONE
        heroScreenView.alpha = 1f
        travelToZone(1, respawning = true)
    }

    private fun travelToZone(index: Int, respawning: Boolean = false) {
        if (game.navigationLocked || index !in 0..4 || (HeroGameState.hp <= 0 && !respawning)) return
        if (index == 3 && !HeroGameState.crystalCliffUnlocked) return
        if (index == 4 && !HeroGameState.stoneGolemUnlocked) return
        val destination = when (index) {
            0 -> ActiveZone.MINING
            2, 4 -> ActiveZone.MONSTER
            3 -> ActiveZone.CRYSTAL
            else -> ActiveZone.FOREST
        }
        val currentDest = game.zoneScreen?.currentDestinationIndex ?: when (game.activeZone) {
            ActiveZone.MINING -> 0
            ActiveZone.MONSTER -> 2
            ActiveZone.CRYSTAL -> 3
            else -> 1
        }
        if (currentDest == index && !respawning) return
        lockNavigation()
        transitionShield.visibility = View.VISIBLE
        val begin = {
            game.teleportRunning = true
            game.teleportProgress = 0f
            travelOverlay.phase = 0f
            travelOverlay.visibility = View.VISIBLE
            animateValue(0f, 0.5f, 700L, update = {
                game.teleportProgress = it; travelOverlay.phase = it; travelOverlay.invalidate()
            }, after = {
                Gdx.app.postRunnable {
                    game.zoneScreen?.selectSharedDestination(index)
                    if (respawning) game.zoneScreen?.finishRespawn()
                    game.afterSceneFrame = {
                        runOnUiThread {
                            animateValue(0.5f, 1f, 750L, update = {
                                game.teleportProgress = it; travelOverlay.phase = it; travelOverlay.invalidate()
                            }, after = {
                                game.teleportRunning = false
                                game.teleportProgress = 0f
                                travelOverlay.visibility = View.GONE
                                transitionShield.visibility = View.GONE
                                finishNavigation()
                            })
                        }
                    }
                }
            })
        }
        if (factoryScreenView.panelExpansion > 0f) {
            animateValue(factoryScreenView.panelExpansion, 0f, 350L,
                update = { factoryScreenView.panelExpansion = it }, after = { begin() })
        } else begin()
    }

    private fun intervalForAfk(focus: AfkFocus, site: AfkSite): Long {
        val power = when (focus) {
            AfkFocus.MATERIAL -> EquipmentTier.of(if (site == AfkSite.MINING) HeroGameState.equippedPickaxe?.id else HeroGameState.equippedAxe?.id).power
            AfkFocus.HUNT -> EquipmentTier.of(HeroGameState.equippedWeapon?.id).power
            AfkFocus.OFF -> 1
        }
        val base = if (focus == AfkFocus.HUNT) 10000L else if (site == AfkSite.MINING) 12000L else 15000L
        return base / power
    }

    private fun changeAfkFocus(focus: AfkFocus) {
        val site = if (game.activeZone == ActiveZone.MINING) AfkSite.MINING else afkLedger.site
        val selectedSite = if (game.activeZone == ActiveZone.FOREST) AfkSite.FOREST else site
        afkLedger.change(focus, selectedSite, System.currentTimeMillis(), intervalForAfk(focus, selectedSite)).apply()
        HeroGameState.afkFocus = focus
        saveProgress(durable = true)
        factoryScreenView.invalidate()
    }

    private fun saveProgress(durable: Boolean = false) {
        if (cloudRestorePending) return
        if (::game.isInitialized) {
            localStore.visibleZone = game.activeZone
            localStore.forestProgress = game.forestProgress
        }
        localStore.storyState = GameStory.manager.snapshot
        localStore.merchantState = GameMerchant.manager.snapshot
        localStore.save(afkLedger, durable)
    }

    private fun cloudError(error: Throwable): String = when {
        error is SupabaseCloud.CloudException && error.status == 401 -> "Sesi habis atau email/password salah. Silakan masuk lagi."
        error is SupabaseCloud.CloudException && (error.status == 409 || error.message?.contains("Save conflict") == true) ->
            "Save berubah di perangkat lain. Buka Cloud Save lagi untuk memilih versi terbaru."
        error is java.io.IOException -> "Tidak bisa terhubung. Periksa internet dan coba lagi."
        else -> error.message?.take(180) ?: "Terjadi kesalahan. Coba lagi."
    }

    private fun <T> cloudTask(work: () -> T, done: (T) -> Unit) {
        val loading = AlertDialog.Builder(this).setMessage("Menghubungkan ke Cloud Save...").setCancelable(false).create()
        loading.show()
        cloudExecutor.execute {
            val result = runCatching(work)
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    loading.dismiss()
                    result.onSuccess(done).onFailure { error ->
                        if (error is SupabaseCloud.CloudException && error.status == 401) {
                            cloudSession = null
                            authStore.clearSession()
                        }
                        AlertDialog.Builder(this).setTitle("Cloud Save").setMessage(cloudError(error)).setPositiveButton("OK", null).show()
                    }
                }
            }
        }
    }

    private fun openCloudAccount() {
        val session = cloudSession
        if (session != null) { showCloudOptions(session); return }
        if (localStore.hasRestoreBackup()) {
            AlertDialog.Builder(this).setTitle("Cloud Save")
                .setItems(arrayOf("Masuk atau daftar", "Pulihkan cadangan perangkat")) { _, which ->
                    if (which == 0) showCloudLogin() else confirmLocalRecovery()
                }.setNegativeButton("Tutup", null).show()
        } else showCloudLogin()
    }

    private fun showCloudLogin() {
        val padding = (20 * resources.displayMetrics.density).toInt()
        val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(padding, padding, padding, 0) }
        val email = EditText(this).apply { hint = "Email"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS }
        val password = EditText(this).apply { hint = "Password"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        fields.addView(email); fields.addView(password)
        val dialog = AlertDialog.Builder(this).setTitle("Akun GearWorks").setMessage("Masuk atau daftar untuk menyimpan progres ke cloud.")
            .setView(fields).setNegativeButton("Batal", null).setPositiveButton("Masuk", null).setNeutralButton("Daftar", null).create()
        dialog.setOnShowListener {
            fun authenticate(register: Boolean) {
                val address = email.text.toString().trim(); val pass = password.text.toString()
                if (address.isBlank() || pass.isBlank()) { Toast.makeText(this, "Isi email dan password dulu", Toast.LENGTH_SHORT).show(); return }
                dialog.dismiss()
                if (register) cloudTask({ cloudApi.signUp(address, pass) }) { result ->
                    val signedIn = result.session
                    if (signedIn != null) {
                        cloudSession = signedIn
                        authStore.save(signedIn)
                        showCloudOptions(signedIn)
                    } else {
                        AlertDialog.Builder(this).setTitle("Akun GearWorks")
                            .setMessage("Periksa email untuk verifikasi, lalu masuk.")
                            .setPositiveButton("OK", null).show()
                    }
                } else cloudTask({ cloudApi.signIn(address, pass) }) { signedIn ->
                    cloudSession = signedIn
                    authStore.save(signedIn)
                    showCloudOptions(signedIn)
                }
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { authenticate(false) }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { authenticate(true) }
        }
        dialog.show()
    }

    private fun showCloudOptions(session: SupabaseCloud.Session) {
        cloudTask({ cloudApi.read(session) }) { backup ->
            val actions = buildList {
                add("Simpan progres ke cloud")
                if (backup != null) add("Ambil progres dari cloud")
                if (localStore.hasRestoreBackup()) add("Pulihkan cadangan perangkat")
                add("Keluar akun")
            }.toTypedArray()
            val status = if (backup == null) "Belum ada save di cloud." else "Ada save di cloud (versi ${backup.revision})."
            AlertDialog.Builder(this).setTitle("Cloud Save � $status").setItems(actions) { _, which ->
                when (actions[which]) {
                    "Simpan progres ke cloud" -> {
                        val note = if (backup == null) "Simpan progres perangkat ini ke akun?" else "Save cloud versi ${backup.revision} akan diganti dengan progres perangkat ini. Lanjut?"
                        AlertDialog.Builder(this).setTitle("Simpan ke cloud").setMessage(note).setNegativeButton("Batal", null)
                            .setPositiveButton("Simpan") { _, _ ->
                                saveProgress(durable = true)
                                val snapshot = JSONObject(localStore.exportCloudSnapshot())
                                cloudTask({ cloudApi.write(session, snapshot, backup?.revision ?: 0L) }) {
                                    Toast.makeText(this, "Progres tersimpan di cloud", Toast.LENGTH_LONG).show()
                                }
                            }.show()
                    }
                    "Ambil progres dari cloud" -> if (backup != null) {
                        AlertDialog.Builder(this).setTitle("Ambil dari cloud")
                            .setMessage("Progres perangkat ini akan diganti dengan save cloud versi ${backup.revision}. Salinan lokal sebelumnya disimpan. Lanjut?")
                            .setNegativeButton("Batal", null).setPositiveButton("Ambil") { _, _ ->
                                cloudTask({
                                    val latest = cloudApi.read(session) ?: error("Save cloud sudah tidak ada")
                                    check(latest.revision == backup.revision) { "Save berubah di perangkat lain. Buka Cloud Save lagi." }
                                    val raw = latest.snapshot.toString(); localStore.validateCloudSnapshot(raw); raw
                                }) { raw ->
                                    restartWithRestoredSave { localStore.importCloudSnapshot(raw) }
                                }
                            }.show()
                    }
                    "Pulihkan cadangan perangkat" -> confirmLocalRecovery()
                    else -> {
                        cloudSession = null
                        authStore.signOut()
                        Toast.makeText(this, "Keluar dari akun", Toast.LENGTH_SHORT).show()
                    }
                }
            }.setNegativeButton("Tutup", null).show()
        }
    }

    private fun confirmLocalRecovery() {
        AlertDialog.Builder(this).setTitle("Pulihkan cadangan perangkat")
            .setMessage("Gunakan progres perangkat sebelum pemulihan terakhir? Progres saat ini akan disimpan sebagai cadangan.")
            .setNegativeButton("Batal", null).setPositiveButton("Pulihkan") { _, _ ->
                restartWithRestoredSave { localStore.restorePreviousLocalBackup() }
            }.show()
    }

    private fun restartWithRestoredSave(restore: () -> Unit) {
        try {
            cloudRestorePending = true
            afkHandler.removeCallbacks(afkTick)
            restore()
            Toast.makeText(this, "Save dimuat. Game dibuka ulang.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
        } catch (error: Exception) {
            cloudRestorePending = false
            afkHandler.postDelayed(afkTick, 1000L)
            AlertDialog.Builder(this).setTitle("Cloud Save").setMessage(cloudError(error)).setPositiveButton("OK", null).show()
        }
    }

    override fun onResume() {
        super.onResume()
        OnlineService.startPresenceHeartbeat(
            sessionProvider = { cloudSession },
            zoneProvider = { game.activeZone.name }
        )
        if (::authStore.isInitialized) refreshCloudSessionIfNeeded()
        if (::afkLedger.isInitialized) {
            afkHandler.removeCallbacks(afkTick)
            afkLedger.settle(System.currentTimeMillis()).apply()
            saveProgress()
            afkHandler.postDelayed(afkTick, 1000L)
        }
    }

    /** Refresh token cloud di background supaya sesi yang diingat tetap valid. */
    private fun refreshCloudSessionIfNeeded() {
        val session = cloudSession ?: return
        if (!session.isExpired() || session.refreshToken.isNullOrBlank()) return
        if (sessionRefreshInFlight) return
        sessionRefreshInFlight = true
        cloudExecutor.execute {
            val result = runCatching { cloudApi.refresh(session) }
            runOnUiThread {
                sessionRefreshInFlight = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                result.onSuccess { refreshed ->
                    cloudSession = refreshed
                    authStore.save(refreshed)
                }.onFailure { error ->
                    // Token benar-benar ditolak: paksa login ulang saat app dibuka berikutnya.
                    // Kegagalan jaringan tidak menghapus sesi lokal.
                    if (error is SupabaseCloud.CloudException &&
                        (error.status == 400 || error.status == 401)) {
                        cloudSession = null
                        authStore.clearSession()
                    }
                }
            }
        }
    }

    override fun onPause() {
        OnlineService.stopPresenceHeartbeat()
        afkHandler.removeCallbacks(afkTick)
        if (::afkLedger.isInitialized) {
            afkLedger.settle(System.currentTimeMillis()).apply()
            localStore.visibleZone = game.activeZone
            saveProgress(durable = true)
        }
        super.onPause()
    }

    override fun onDestroy() {
        OnlineService.stopPresenceHeartbeat()
        afkHandler.removeCallbacks(afkTick)
        cloudExecutor.shutdownNow()
        panelAnimator?.removeAllListeners()
        panelAnimator?.cancel()
        super.onDestroy()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        when {
            game.heroOverlayVisible -> goPage(false)
            factoryScreenView.panelExpansion > 0f -> expandFactory(0f)
            game.menuZone -> goPage(false)
            else -> super.onBackPressed()
        }
    }
}