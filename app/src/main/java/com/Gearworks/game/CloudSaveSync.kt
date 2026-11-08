package com.Gearworks.game

import org.json.JSONObject
import java.io.IOException
import java.net.SocketException
import java.net.UnknownHostException
import java.util.concurrent.Executor

interface CloudSaveApi {
    fun read(session: SupabaseCloud.Session): CloudSaveSnapshot?
    fun write(session: SupabaseCloud.Session, raw: String, expectedRevision: Long): Long
    fun refresh(session: SupabaseCloud.Session): SupabaseCloud.Session
}

data class CloudSaveSnapshot(
    val raw: String,
    val revision: Long
)

sealed class CloudResolveResult {
    data class Load(val raw: String, val revision: Long) : CloudResolveResult()
    object UpToDate : CloudResolveResult()
    object Created : CloudResolveResult()
    object NoSession : CloudResolveResult()
    data class Failed(val error: Throwable) : CloudResolveResult()
}

sealed class CloudSyncState {
    object Idle : CloudSyncState()
    object Syncing : CloudSyncState()
    data class Synced(val at: Long) : CloudSyncState()
    object Offline : CloudSyncState()
    object AuthRequired : CloudSyncState()
    object Conflict : CloudSyncState()
}

class SupabaseCloudSaveApi(
    private val api: SupabaseCloud = SupabaseCloud()
) : CloudSaveApi {
    override fun read(session: SupabaseCloud.Session): CloudSaveSnapshot? {
        val backup = api.read(session) ?: return null
        return CloudSaveSnapshot(
            raw = backup.snapshot.toString(),
            revision = backup.revision
        )
    }

    override fun write(session: SupabaseCloud.Session, raw: String, expectedRevision: Long): Long {
        val json = JSONObject(raw)
        api.write(session, json, expectedRevision)
        return if (expectedRevision <= 0L) 1L else expectedRevision + 1L
    }

    override fun refresh(session: SupabaseCloud.Session): SupabaseCloud.Session {
        return api.refresh(session)
    }
}

class CloudSaveSync(
    val api: CloudSaveApi,
    val sessionProvider: () -> SupabaseCloud.Session?,
    val snapshotProvider: () -> String,
    val localRevisionProvider: () -> Long,
    val saveLocalRevision: (Long) -> Unit,
    val onSessionChanged: ((SupabaseCloud.Session?) -> Unit)? = null,
    val onStateChanged: ((CloudSyncState) -> Unit)? = null,
    val now: () -> Long = { System.currentTimeMillis() },
    val syncIntervalMillis: Long = 30_000L,
    val executor: Executor = Executor { it.run() }
) {
    var cloudReady: Boolean = false
    var isDirty: Boolean = false
        internal set
    var lastSyncTime: Long = 0L

    var currentState: CloudSyncState = CloudSyncState.Idle
        internal set(value) {
            field = value
            onStateChanged?.invoke(value)
        }

    fun markDirty() {
        if (cloudReady) {
            isDirty = true
        }
    }

    /**
     * Menyinkronkan save saat pemain masuk game.
     * Harus dipanggil pada background thread karena melakukan blocking network call.
     */
    fun resolve(): CloudResolveResult {
        var session = sessionProvider() ?: run {
            currentState = CloudSyncState.AuthRequired
            return CloudResolveResult.NoSession
        }

        val cloudSnapshot = try {
            api.read(session)
        } catch (e: Throwable) {
            if (isUnauthorized(e)) {
                val refreshed = try {
                    api.refresh(session)
                } catch (refreshErr: Throwable) {
                    onSessionChanged?.invoke(null)
                    currentState = CloudSyncState.AuthRequired
                    return CloudResolveResult.Failed(refreshErr)
                }
                session = refreshed
                onSessionChanged?.invoke(refreshed)
                try {
                    api.read(refreshed)
                } catch (retryErr: Throwable) {
                    if (isUnauthorized(retryErr)) {
                        onSessionChanged?.invoke(null)
                        currentState = CloudSyncState.AuthRequired
                    }
                    return CloudResolveResult.Failed(retryErr)
                }
            } else {
                return CloudResolveResult.Failed(e)
            }
        }

        if (cloudSnapshot == null) {
            // Cloud kosong -> upload save lokal sebagai revision 1
            val raw = snapshotProvider()
            return try {
                val newRevision = api.write(session, raw, 0L)
                saveLocalRevision(newRevision)
                lastSyncTime = now()
                isDirty = false
                cloudReady = true
                currentState = CloudSyncState.Synced(lastSyncTime)
                CloudResolveResult.Created
            } catch (e: Throwable) {
                if (isUnauthorized(e)) {
                    currentState = CloudSyncState.AuthRequired
                }
                CloudResolveResult.Failed(e)
            }
        } else {
            val localRevision = localRevisionProvider()
            if (cloudSnapshot.revision != localRevision) {
                cloudReady = true
                return CloudResolveResult.Load(cloudSnapshot.raw, cloudSnapshot.revision)
            } else {
                lastSyncTime = now()
                isDirty = false
                cloudReady = true
                currentState = CloudSyncState.Synced(lastSyncTime)
                return CloudResolveResult.UpToDate
            }
        }
    }

    fun tick() {
        if (!cloudReady || !isDirty) return
        if (currentState == CloudSyncState.Conflict) return
        if (now() - lastSyncTime < syncIntervalMillis) return
        executor.execute { doSync() }
    }

    fun flush() {
        if (!cloudReady || !isDirty) return
        if (currentState == CloudSyncState.Conflict) return
        executor.execute { doSync() }
    }

    private fun doSync() {
        synchronized(this) {
            if (!cloudReady || !isDirty) return
            var session = sessionProvider() ?: run {
                currentState = CloudSyncState.AuthRequired
                return
            }
            if (currentState == CloudSyncState.Conflict) return

            currentState = CloudSyncState.Syncing
            val raw = snapshotProvider()
            val expectedRevision = localRevisionProvider()

            try {
                val newRevision = api.write(session, raw, expectedRevision)
                saveLocalRevision(newRevision)
                isDirty = false
                lastSyncTime = now()
                currentState = CloudSyncState.Synced(lastSyncTime)
            } catch (e: Throwable) {
                handleSyncException(e, session, raw, expectedRevision)
            }
        }
    }

    private fun handleSyncException(
        e: Throwable,
        session: SupabaseCloud.Session,
        raw: String,
        expectedRevision: Long
    ) {
        if (isUnauthorized(e)) {
            try {
                val refreshed = api.refresh(session)
                onSessionChanged?.invoke(refreshed)
                val newRevision = api.write(refreshed, raw, expectedRevision)
                saveLocalRevision(newRevision)
                isDirty = false
                lastSyncTime = now()
                currentState = CloudSyncState.Synced(lastSyncTime)
            } catch (retryErr: Throwable) {
                if (isUnauthorized(retryErr)) {
                    onSessionChanged?.invoke(null)
                    currentState = CloudSyncState.AuthRequired
                } else if (isConflict(retryErr)) {
                    currentState = CloudSyncState.Conflict
                } else {
                    currentState = CloudSyncState.Offline
                }
            }
        } else if (isConflict(e)) {
            currentState = CloudSyncState.Conflict
        } else {
            currentState = CloudSyncState.Offline
        }
    }

    private fun isUnauthorized(e: Throwable): Boolean {
        return (e is SupabaseCloud.CloudException && e.status == 401) ||
                e.message?.contains("401") == true ||
                e.message?.contains("Authentication required") == true
    }

    private fun isConflict(e: Throwable): Boolean {
        return (e is SupabaseCloud.CloudException && e.status == 409) ||
                e.message?.contains("409") == true ||
                e.message?.contains("Save conflict") == true
    }
}
