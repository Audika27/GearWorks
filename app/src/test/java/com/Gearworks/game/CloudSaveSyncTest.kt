package com.Gearworks.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class CloudSaveSyncTest {

    private class FakeCloudApi : CloudSaveApi {
        var cloudSnapshot: CloudSaveSnapshot? = null
        var writeHandler: ((SupabaseCloud.Session, String, Long) -> Long)? = null
        var readHandler: ((SupabaseCloud.Session) -> CloudSaveSnapshot?)? = null
        var refreshHandler: ((SupabaseCloud.Session) -> SupabaseCloud.Session)? = null

        var writeCalls = 0
        var readCalls = 0
        var refreshCalls = 0

        override fun read(session: SupabaseCloud.Session): CloudSaveSnapshot? {
            readCalls++
            readHandler?.let { return it(session) }
            return cloudSnapshot
        }

        override fun write(session: SupabaseCloud.Session, raw: String, expectedRevision: Long): Long {
            writeCalls++
            writeHandler?.let { return it(session, raw, expectedRevision) }
            val newRev = if (expectedRevision <= 0L) 1L else expectedRevision + 1L
            cloudSnapshot = CloudSaveSnapshot(raw, newRev)
            return newRev
        }

        override fun refresh(session: SupabaseCloud.Session): SupabaseCloud.Session {
            refreshCalls++
            refreshHandler?.let { return it(session) }
            return session.copy(token = "refreshed_token")
        }
    }

    private val dummySession = SupabaseCloud.Session(
        token = "test_token",
        userId = "user_123",
        refreshToken = "refresh_123",
        email = "hero@gearworks.com"
    )

    @Test
    fun resolveLoadWhenCloudRevisionDiffers() {
        val api = FakeCloudApi().apply {
            cloudSnapshot = CloudSaveSnapshot(raw = "{\"version\":3,\"coins\":999}", revision = 5L)
        }
        var localRevision = 2L
        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { dummySession },
            snapshotProvider = { "{\"version\":3,\"coins\":100}" },
            localRevisionProvider = { localRevision },
            saveLocalRevision = { localRevision = it }
        )

        val result = sync.resolve()

        assertTrue(result is CloudResolveResult.Load)
        val loadResult = result as CloudResolveResult.Load
        assertEquals("{\"version\":3,\"coins\":999}", loadResult.raw)
        assertEquals(5L, loadResult.revision)
        assertTrue(sync.cloudReady)
    }

    @Test
    fun resolveUpToDateWhenRevisionsMatch() {
        val api = FakeCloudApi().apply {
            cloudSnapshot = CloudSaveSnapshot(raw = "{\"version\":3,\"coins\":100}", revision = 3L)
        }
        var localRevision = 3L
        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { dummySession },
            snapshotProvider = { "{\"version\":3,\"coins\":100}" },
            localRevisionProvider = { localRevision },
            saveLocalRevision = { localRevision = it }
        )

        val result = sync.resolve()

        assertEquals(CloudResolveResult.UpToDate, result)
        assertTrue(sync.cloudReady)
        assertTrue(sync.currentState is CloudSyncState.Synced)
    }

    @Test
    fun resolveCreateWhenCloudIsEmpty() {
        val api = FakeCloudApi().apply {
            cloudSnapshot = null
        }
        var localRevision = 0L
        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { dummySession },
            snapshotProvider = { "{\"version\":3,\"first\":true}" },
            localRevisionProvider = { localRevision },
            saveLocalRevision = { localRevision = it }
        )

        val result = sync.resolve()

        assertEquals(CloudResolveResult.Created, result)
        assertEquals(1, api.writeCalls)
        assertEquals(1L, localRevision)
        assertTrue(sync.cloudReady)
        assertTrue(sync.currentState is CloudSyncState.Synced)
    }

    @Test
    fun resolveNoSessionReturnsNoSession() {
        val api = FakeCloudApi()
        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { null },
            snapshotProvider = { "{}" },
            localRevisionProvider = { 0L },
            saveLocalRevision = {}
        )

        val result = sync.resolve()

        assertEquals(CloudResolveResult.NoSession, result)
        assertEquals(CloudSyncState.AuthRequired, sync.currentState)
    }

    @Test
    fun resolveNetworkFailureReturnsFailed() {
        val api = FakeCloudApi().apply {
            readHandler = { throw IOException("Connection reset") }
        }
        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { dummySession },
            snapshotProvider = { "{}" },
            localRevisionProvider = { 0L },
            saveLocalRevision = {}
        )

        val result = sync.resolve()

        assertTrue(result is CloudResolveResult.Failed)
        assertEquals("Connection reset", (result as CloudResolveResult.Failed).error.message)
    }

    @Test
    fun autoSyncRespectsThirtySecondInterval() {
        var currentTime = 100_000L
        val api = FakeCloudApi()
        var localRevision = 1L

        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { dummySession },
            snapshotProvider = { "{\"version\":3}" },
            localRevisionProvider = { localRevision },
            saveLocalRevision = { localRevision = it },
            now = { currentTime },
            syncIntervalMillis = 30_000L
        )

        sync.cloudReady = true
        sync.lastSyncTime = currentTime
        sync.markDirty()

        // 10s passed -> should not sync yet
        currentTime += 10_000L
        sync.tick()
        assertEquals(0, api.writeCalls)
        assertTrue(sync.isDirty)

        // 20s more passed (total 30s) -> should sync
        currentTime += 20_000L
        sync.tick()
        assertEquals(1, api.writeCalls)
        assertFalse(sync.isDirty)
        assertTrue(sync.currentState is CloudSyncState.Synced)
    }

    @Test
    fun flushSyncsImmediatelyRegardlessOfInterval() {
        var currentTime = 50_000L
        val api = FakeCloudApi()
        var localRevision = 1L

        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { dummySession },
            snapshotProvider = { "{\"version\":3}" },
            localRevisionProvider = { localRevision },
            saveLocalRevision = { localRevision = it },
            now = { currentTime },
            syncIntervalMillis = 30_000L
        )

        sync.cloudReady = true
        sync.lastSyncTime = currentTime
        sync.markDirty()

        // Only 5s passed, but flush() must sync immediately
        currentTime += 5_000L
        sync.flush()

        assertEquals(1, api.writeCalls)
        assertFalse(sync.isDirty)
        assertTrue(sync.currentState is CloudSyncState.Synced)
    }

    @Test
    fun offlineFailureKeepsDirtyAndRetriesOnNextTick() {
        var currentTime = 100_000L
        var networkWorking = false
        val api = FakeCloudApi().apply {
            writeHandler = { _, _, expected ->
                if (!networkWorking) throw IOException("No internet connection")
                if (expected <= 0L) 1L else expected + 1L
            }
        }
        var localRevision = 1L

        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { dummySession },
            snapshotProvider = { "{\"version\":3}" },
            localRevisionProvider = { localRevision },
            saveLocalRevision = { localRevision = it },
            now = { currentTime },
            syncIntervalMillis = 30_000L
        )

        sync.cloudReady = true
        sync.lastSyncTime = currentTime - 30_000L // eligible for sync
        sync.markDirty()

        // Attempt tick while offline
        sync.tick()
        assertEquals(CloudSyncState.Offline, sync.currentState)
        assertTrue(sync.isDirty)

        // Network restored -> next tick attempts again
        networkWorking = true
        currentTime += 1_000L
        sync.tick()

        assertEquals(CloudSyncState.Synced(currentTime), sync.currentState)
        assertFalse(sync.isDirty)
        assertEquals(2L, localRevision)
    }

    @Test
    fun conflictDoesNotOverwriteAndStopsSync() {
        val api = FakeCloudApi().apply {
            writeHandler = { _, _, _ ->
                throw SupabaseCloud.CloudException(409, "Save conflict: retrieve the latest revision")
            }
        }
        var localRevision = 2L

        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { dummySession },
            snapshotProvider = { "{\"version\":3}" },
            localRevisionProvider = { localRevision },
            saveLocalRevision = { localRevision = it }
        )

        sync.cloudReady = true
        sync.lastSyncTime = 0L
        sync.markDirty()

        sync.flush()

        assertEquals(CloudSyncState.Conflict, sync.currentState)
        assertEquals(1, api.writeCalls)

        // Subsequent ticks or flushes must not attempt writes
        sync.tick()
        sync.flush()
        assertEquals(1, api.writeCalls)
    }

    @Test
    fun unauthorizedTriggersRefreshAndRetries() {
        var currentSession = dummySession
        var sessionUpdated: SupabaseCloud.Session? = null
        var failFirstWrite = true

        val api = FakeCloudApi().apply {
            writeHandler = { session, _, expected ->
                if (failFirstWrite) {
                    failFirstWrite = false
                    throw SupabaseCloud.CloudException(401, "JWT expired")
                }
                if (expected <= 0L) 1L else expected + 1L
            }
            refreshHandler = { session ->
                session.copy(token = "new_refreshed_token")
            }
        }
        var localRevision = 1L

        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { currentSession },
            snapshotProvider = { "{\"version\":3}" },
            localRevisionProvider = { localRevision },
            saveLocalRevision = { localRevision = it },
            onSessionChanged = { sessionUpdated = it; if (it != null) currentSession = it }
        )

        sync.cloudReady = true
        sync.markDirty()

        sync.flush()

        assertEquals(1, api.refreshCalls)
        assertEquals(2, api.writeCalls)
        assertEquals("new_refreshed_token", sessionUpdated?.token)
        assertTrue(sync.currentState is CloudSyncState.Synced)
        assertFalse(sync.isDirty)
    }

    @Test
    fun unauthorizedRefreshFailureSetsAuthRequired() {
        val api = FakeCloudApi().apply {
            writeHandler = { _, _, _ ->
                throw SupabaseCloud.CloudException(401, "JWT expired")
            }
            refreshHandler = { _ ->
                throw SupabaseCloud.CloudException(401, "Refresh token revoked")
            }
        }
        var sessionCleared = false

        val sync = CloudSaveSync(
            api = api,
            sessionProvider = { dummySession },
            snapshotProvider = { "{\"version\":3}" },
            localRevisionProvider = { 1L },
            saveLocalRevision = {},
            onSessionChanged = { if (it == null) sessionCleared = true }
        )

        sync.cloudReady = true
        sync.markDirty()

        sync.flush()

        assertEquals(CloudSyncState.AuthRequired, sync.currentState)
        assertTrue(sessionCleared)
    }
}
