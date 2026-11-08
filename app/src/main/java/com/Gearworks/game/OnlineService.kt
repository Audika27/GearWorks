package com.Gearworks.game

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Service untuk Leaderboard, Global Chat, dan Realtime Online Presence di GearWorks.
 * Mendukung autentikasi admin (audika.tr5@gmail.com), pemisahan role pemain, dan data 100% pemain asli (tanpa bot).
 */
object OnlineService {
    private const val BASE_URL = "https://wctjsupwclmtnetpvlxe.supabase.co"
    private const val PUBLISHABLE_KEY = "sb_publishable_GtyrGO29YOvrEPCml87TDA_eT7kelHG"
    const val ADMIN_EMAIL = "audika.tr5@gmail.com"
    @Volatile var cachedSelfRank: Int = 1
    @Volatile var cachedLeaderboard: List<LeaderboardPlayer> = emptyList()

    /** User id akun yang sedang login; dipakai agar leaderboard mencocokkan diri lewat id, bukan nama. */
    @Volatile var currentUserId: String? = null
    @Volatile var unreadChatCount: Int = 0
    @Volatile var lastReadChatTimestamp: Long = 0L

    fun markChatAsRead() {
        lastReadChatTimestamp = System.currentTimeMillis()
        unreadChatCount = 0
    }

    private val localChatCache = CopyOnWriteArrayList<ChatMessage>()
    private var heartbeatScheduler: ScheduledExecutorService? = null

    fun isAdminEmail(email: String?): Boolean {
        return email != null && email.trim().equals(ADMIN_EMAIL, ignoreCase = true)
    }

    /**
     * Memulai heartbeat status online (presence) setiap 25 detik saat game aktif.
     */
    @Synchronized
    fun startPresenceHeartbeat(
        sessionProvider: () -> SupabaseCloud.Session?,
        zoneProvider: () -> String
    ) {
        if (heartbeatScheduler != null && !heartbeatScheduler!!.isShutdown) return
        heartbeatScheduler = Executors.newSingleThreadScheduledExecutor().apply {
            scheduleAtFixedRate({
                runCatching {
                    val session = sessionProvider()
                    val zone = zoneProvider()
                    if (session != null) {
                        sendHeartbeat(session, zone)
                    }
                }
            }, 0L, 25L, TimeUnit.SECONDS)
        }
    }

    /**
     * Menghentikan heartbeat saat aplikasi masuk background atau destroyed.
     */
    @Synchronized
    fun stopPresenceHeartbeat() {
        runCatching {
            heartbeatScheduler?.shutdownNow()
            heartbeatScheduler = null
        }
    }

    /**
     * Mengirim ping heartbeat ke tabel active_players di Supabase.
     */
    fun sendHeartbeat(session: SupabaseCloud.Session, currentZone: String) {
        val conn = URL("$BASE_URL/rest/v1/active_players").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer ${session.token}")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Prefer", "resolution=merge-duplicates")
        conn.doOutput = true

        val isAdmin = isAdminEmail(session.email)
        val nowUtc = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        val body = JSONObject().apply {
            put("player_id", session.userId)
            put("player_name", HeroGameState.playerName)
            put("role", if (isAdmin) "admin" else "player")
            put("level", HeroGameState.level)
            put("current_zone", currentZone)
            put("last_heartbeat", nowUtc)
            put("updated_at", nowUtc)
        }

        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        conn.responseCode
        conn.disconnect()

        // Perbarui data perlengkapan & stats pemain di tabel leaderboard secara realtime
        runCatching {
            val lbConn = URL("$BASE_URL/rest/v1/leaderboard?player_id=eq.${session.userId}").openConnection() as HttpURLConnection
            lbConn.requestMethod = "PATCH"
            lbConn.connectTimeout = 4000
            lbConn.readTimeout = 4000
            lbConn.setRequestProperty("apikey", PUBLISHABLE_KEY)
            lbConn.setRequestProperty("Authorization", "Bearer ${session.token}")
            lbConn.setRequestProperty("Content-Type", "application/json")
            lbConn.doOutput = true
            val lbBody = JSONObject().apply {
                put("player_name", HeroGameState.playerName)
                put("level", HeroGameState.level)
                put("total_atk", HeroGameState.totalAtk)
                put("total_def", HeroGameState.totalDef)
                put("hp", HeroGameState.maxHp)
                put("coins", HeroGameState.coins)
                put("equipped_weapon", HeroGameState.equippedWeapon?.name ?: "(Kosong)")
                put("equipped_armor", HeroGameState.equippedArmor?.name ?: "(Kosong)")
                put("updated_at", nowUtc)
            }
            lbConn.outputStream.use { it.write(lbBody.toString().toByteArray(Charsets.UTF_8)) }
            lbConn.responseCode
            lbConn.disconnect()
        }
    }

    /**
     * Sinkronisasi data gear & stats hero ke leaderboard Supabase secara eksplisit.
     */
    fun syncLeaderboardStats(session: SupabaseCloud.Session?) {
        if (session == null) return
        Thread {
            runCatching {
                val nowUtc = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.format(Date())
                val lbConn = URL("$BASE_URL/rest/v1/leaderboard?player_id=eq.${session.userId}").openConnection() as HttpURLConnection
                lbConn.requestMethod = "PATCH"
                lbConn.connectTimeout = 4000
                lbConn.readTimeout = 4000
                lbConn.setRequestProperty("apikey", PUBLISHABLE_KEY)
                lbConn.setRequestProperty("Authorization", "Bearer ${session.token}")
                lbConn.setRequestProperty("Content-Type", "application/json")
                lbConn.doOutput = true
                val lbBody = JSONObject().apply {
                    put("player_name", HeroGameState.playerName)
                    put("level", HeroGameState.level)
                    put("total_atk", HeroGameState.totalAtk)
                    put("total_def", HeroGameState.totalDef)
                    put("hp", HeroGameState.maxHp)
                    put("coins", HeroGameState.coins)
                    put("equipped_weapon", HeroGameState.equippedWeapon?.name ?: "(Kosong)")
                    put("equipped_armor", HeroGameState.equippedArmor?.name ?: "(Kosong)")
                    put("updated_at", nowUtc)
                }
                lbConn.outputStream.use { it.write(lbBody.toString().toByteArray(Charsets.UTF_8)) }
                lbConn.responseCode
                lbConn.disconnect()
            }
        }.start()
    }

    /**
     * Mengambil daftar pemain yang sedang online (aktif dalam 2,5 menit terakhir).
     */
    fun getActivePlayers(): List<ActivePlayer> {
        return runCatching { fetchSupabaseActivePlayers() }.getOrNull() ?: emptyList()
    }

    private fun fetchSupabaseActivePlayers(): List<ActivePlayer> {
        val conn = URL("$BASE_URL/rest/v1/active_players?select=*&order=last_heartbeat.desc").openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer $PUBLISHABLE_KEY")
        if (conn.responseCode !in 200..299) return emptyList()

        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(text)
        val now = System.currentTimeMillis()
        val result = mutableListOf<ActivePlayer>()

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val timeStr = obj.optString("last_heartbeat", "")
            val parsedTime = if (timeStr.isNotBlank()) parseIsoToMillis(timeStr) else now

            // Aktif dalam 5 menit terakhir untuk toleransi latensi jaringan
            if (now - parsedTime <= 300_000L) {
                result.add(
                    ActivePlayer(
                        id = obj.optString("player_id", "p_$i"),
                        name = obj.optString("player_name", "Blacksmith"),
                        role = obj.optString("role", "player"),
                        level = obj.optInt("level", 1),
                        zone = obj.optString("current_zone", "FOREST"),
                        lastSeenMillis = parsedTime
                    )
                )
            }
        }
        return result
    }

    /**
     * Mengambil daftar peringkat pemain (Leaderboard asli dari Supabase).
     * Otomatis menyisipkan pemain lokal saat ini.
     */
    fun getLeaderboard(): List<LeaderboardPlayer> {
        val onlineList = runCatching { fetchSupabaseLeaderboard() }.getOrNull()
        val baseList = onlineList ?: emptyList()

        val currentId = currentUserId
        val currentName = HeroGameState.playerName
        val currentPlayer = LeaderboardPlayer(
            id = currentId ?: "self",
            name = currentName,
            level = HeroGameState.level,
            atk = HeroGameState.totalAtk,
            def = HeroGameState.totalDef,
            hp = HeroGameState.maxHp,
            coins = HeroGameState.coins.toLong(),
            weaponName = HeroGameState.equippedWeapon?.name ?: "(Kosong)",
            armorName = HeroGameState.equippedArmor?.name ?: "(Kosong)",
            role = if (isAdminEmail(currentName)) "admin" else "player"
        )

        val sorted = mergeSelf(baseList, currentPlayer, currentId).sortedWith(
            compareByDescending<LeaderboardPlayer> { it.level }
                .thenByDescending { it.atk }
                .thenByDescending { it.def }
        )

        sorted.forEachIndexed { index, player ->
            player.rank = index + 1
        }

        val selfEntry = if (currentId != null) {
            sorted.firstOrNull { it.id == currentId }
        } else {
            sorted.firstOrNull { it.name.equals(currentName, ignoreCase = true) }
        }
        if (selfEntry != null) {
            cachedSelfRank = selfEntry.rank
        }

        cachedLeaderboard = sorted
        return sorted
    }

    /**
     * Gabungkan baris pemain lokal ke daftar server.
     *
     * Pencocokan utama memakai user id (player_id), bukan nama. Jadi saat pemain
     * mengganti nama, baris lama di server tetap diganti di posisi yang sama dan
     * tidak muncul sebagai dua entri. Fallback nama hanya dipakai kalau user id
     * belum tersedia (mis. unit test).
     */
    internal fun mergeSelf(
        baseList: List<LeaderboardPlayer>,
        currentPlayer: LeaderboardPlayer,
        currentId: String?
    ): List<LeaderboardPlayer> {
        val merged = baseList.toMutableList()
        val index = if (currentId != null) {
            merged.indexOfFirst { it.id == currentId }
        } else {
            merged.indexOfFirst { it.name.equals(currentPlayer.name, ignoreCase = true) }
        }
        if (index >= 0) {
            merged[index] = currentPlayer.copy(role = merged[index].role)
        } else {
            merged.add(currentPlayer)
        }
        return merged
    }

    /**
     * Mengambil daftar pesan Global Chat asli dari Supabase.
     * Menggabungkan pesan lokal yang belum tersinkronisasi ke server agar tidak hilang saat refetch.
     */
    fun getChatMessages(): List<ChatMessage> {
        val onlineMessages = runCatching { fetchSupabaseChat() }.getOrNull()
        val merged = if (onlineMessages != null) {
            localChatCache.removeAll { local ->
                onlineMessages.any { online -> isSameMessage(online, local) }
            }
            (onlineMessages + localChatCache).distinctBy { it.id }
        } else {
            localChatCache.toList()
        }
        val myId = currentUserId
        val unread = merged.count { msg ->
            msg.timestamp > lastReadChatTimestamp && (myId == null || msg.senderId != myId)
        }
        unreadChatCount = unread

        return merged
            .map { msg ->
                if (myId != null && msg.senderId == myId) {
                    // Pesan sendiri selalu memakai nama terbaru, walau server
                    // belum sempat menyinkronkan nama setelah rename.
                    msg.copy(senderName = HeroGameState.playerName)
                } else {
                    msg
                }
            }
            .sortedBy { it.timestamp }
    }

    /**
     * Cocokkan pesan lokal (optimistic) dengan pesan server.
     * Utamakan sender id supaya rename tidak membuat pesan dianggap berbeda
     * dan muncul dobel; fallback ke waktu kirim kalau id belum tersedia.
     */
    internal fun isSameMessage(online: ChatMessage, local: ChatMessage): Boolean {
        if (online.message != local.message) return false
        if (online.senderId.isNotEmpty() && local.senderId.isNotEmpty()) {
            return online.senderId == local.senderId
        }
        return kotlin.math.abs(online.timestamp - local.timestamp) < 15_000L
    }

    /**
     * Mengirim pesan baru ke Global Chat dengan asynchronous callback untuk umpan balik error (P0002 rate limit, dll).
     */
    fun sendChatMessage(
        text: String,
        session: SupabaseCloud.Session?,
        onResult: (ChatMessage?, String?) -> Unit
    ) {
        val cleanText = text.trim().take(140)
        val isAdmin = isAdminEmail(session?.email)
        val newMsg = ChatMessage(
            id = System.currentTimeMillis(),
            senderName = HeroGameState.playerName,
            senderLevel = HeroGameState.level,
            message = cleanText,
            timestamp = System.currentTimeMillis(),
            role = if (isAdmin) "admin" else "player",
            senderId = session?.userId ?: currentUserId ?: ""
        )
        localChatCache.add(newMsg)

        if (session == null) {
            onResult(newMsg, null)
            return
        }

        Thread {
            try {
                val conn = URL("$BASE_URL/rest/v1/chat_messages").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 4000
                conn.readTimeout = 4000
                conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
                conn.setRequestProperty("Authorization", "Bearer ${session.token}")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true

                val body = JSONObject().apply {
                    put("sender_id", session.userId)
                    put("sender_name", HeroGameState.playerName)
                    put("sender_level", HeroGameState.level)
                    put("message", cleanText)
                    put("role", if (isAdmin) "admin" else "player")
                }

                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = conn.responseCode
                if (status in 200..299) {
                    onResult(newMsg, null)
                } else {
                    val errBody = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    localChatCache.remove(newMsg)
                    val errMsg = runCatching {
                        val json = JSONObject(errBody)
                        json.optString("message").ifBlank { json.optString("msg") }
                    }.getOrNull()
                    val finalMsg = if (!errMsg.isNullOrBlank()) errMsg else "Gagal mengirim pesan (HTTP $status)"
                    onResult(null, finalMsg)
                }
                conn.disconnect()
            } catch (e: Exception) {
                localChatCache.remove(newMsg)
                onResult(null, e.message ?: "Koneksi terputus")
            }
        }.start()
    }

    /**
     * Overload synchronous untuk kompatibilitas test dan caller lama.
     */
    fun sendChatMessage(text: String, session: SupabaseCloud.Session? = null): ChatMessage {
        var result: ChatMessage? = null
        val latch = java.util.concurrent.CountDownLatch(1)
        sendChatMessage(text, session) { msg, _ ->
            result = msg
            latch.countDown()
        }
        latch.await(5, java.util.concurrent.TimeUnit.SECONDS)
        return result ?: ChatMessage(
            id = System.currentTimeMillis(),
            senderName = HeroGameState.playerName,
            senderLevel = HeroGameState.level,
            message = text.trim().take(140),
            timestamp = System.currentTimeMillis(),
            role = if (isAdminEmail(session?.email)) "admin" else "player",
            senderId = session?.userId ?: currentUserId ?: ""
        )
    }

    private fun fetchSupabaseLeaderboard(): List<LeaderboardPlayer>? {
        val conn = URL("$BASE_URL/rest/v1/leaderboard?select=*&order=level.desc,total_atk.desc&limit=50").openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer $PUBLISHABLE_KEY")
        if (conn.responseCode !in 200..299) return null

        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(text)
        val result = mutableListOf<LeaderboardPlayer>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(
                LeaderboardPlayer(
                    id = obj.optString("player_id", "id_$i"),
                    name = obj.optString("player_name", "Blacksmith"),
                    level = obj.optInt("level", 1),
                    atk = obj.optInt("total_atk", 5),
                    def = obj.optInt("total_def", 2),
                    hp = obj.optInt("hp", 100),
                    coins = obj.optLong("coins", 0L),
                    weaponName = obj.optString("equipped_weapon", "(Kosong)"),
                    armorName = obj.optString("equipped_armor", "(Kosong)"),
                    role = obj.optString("role", "player")
                )
            )
        }
        return result
    }

    internal fun parseIsoToMillis(isoString: String): Long {
        if (isoString.isBlank()) return System.currentTimeMillis()
        // Supabase mengirim pecahan detik 6 digit (microseconds), sedangkan
        // SimpleDateFormat "SSS" membaca 3 digit sebagai milliseconds. Kalau
        // 6 digit dibiarkan, nilainya terbaca sebagai milliseconds dan waktu
        // meleset beberapa menit. Potong ke 3 digit sebelum parsing.
        val normalized = isoString.replace(Regex("(\\.\\d{3})\\d+"), "$1")
        val patterns = arrayOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = sdf.parse(normalized)
                if (date != null) return date.time
            } catch (_: Exception) {}
        }
        return System.currentTimeMillis()
    }

    private fun fetchSupabaseChat(): List<ChatMessage>? {
        val conn = URL("$BASE_URL/rest/v1/chat_messages?select=*&order=created_at.desc&limit=40").openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
        conn.setRequestProperty("Authorization", "Bearer $PUBLISHABLE_KEY")
        if (conn.responseCode !in 200..299) return null

        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(text)
        val result = mutableListOf<ChatMessage>()
        for (i in (array.length() - 1) downTo 0) {
            val obj = array.getJSONObject(i)
            val createdAtStr = obj.optString("created_at", "")
            val parsedTime = parseIsoToMillis(createdAtStr)
            val senderId = if (obj.isNull("sender_id")) "" else obj.optString("sender_id", "")
            result.add(
                ChatMessage(
                    id = obj.optLong("id", parsedTime),
                    senderName = obj.optString("sender_name", "Player"),
                    senderLevel = obj.optInt("sender_level", 1),
                    message = obj.optString("message", ""),
                    timestamp = parsedTime,
                    role = obj.optString("role", "player"),
                    senderId = senderId
                )
            )
        }
        return if (result.isNotEmpty()) result else null
    }
}
