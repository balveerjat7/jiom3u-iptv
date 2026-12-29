package com.jiom3u.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.Playlist
import com.jiom3u.app.model.PlaylistType

data class ChannelEdit(
    val channelId: String,
    val customName: String? = null,
    val customGroup: String? = null,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isProtected: Boolean = false,
    val customSortOrder: Int? = null,
    val lastPlayedAt: Long = 0L
)

class ChannelDatabase(context: Context) :
    SQLiteOpenHelper(context, "jiom3u.db", null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE playlists (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                type TEXT NOT NULL,
                source_url TEXT NOT NULL,
                epg_url TEXT NOT NULL,
                xtream_host TEXT NOT NULL,
                xtream_username TEXT NOT NULL,
                xtream_password TEXT NOT NULL,
                enabled INTEGER NOT NULL,
                channel_count INTEGER NOT NULL,
                last_synced_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE channels (
                id TEXT PRIMARY KEY,
                playlist_id TEXT NOT NULL,
                name TEXT NOT NULL,
                original_name TEXT NOT NULL,
                stream_url TEXT NOT NULL,
                logo_url TEXT NOT NULL,
                grp TEXT NOT NULL,
                original_grp TEXT NOT NULL,
                tvg_id TEXT NOT NULL,
                language TEXT NOT NULL,
                is_hd INTEGER NOT NULL,
                is_catchup INTEGER NOT NULL,
                catchup_source TEXT NOT NULL,
                catchup_days INTEGER NOT NULL,
                requires_sub INTEGER NOT NULL,
                is_jio INTEGER NOT NULL,
                jio_id TEXT NOT NULL,
                manifest_type TEXT NOT NULL,
                drm_license_type TEXT NOT NULL,
                drm_license_key TEXT NOT NULL,
                user_agent TEXT NOT NULL,
                referer TEXT NOT NULL,
                sort_order INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_channels_playlist ON channels(playlist_id)")

        db.execSQL(
            """
            CREATE TABLE channel_edits (
                channel_id TEXT PRIMARY KEY,
                custom_name TEXT,
                custom_grp TEXT,
                is_favorite INTEGER NOT NULL DEFAULT 0,
                is_hidden INTEGER NOT NULL DEFAULT 0,
                custom_sort INTEGER,
                last_played_at INTEGER NOT NULL DEFAULT 0,
                is_protected INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE epg_programs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                channel_key TEXT NOT NULL,
                title TEXT NOT NULL,
                description TEXT NOT NULL,
                category TEXT NOT NULL,
                start_ms INTEGER NOT NULL,
                end_ms INTEGER NOT NULL,
                poster_url TEXT NOT NULL,
                srno TEXT NOT NULL
            )
            """.trimIndent()
        )
        ensureEpgIndexes(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching {
                db.execSQL("ALTER TABLE channel_edits ADD COLUMN is_protected INTEGER NOT NULL DEFAULT 0")
            }
        }
        if (oldVersion < 3) {
            // Collapse historical duplicates created by plain INSERTs before adding the UNIQUE index.
            // Prefer keeping rows that already carry a non-blank srno (needed for catch-up).
            runCatching {
                db.execSQL(
                    """
                    DELETE FROM epg_programs
                    WHERE srno = '' AND EXISTS (
                        SELECT 1 FROM epg_programs b
                        WHERE b.channel_key = epg_programs.channel_key
                          AND b.start_ms = epg_programs.start_ms
                          AND b.srno != ''
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "DELETE FROM epg_programs WHERE id NOT IN (SELECT MIN(id) FROM epg_programs GROUP BY channel_key, start_ms)"
                )
            }
            runCatching { db.execSQL("DROP INDEX IF EXISTS idx_epg_key_time") }
            ensureEpgIndexes(db)
            pruneExpiredEpgOn(db)
        }
    }

    private fun ensureEpgIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_epg_key_start ON epg_programs(channel_key, start_ms)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_epg_end_start ON epg_programs(end_ms, start_ms)")
    }

    fun pruneExpiredEpg(nowMs: Long = System.currentTimeMillis()) {
        val db = writableDatabase
        db.delete("epg_programs", "end_ms < ?", arrayOf((nowMs - EPG_RETENTION_PAST_MS).toString()))
    }

    private fun pruneExpiredEpgOn(db: SQLiteDatabase, nowMs: Long = System.currentTimeMillis()) {
        db.delete("epg_programs", "end_ms < ?", arrayOf((nowMs - EPG_RETENTION_PAST_MS).toString()))
    }

    fun getPlaylists(): List<Playlist> {
        val list = mutableListOf<Playlist>()
        readableDatabase.rawQuery("SELECT * FROM playlists ORDER BY CASE type WHEN 'JIOTV_GO' THEN 0 ELSE 1 END, name ASC", null)
            .use { c ->
                while (c.moveToNext()) {
                    list.add(
                        Playlist(
                            id = c.getString(0),
                            name = c.getString(1),
                            type = runCatching { PlaylistType.valueOf(c.getString(2)) }.getOrDefault(PlaylistType.M3U_URL),
                            sourceUrl = c.getString(3),
                            epgUrl = c.getString(4),
                            xtreamHost = c.getString(5),
                            xtreamUsername = c.getString(6),
                            xtreamPassword = c.getString(7),
                            enabled = c.getInt(8) != 0,
                            channelCount = c.getInt(9),
                            lastSyncedAt = c.getLong(10)
                        )
                    )
                }
            }
        return list
    }

    fun upsertPlaylist(p: Playlist) {
        val cv = ContentValues().apply {
            put("id", p.id)
            put("name", p.name)
            put("type", p.type.name)
            put("source_url", p.sourceUrl)
            put("epg_url", p.epgUrl)
            put("xtream_host", p.xtreamHost)
            put("xtream_username", p.xtreamUsername)
            put("xtream_password", p.xtreamPassword)
            put("enabled", if (p.enabled) 1 else 0)
            put("channel_count", p.channelCount)
            put("last_synced_at", p.lastSyncedAt)
        }
        writableDatabase.insertWithOnConflict("playlists", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deletePlaylist(playlistId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("channels", "playlist_id = ?", arrayOf(playlistId))
            db.delete("playlists", "id = ?", arrayOf(playlistId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun replaceChannelsForPlaylist(playlistId: String, channels: List<Channel>, epgUrl: String? = null) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("channels", "playlist_id = ?", arrayOf(playlistId))
            val stmt = db.compileStatement(
                """
                INSERT OR REPLACE INTO channels (
                    id, playlist_id, name, original_name, stream_url, logo_url, grp, original_grp,
                    tvg_id, language, is_hd, is_catchup, catchup_source, catchup_days, requires_sub,
                    is_jio, jio_id, manifest_type, drm_license_type, drm_license_key, user_agent, referer, sort_order
                ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """.trimIndent()
            )
            channels.forEachIndexed { index, ch ->
                stmt.clearBindings()
                stmt.bindString(1, ch.id)
                stmt.bindString(2, playlistId)
                stmt.bindString(3, ch.name)
                stmt.bindString(4, ch.originalName)
                stmt.bindString(5, ch.streamUrl)
                stmt.bindString(6, ch.logoUrl)
                stmt.bindString(7, ch.group)
                stmt.bindString(8, ch.originalGroup)
                stmt.bindString(9, ch.tvgId)
                stmt.bindString(10, ch.language)
                stmt.bindLong(11, if (ch.isHd) 1L else 0L)
                stmt.bindLong(12, if (ch.isCatchupAvailable) 1L else 0L)
                stmt.bindString(13, ch.catchupSource)
                stmt.bindLong(14, ch.catchupDays.toLong())
                stmt.bindLong(15, if (ch.requiresSubscription) 1L else 0L)
                stmt.bindLong(16, if (ch.isJioChannel) 1L else 0L)
                stmt.bindString(17, ch.jioChannelId)
                stmt.bindString(18, ch.manifestType)
                stmt.bindString(19, ch.drmLicenseType)
                stmt.bindString(20, ch.drmLicenseKey)
                stmt.bindString(21, ch.userAgent)
                stmt.bindString(22, ch.referer)
                stmt.bindLong(23, index.toLong())
                stmt.executeInsert()
            }
            val pcv = ContentValues().apply {
                put("channel_count", channels.size)
                put("last_synced_at", System.currentTimeMillis())
                if (!epgUrl.isNullOrBlank()) put("epg_url", epgUrl)
            }
            db.update("playlists", pcv, "id = ?", arrayOf(playlistId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getAllChannelsWithEdits(): List<Channel> {
        val edits = getAllEdits()
        val list = mutableListOf<Channel>()
        readableDatabase.rawQuery(
            """
            SELECT c.* FROM channels c
            INNER JOIN playlists p ON p.id = c.playlist_id
            WHERE p.enabled = 1
            ORDER BY c.sort_order ASC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val edit = edits[id]
                val originalName = c.getString(3)
                val originalGroup = c.getString(7)
                list.add(
                    Channel(
                        id = id,
                        playlistId = c.getString(1),
                        name = edit?.customName?.takeIf { it.isNotBlank() } ?: originalName,
                        originalName = originalName,
                        streamUrl = c.getString(4),
                        logoUrl = c.getString(5),
                        group = edit?.customGroup?.takeIf { it.isNotBlank() } ?: originalGroup,
                        originalGroup = originalGroup,
                        tvgId = c.getString(8),
                        language = c.getString(9),
                        isHd = c.getInt(10) != 0,
                        isCatchupAvailable = c.getInt(11) != 0,
                        catchupSource = c.getString(12),
                        catchupDays = c.getInt(13),
                        requiresSubscription = c.getInt(14) != 0,
                        isJioChannel = c.getInt(15) != 0,
                        jioChannelId = c.getString(16),
                        manifestType = c.getString(17),
                        drmLicenseType = c.getString(18),
                        drmLicenseKey = c.getString(19),
                        userAgent = c.getString(20),
                        referer = c.getString(21),
                        isFavorite = edit?.isFavorite ?: false,
                        isHidden = edit?.isHidden ?: false,
                        isProtected = edit?.isProtected ?: false,
                        sortOrder = edit?.customSortOrder ?: c.getInt(22),
                        lastPlayedAt = edit?.lastPlayedAt ?: 0L
                    )
                )
            }
        }
        return list.sortedBy { it.sortOrder }
    }

    private fun getAllEdits(): Map<String, ChannelEdit> {
        val map = HashMap<String, ChannelEdit>()
        readableDatabase.rawQuery(
            "SELECT channel_id, custom_name, custom_grp, is_favorite, is_hidden, custom_sort, last_played_at, is_protected FROM channel_edits",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                map[id] = ChannelEdit(
                    channelId = id,
                    customName = c.getString(1),
                    customGroup = c.getString(2),
                    isFavorite = c.getInt(3) != 0,
                    isHidden = c.getInt(4) != 0,
                    isProtected = c.getInt(7) != 0,
                    customSortOrder = if (c.isNull(5)) null else c.getInt(5),
                    lastPlayedAt = c.getLong(6)
                )
            }
        }
        return map
    }

    fun getEdit(channelId: String): ChannelEdit {
        readableDatabase.rawQuery(
            "SELECT channel_id, custom_name, custom_grp, is_favorite, is_hidden, custom_sort, last_played_at, is_protected FROM channel_edits WHERE channel_id = ?",
            arrayOf(channelId)
        ).use { c ->
            if (c.moveToFirst()) {
                return ChannelEdit(
                    channelId = channelId,
                    customName = c.getString(1),
                    customGroup = c.getString(2),
                    isFavorite = c.getInt(3) != 0,
                    isHidden = c.getInt(4) != 0,
                    isProtected = c.getInt(7) != 0,
                    customSortOrder = if (c.isNull(5)) null else c.getInt(5),
                    lastPlayedAt = c.getLong(6)
                )
            }
        }
        return ChannelEdit(channelId = channelId)
    }

    fun saveEdit(edit: ChannelEdit) {
        val cv = ContentValues().apply {
            put("channel_id", edit.channelId)
            put("custom_name", edit.customName)
            put("custom_grp", edit.customGroup)
            put("is_favorite", if (edit.isFavorite) 1 else 0)
            put("is_hidden", if (edit.isHidden) 1 else 0)
            put("is_protected", if (edit.isProtected) 1 else 0)
            if (edit.customSortOrder != null) put("custom_sort", edit.customSortOrder) else putNull("custom_sort")
            put("last_played_at", edit.lastPlayedAt)
        }
        writableDatabase.insertWithOnConflict("channel_edits", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getMinCustomSortOrder(): Int {
        readableDatabase.rawQuery("SELECT MIN(custom_sort) FROM channel_edits", null).use { c ->
            if (c.moveToFirst() && !c.isNull(0)) return c.getInt(0)
        }
        return 0
    }

    fun getAllEditsList(): List<ChannelEdit> = getAllEdits().values.toList()

    fun saveEditsBatch(edits: List<ChannelEdit>, replaceExisting: Boolean) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (replaceExisting) {
                db.delete("channel_edits", null, null)
            }
            edits.forEach { edit ->
                val cv = ContentValues().apply {
                    put("channel_id", edit.channelId)
                    put("custom_name", edit.customName)
                    put("custom_grp", edit.customGroup)
                    put("is_favorite", if (edit.isFavorite) 1 else 0)
                    put("is_hidden", if (edit.isHidden) 1 else 0)
                    put("is_protected", if (edit.isProtected) 1 else 0)
                    if (edit.customSortOrder != null) put("custom_sort", edit.customSortOrder) else putNull("custom_sort")
                    put("last_played_at", edit.lastPlayedAt)
                }
                db.insertWithOnConflict("channel_edits", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearExternalPlaylistsAndChannels() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("channels", "playlist_id != ?", arrayOf(PlaylistRepository.JIO_PLAYLIST_ID))
            db.delete("playlists", "id != ?", arrayOf(PlaylistRepository.JIO_PLAYLIST_ID))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearAllEdits() {
        writableDatabase.delete("channel_edits", null, null)
    }

    fun clearEpgForKeys(keys: List<String>? = null) {
        val db = writableDatabase
        if (keys == null) {
            db.delete("epg_programs", null, null)
        } else {
            db.beginTransaction()
            try {
                keys.forEach { key ->
                    db.delete("epg_programs", "channel_key = ?", arrayOf(key))
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    /**
     * Upserts EPG rows keyed by UNIQUE(channel_key, start_ms).
     * Rows with a non-blank srno REPLACE existing rows (so API-fetched srno fills in XMLTV rows),
     * while rows with a blank srno (e.g. XMLTV without srno) IGNORE conflicts (so XMLTV syncs can
     * never wipe out srno values already cached for catch-up).
     */
    fun insertEpgBatch(programs: List<EpgProgram>) {
        if (programs.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            val insertIgnore = db.compileStatement(
                "INSERT OR IGNORE INTO epg_programs (channel_key, title, description, category, start_ms, end_ms, poster_url, srno) VALUES (?,?,?,?,?,?,?,?)"
            )
            val insertReplace = db.compileStatement(
                "INSERT OR REPLACE INTO epg_programs (channel_key, title, description, category, start_ms, end_ms, poster_url, srno) VALUES (?,?,?,?,?,?,?,?)"
            )
            programs.forEach { p ->
                val stmt = if (p.srno.isNotBlank()) insertReplace else insertIgnore
                stmt.clearBindings()
                stmt.bindString(1, p.channelKey)
                stmt.bindString(2, p.title)
                stmt.bindString(3, if (p.description.length > MAX_EPG_DESC_LEN) p.description.take(MAX_EPG_DESC_LEN) else p.description)
                stmt.bindString(4, p.category)
                stmt.bindLong(5, p.startMs)
                stmt.bindLong(6, p.endMs)
                stmt.bindString(7, p.posterUrl)
                stmt.bindString(8, p.srno)
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getNowPlayingMap(nowMs: Long = System.currentTimeMillis()): Map<String, EpgProgram> {
        val map = HashMap<String, EpgProgram>()
        // Deliberately exclude `description`: maps are refreshed every minute and on channel taps,
        // and loading long text blobs for every channel was driving CursorWindow memory spikes.
        readableDatabase.rawQuery(
            """
            SELECT channel_key, title, category, start_ms, end_ms, poster_url, srno
            FROM epg_programs
            WHERE start_ms <= ? AND end_ms >= ?
            """.trimIndent(),
            arrayOf(nowMs.toString(), nowMs.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val key = c.getString(0)
                if (!map.containsKey(key)) {
                    map[key] = EpgProgram(
                        channelKey = key,
                        title = c.getString(1),
                        description = "",
                        category = c.getString(2),
                        startMs = c.getLong(3),
                        endMs = c.getLong(4),
                        posterUrl = c.getString(5),
                        srno = c.getString(6)
                    )
                }
            }
        }
        return map
    }

    fun getNextProgramMap(nowMs: Long = System.currentTimeMillis()): Map<String, EpgProgram> {
        val map = HashMap<String, EpgProgram>()
        val windowEnd = nowMs + 6L * 3600_000L
        readableDatabase.rawQuery(
            """
            SELECT channel_key, title, category, start_ms, end_ms, poster_url, srno
            FROM epg_programs
            WHERE start_ms > ? AND start_ms <= ?
            ORDER BY start_ms ASC
            """.trimIndent(),
            arrayOf(nowMs.toString(), windowEnd.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val key = c.getString(0)
                if (!map.containsKey(key)) {
                    map[key] = EpgProgram(
                        channelKey = key,
                        title = c.getString(1),
                        description = "",
                        category = c.getString(2),
                        startMs = c.getLong(3),
                        endMs = c.getLong(4),
                        posterUrl = c.getString(5),
                        srno = c.getString(6)
                    )
                }
            }
        }
        return map
    }

    fun replaceEpgForKeyRange(channelKey: String, programs: List<EpgProgram>) {
        if (programs.isEmpty()) return
        val distinct = programs.distinctBy { it.startMs }
        if (distinct.isEmpty()) return
        val minStart = distinct.minOf { it.startMs }
        val maxEnd = distinct.maxOf { it.endMs }
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Overlap-aware delete: also removes boundary-straddling rows (start < maxEnd && end > minStart).
            db.delete(
                "epg_programs",
                "channel_key = ? AND start_ms < ? AND end_ms > ?",
                arrayOf(channelKey, maxEnd.toString(), minStart.toString())
            )
            val stmt = db.compileStatement(
                "INSERT OR REPLACE INTO epg_programs (channel_key, title, description, category, start_ms, end_ms, poster_url, srno) VALUES (?,?,?,?,?,?,?,?)"
            )
            distinct.forEach { p ->
                stmt.clearBindings()
                stmt.bindString(1, p.channelKey)
                stmt.bindString(2, p.title)
                stmt.bindString(3, if (p.description.length > MAX_EPG_DESC_LEN) p.description.take(MAX_EPG_DESC_LEN) else p.description)
                stmt.bindString(4, p.category)
                stmt.bindLong(5, p.startMs)
                stmt.bindLong(6, p.endMs)
                stmt.bindString(7, p.posterUrl)
                stmt.bindString(8, p.srno)
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getProgramsForKey(channelKey: String, fromMs: Long, toMs: Long): List<EpgProgram> {
        val list = mutableListOf<EpgProgram>()
        readableDatabase.rawQuery(
            """
            SELECT channel_key, title, description, category, start_ms, end_ms, poster_url, srno
            FROM epg_programs
            WHERE channel_key = ? AND end_ms >= ? AND start_ms <= ?
            ORDER BY start_ms ASC
            """.trimIndent(),
            arrayOf(channelKey, fromMs.toString(), toMs.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    EpgProgram(
                        channelKey = c.getString(0),
                        title = c.getString(1),
                        description = c.getString(2),
                        category = c.getString(3),
                        startMs = c.getLong(4),
                        endMs = c.getLong(5),
                        posterUrl = c.getString(6),
                        srno = c.getString(7)
                    )
                )
            }
        }
        return list
    }

    fun getUpcomingProgramsMap(
        nowMs: Long = System.currentTimeMillis(),
        horizonHours: Int = 48,
        lookbackHours: Int = com.jiom3u.app.model.EpgCatchupPolicy.DEFAULT_LOOKBACK_HOURS
    ): Map<String, List<EpgProgram>> {
        val windowStart = nowMs - lookbackHours * 3600_000L
        val windowEnd = nowMs + horizonHours * 3600_000L
        val map = HashMap<String, MutableList<EpgProgram>>()
        var offset = 0
        val pageSize = 1500
        while (true) {
            var rows = 0
            readableDatabase.rawQuery(
                """
                SELECT channel_key, title, category, start_ms, end_ms, poster_url, srno
                FROM epg_programs
                WHERE end_ms > ? AND start_ms < ?
                ORDER BY start_ms ASC, id ASC
                LIMIT ? OFFSET ?
                """.trimIndent(),
                arrayOf(windowStart.toString(), windowEnd.toString(), pageSize.toString(), offset.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    rows++
                    val key = c.getString(0)
                    val p = EpgProgram(
                        channelKey = key,
                        title = c.getString(1),
                        description = "",
                        category = c.getString(2),
                        startMs = c.getLong(3),
                        endMs = c.getLong(4),
                        posterUrl = c.getString(5),
                        srno = c.getString(6)
                    )
                    val bucket = map.getOrPut(key) { ArrayList() }
                    // Avoid duplicate startMs entries from overlapping refreshes
                    if (bucket.isEmpty() || bucket.last().startMs != p.startMs) {
                        bucket.add(p)
                    }
                }
            }
            if (rows < pageSize) break
            offset += rows
        }
        return map
    }

    companion object {
        private const val DB_VERSION = 3
        private const val MAX_EPG_DESC_LEN = 2000
        private const val EPG_RETENTION_PAST_MS = 48L * 3600_000L
    }
}
