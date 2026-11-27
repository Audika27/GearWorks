package com.Gearworks.game

import android.animation.Animator
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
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
    private lateinit var cloudSaveSync: CloudSaveSync
    private var cloudResolveDialog: AlertDialog? = null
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
            if (::cloudSaveSync.isInitialized) {
                cloudSaveSync.tick()
            }
            HeroGameState.updateRegen(1f)
            factoryScreenView.invalidate()
            afkHandler.postDelayed(this, 1000L)
        }
    }
    private var panelAnimator: ValueAnimator? = null
    private var heroTransitionRunning = false
    private lateinit var transitionShield: View
    private lateinit var travelOverlay: ZoneTravelOverlay
    private lateinit var storyOverlay: StoryOverlayView

    private companion object {
        /**
         * User id yang terakhir memuat GameActivity di proses ini.
         * Dipakai untuk mendeteksi ganti akun tanpa proses app mati, supaya
         * state singleton HeroGameState tidak diwariskan ke akun berikutnya.
         */
        @Volatile private var lastLoadedUserId: String? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val config = AndroidApplicationConfiguration().apply {
            useImmersiveMode = true
            useGL30 = false
            useAccelerometer = false
            useCompass = false
        }
        authStore = AuthSessionStore(this)
        val session = authStore.load()
        if (session == null) {
            OnlineService.currentUserId = null
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
            return
        }
        cloudSession = session
        OnlineService.currentUserId = session.userId
        val isAccountSwitch = lastLoadedUserId != null && lastLoadedUserId != session.userId
        lastLoadedUserId = session.userId
        val userPrefsName = "gearworks_local_${session.userId}"
        migrateLegacyLocalSaveIfNeeded(userPrefsName)
        localStore = LocalGameStore(this, preferencesName = userPrefsName)
        if (isAccountSwitch) {
            // Logout/login tanpa mematikan proses: reset state global dulu agar
            // akun baru tidak mewarisi level, koin, gear, atau progress akun lama.
            HeroGameState.resetToDefault()
        }
        HeroGameState.playerName = authStore.savedPlayerName()
        refreshCloudSessionIfNeeded()
        cloudSaveSync = CloudSaveSync(
            api = SupabaseCloudSaveApi(cloudApi),
            sessionProvider = { authStore.load() },
            snapshotProvider = { localStore.exportCloudSnapshot() },
            localRevisionProvider = { localStore.lastCloudRevision },
            saveLocalRevision = { localStore.lastCloudRevision = it },
            onSessionChanged = { updatedSession ->
                cloudSession = updatedSession
                OnlineService.currentUserId = updatedSession?.userId
                if (updatedSession != null) {
                    authStore.save(updatedSession)
                } else {
                    authStore.clearSession()
                }
            },
            onStateChanged = { state ->
                runOnUiThread {
                    if (state is CloudSyncState.AuthRequired && !isFinishing && !isDestroyed) {
                        Toast.makeText(this, "Sesi akun berakhir. Silakan masuk lagi.", Toast.LENGTH_LONG).show()
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                        finish()
                    }
                }
            },
            executor = cloudExecutor
        )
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
                // Prologue VN menggantikan PrologueDialog lama. Scene ini
                // otomatis lanjut ke ch1_intro lewat nextSceneId.
                GameStory.director.startScene("prologue_awakening", force = true)
            } else {
                // Save lama belum punya seenScenes: beri kesempatan sekali
                // untuk melihat intro VN chapter yang sedang aktif.
                GameStory.manager.activeChapter?.let { chapter ->
                    GameStory.director.onChapterStart(chapter.chapterNumber)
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
        game.onOpenQuest = {
            runOnUiThread {
                if (::storyOverlay.isInitialized && storyOverlay.isShowing) return@runOnUiThread
                StoryDialog.show(this)
            }
        }
        game.onOpenZone2Portal = { runOnUiThread { ZonePortalDialog.show(this) } }
        game.onOpenMerchant = {
            runOnUiThread {
                if (GameStory.isMerchantUnlocked) {
                    MerchantDialog.show(this)
                } else {
                    Toast.makeText(this, "Selesaikan Bab 2 untuk membuka Toko Merchant Barnaby!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        factoryScreenView.onClose = {
            expandFactory(if (factoryScreenView.panelExpansion < 0.5f) 1f else 0f)
        }
        factoryScreenView.onNavigateHero = { showHero() }
        factoryScreenView.onNavigateZone = { goPage(true) }
        heroScreenView.onCloudAccount = { openAccountDialog() }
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
        storyOverlay = StoryOverlayView(this).apply {
            director = GameStory.director
            visibility = View.GONE
        }
        GameStory.director.onSceneStarted = { scene ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                storyOverlay.showScene(scene)
            }
        }
        GameStory.director.onBeat = { beat ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                storyOverlay.showBeat(beat)
            }
        }
        GameStory.director.onSceneEnded = { scene ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                storyOverlay.hideOverlay()
                if (scene.id == "prologue_awakening") {
                    localStore.hasSeenPrologue = true
                }
                saveProgress(durable = true)
                if (scene.id == "ch1_outro") {
                    // Teaser Chapter 2 selesai: tampilkan quest chapter baru.
                    afkHandler.postDelayed({
                        if (!isFinishing && !isDestroyed) StoryDialog.show(this)
                    }, 500L)
                }
            }
        }
        GameStory.director.onStateChanged = {
            runOnUiThread {
                if (!isFinishing && !isDestroyed && !cloudRestorePending) saveProgress()
            }
        }
        GameStory.director.attach()
        setContentView(FrameLayout(this).apply {
            val full = FrameLayout.LayoutParams(-1, -1)
            addView(gameView, full)
            addView(factoryScreenView, FrameLayout.LayoutParams(-1, -1))
            addView(heroScreenView, FrameLayout.LayoutParams(-1, -1))
            addView(travelOverlay, FrameLayout.LayoutParams(-1, -1))
            addView(transitionShield, FrameLayout.LayoutParams(-1, -1))
            addView(storyOverlay, FrameLayout.LayoutParams(-1, -1))
            addView(startupVeil, FrameLayout.LayoutParams(-1, -1))
        })
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) {
                handleBackAction()
            }
        }
        startResolveCloudSave()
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
        if (::storyOverlay.isInitialized && storyOverlay.isShowing) return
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
        if (::storyOverlay.isInitialized && storyOverlay.isShowing) return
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
        if (::storyOverlay.isInitialized && storyOverlay.isShowing) return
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
        if (::storyOverlay.isInitialized && storyOverlay.isShowing) return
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
        if (::cloudSaveSync.isInitialized) {
            cloudSaveSync.markDirty()
        }
        if (durable) {
            OnlineService.syncLeaderboardStats(cloudSession)
        }
    }

    private fun migrateLegacyLocalSaveIfNeeded(userPrefsName: String) {
        val userPrefs = getSharedPreferences(userPrefsName, Context.MODE_PRIVATE)
        if (!userPrefs.contains("snapshot")) {
            val legacyPrefs = getSharedPreferences("gearworks_local_progress", Context.MODE_PRIVATE)
            val legacySnapshot = legacyPrefs.getString("snapshot", null)
            if (legacySnapshot != null) {
                val editor = userPrefs.edit()
                legacyPrefs.all.forEach { (key, value) ->
                    when (value) {
                        is String -> editor.putString(key, value)
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                    }
                }
                editor.commit()
                // Migrasi hanya sekali: setelah tersalin, hapus prefs legacy supaya
                // akun berikutnya di device ini tidak mewarisi save akun pertama.
                legacyPrefs.edit().clear().apply()
            }
        }
    }

    private fun startResolveCloudSave() {
        if (cloudRestorePending) return
        val dialog = AlertDialog.Builder(this)
            .setMessage("Menyinkronkan save akun...")
            .setCancelable(false)
            .create()
        dialog.show()
        cloudResolveDialog = dialog

        cloudExecutor.execute {
            val result = cloudSaveSync.resolve()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dialog.dismiss()
                cloudResolveDialog = null
                handleResolveResult(result)
            }
        }
    }

    private fun handleResolveResult(result: CloudResolveResult) {
        when (result) {
            is CloudResolveResult.Load -> {
                localStore.importCloudSnapshot(result.raw)
                localStore.lastCloudRevision = result.revision
                val importedName = runCatching { JSONObject(result.raw).optString("playerName", "") }.getOrNull()
                if (!importedName.isNullOrBlank()) {
                    HeroGameState.playerName = importedName
                    authStore.setPlayerName(importedName)
                }
                restartWithRestoredSave { }
            }
            is CloudResolveResult.UpToDate, is CloudResolveResult.Created -> {
                saveProgress()
            }
            is CloudResolveResult.NoSession -> {
                OnlineService.currentUserId = null
                authStore.signOut()
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                finish()
            }
            is CloudResolveResult.Failed -> {
                if (cloudSaveSync.currentState == CloudSyncState.AuthRequired) {
                    Toast.makeText(this, "Sesi akun tidak valid. Silakan masuk lagi.", Toast.LENGTH_LONG).show()
                    OnlineService.currentUserId = null
                    authStore.signOut()
                    startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    finish()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("Sinkronisasi Akun")
                        .setMessage("Butuh internet untuk memuat save akun.")
                        .setCancelable(false)
                        .setPositiveButton("Coba lagi") { _, _ ->
                            startResolveCloudSave()
                        }
                        .setNegativeButton("Keluar") { _, _ ->
                            finishAffinity()
                        }
                        .show()
                }
            }
        }
    }

    private fun openAccountDialog() {
        val email = authStore.savedEmail() ?: "Pemain"
        AccountDialog.show(
            context = this,
            email = email,
            syncState = cloudSaveSync.currentState,
            cloudRevision = localStore.lastCloudRevision,
            onSignOutRequested = { confirmSignOut() }
        )
    }

    private fun confirmSignOut() {
        AlertDialog.Builder(this)
            .setTitle("Keluar akun")
            .setMessage("Apakah kamu yakin ingin keluar dari akun ini? Kamu akan kembali ke layar login.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Keluar") { _, _ ->
                cloudSaveSync.cloudReady = false
                OnlineService.currentUserId = null
                authStore.signOut()
                Toast.makeText(this, "Keluar dari akun", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                finish()
            }
            .show()
    }

    private fun restartWithRestoredSave(restore: () -> Unit) {
        try {
            cloudRestorePending = true
            afkHandler.removeCallbacks(afkTick)
            restore()
            Toast.makeText(this, "Save akun dimuat. Game dibuka ulang.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
        } catch (error: Exception) {
            cloudRestorePending = false
            afkHandler.postDelayed(afkTick, 1000L)
            AlertDialog.Builder(this).setTitle("Sinkronisasi Akun").setMessage(error.message ?: "Gagal memuat save").setPositiveButton("OK", null).show()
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
                        OnlineService.currentUserId = null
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
        if (::cloudSaveSync.isInitialized) {
            cloudSaveSync.flush()
        }
        super.onPause()
    }

    override fun onDestroy() {
        GameStory.director.detach()
        GameStory.director.onSceneStarted = null
        GameStory.director.onBeat = null
        GameStory.director.onSceneEnded = null
        GameStory.director.onStateChanged = null
        cloudResolveDialog?.dismiss()
        OnlineService.stopPresenceHeartbeat()
        afkHandler.removeCallbacks(afkTick)
        cloudExecutor.shutdown()
        runCatching { cloudExecutor.awaitTermination(2, TimeUnit.SECONDS) }
        panelAnimator?.removeAllListeners()
        panelAnimator?.cancel()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            handleBackAction()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            handleBackAction()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun handleBackAction() {
        runOnUiThread {
            when {
                ::storyOverlay.isInitialized && storyOverlay.isShowing -> Unit
                game.heroOverlayVisible -> goPage(false)
                factoryScreenView.panelExpansion > 0f -> expandFactory(0f)
                game.menuZone -> goPage(false)
                else -> showExitConfirmationDialog()
            }
        }
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        handleBackAction()
    }

    private fun showExitConfirmationDialog() {
        AlertDialog.Builder(this)
            .setTitle("Keluar Game")
            .setMessage("Apakah kamu yakin ingin keluar dari GearWorks?")
            .setPositiveButton("Ya") { _, _ -> finishAffinity() }
            .setNegativeButton("Batal", null)
            .show()
    }
}