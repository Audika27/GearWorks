package com.Gearworks.game

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudSnapshotTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "gearworks_cloud_snapshot_test"
    @Before fun setup() { context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit(); HeroGameState.resetToDefault() }
    @After fun cleanup() { context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit(); HeroGameState.resetToDefault() }

    @Test fun invalidCloudDataNeverReplacesLocalSave() {
        val store = LocalGameStore(context, name)
        HeroGameState.coins = 77; store.factoryProgress.levels[3] = 4
        store.save(AfkLedger(settledAt = 1000), durable = true)
        val original = store.exportCloudSnapshot()
        val invalid = JSONObject(original).apply { getJSONObject("stats").put("maxHp", 0) }.toString()
        try { store.importCloudSnapshot(invalid); fail("Invalid save accepted") } catch (_: IllegalArgumentException) {}
        assertEquals(original, store.exportCloudSnapshot())
        assertEquals(4, store.factoryProgress.levels[3])
    }
    @Test fun cloudImportRestoresEquipmentAndMachinesAndKeepsLocalBackup() {
        val store = LocalGameStore(context, name)
        HeroGameState.coins = 77; store.factoryProgress.levels[3] = 4
        store.save(AfkLedger(settledAt = 1000), durable = true)
        val before = store.exportCloudSnapshot()
        val cloud = JSONObject(before).apply { getJSONObject("stats").put("coins", 123); getJSONObject("factory").put("conveyor", 7) }.toString()
        store.importCloudSnapshot(cloud)
        assertEquals(before, context.getSharedPreferences(name, Context.MODE_PRIVATE).getString("before_cloud_restore", null))
        val reopened = LocalGameStore(context, name)
        reopened.restore(1000)
        assertEquals(123, HeroGameState.coins)
        assertEquals(7, reopened.factoryProgress.levels[3])
    }
    @Test fun previousLocalBackupCanBeRestoredAfterCloudImport() {
        val store = LocalGameStore(context, name)
        HeroGameState.coins = 77; store.save(AfkLedger(settledAt = 1000), durable = true)
        val previous = store.exportCloudSnapshot()
        val cloud = JSONObject(previous).apply { getJSONObject("stats").put("coins", 123) }.toString()
        store.importCloudSnapshot(cloud)
        assertTrue(store.hasRestoreBackup())
        store.restorePreviousLocalBackup()
        assertEquals(previous, store.exportCloudSnapshot())
        assertEquals(cloud, context.getSharedPreferences(name, Context.MODE_PRIVATE).getString("before_cloud_restore", null))
    }
}
