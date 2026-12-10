package com.xenoorigin.xenion.engine

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import com.xenoorigin.xenion.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * In-game lyrics: reads the song playing in Aqualis' own music player, or else on the phone (any music app with a media session),
 * gets its timed lyrics from LRCLIB (lrclib.net, free and open; we send title, artist, album and
 * length) and tells the mod the current line. Runs only while the Lyrics tool is on.
 */
class LyricsFeed(
    private val ctx: Context,
    private val enabled: () -> Boolean,
    /** The song Aqualis' own music player is playing and where it is (ms), or null when it isn't playing. */
    private val local: () -> Pair<Track, Long>? = { null },
    private val send: (String) -> Unit,
) {
    data class Line(val ms: Long, val text: String)
    data class Track(val title: String, val artist: String, val album: String, val seconds: Int) {
        val key get() = "$artist|$title|$seconds".lowercase()
    }

    private val net = Executors.newSingleThreadExecutor { r -> Thread(r, "aqualis-lyrics-net").apply { isDaemon = true } }
    private val cache = object : LinkedHashMap<String, List<Line>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Line>>?) = size > 50
    }
    @Volatile private var lines: List<Line>? = null
    @Volatile private var blockedUntil = 0L
    private var track: Track? = null
    private var shown: String? = null
    private var lastSent = 0L
    private var cleared = true

    fun start() {
        Thread({
            while (true) {
                runCatching { step() }.onFailure { EngineLog.line("Lyrics: $it") }
                Thread.sleep(if (enabled()) 250 else 2000)
            }
        }, "aqualis-lyrics").apply { isDaemon = true }.start()
    }

    private fun step() {
        if (!enabled()) { clear(); return }
        local()?.let { (t, pos) -> follow(t, pos); return }
        if (!MediaAccess.granted(ctx)) {
            keepAlive("song", "Allow music access: Aqualis > Settings > Game > Lyrics")
            return
        }
        val mgr = ctx.getSystemService(MediaSessionManager::class.java)
        val c = mgr.getActiveSessions(MediaAccess.component(ctx)).firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        if (c == null) { clear(); return }
        val t = trackOf(c) ?: run { clear(); return }
        follow(t, position(c.playbackState ?: return))
    }

    /** Shows the line of [t] playing at [pos] ms, fetching its lyrics when the song changes. */
    private fun follow(t: Track, pos: Long) {
        if (t.key != track?.key) {
            track = t; lines = null; shown = null
            send("song " + "${t.title} - ${t.artist}".take(100))
            lastSent = SystemClock.elapsedRealtime()
            cleared = false
            synchronized(cache) { cache[t.key] }?.let { lines = it } ?: net.execute { fetch(t) }
        }
        val text = lines?.let { currentLine(it, pos + 150) } ?: ""
        if (text != shown) {
            shown = text
            send("lyric " + text.ifEmpty { "-" })
            lastSent = SystemClock.elapsedRealtime()
        } else if (SystemClock.elapsedRealtime() - lastSent > 8000) {
            // the mod hides the lyrics after 20 s of silence: say it again now and then
            send("song " + "${t.title} - ${t.artist}".take(100))
            send("lyric " + text.ifEmpty { "-" })
            lastSent = SystemClock.elapsedRealtime()
        }
    }

    private fun keepAlive(kind: String, text: String) {
        if (SystemClock.elapsedRealtime() - lastSent > 8000 || cleared) {
            send("$kind $text"); lastSent = SystemClock.elapsedRealtime(); cleared = false
        }
    }

    private fun clear() {
        if (cleared) return
        send("song -"); send("lyric -")
        cleared = true; track = null; shown = null; lines = null
    }

    private fun trackOf(c: MediaController): Track? {
        val m = c.metadata ?: return null
        val title = m.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = (m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST))?.trim().orEmpty()
        if (title.isEmpty() || artist.isEmpty()) return null
        val album = m.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim().orEmpty()
        val seconds = (m.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000).toInt()
        return Track(title, artist, album, seconds)
    }

    private fun position(s: PlaybackState): Long {
        if (s.state != PlaybackState.STATE_PLAYING || s.lastPositionUpdateTime <= 0) return s.position
        return s.position + ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong()
    }

    private fun fetch(t: Track) {
        if (System.currentTimeMillis() < blockedUntil) return
        val got = runCatching { lookup(t) }.getOrNull()
        val result = got ?: return // network trouble: try again with the next song
        synchronized(cache) { cache[t.key] = result }
        if (track?.key == t.key) lines = result
    }

    /** Synced lines, or an empty list when LRCLIB has none. Null when it couldn't be asked. */
    private fun lookup(t: Track): List<Line>? {
        val q = buildString {
            append("track_name=").append(enc(t.title)).append("&artist_name=").append(enc(t.artist))
            if (t.album.isNotEmpty()) append("&album_name=").append(enc(t.album))
            if (t.seconds in 1..3600) append("&duration=").append(t.seconds)
        }
        val (code, body) = get("https://lrclib.net/api/get?$q") ?: return null
        if (code == 200) return parseLrc(syncedOf(body))
        if (code != 404) return null
        Thread.sleep(300)
        val (code2, body2) = get("https://lrclib.net/api/search?track_name=${enc(t.title)}&artist_name=${enc(t.artist)}") ?: return null
        if (code2 != 200) return if (code2 == 404) emptyList() else null
        return parseLrc(pickSearch(body2, t.seconds))
    }

    private fun get(url: String): Pair<Int, String>? {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000; c.readTimeout = 8000
            c.setRequestProperty("User-Agent", USER_AGENT)
            val code = c.responseCode
            if (code == 429) {
                val wait = c.getHeaderField("Retry-After")?.toLongOrNull() ?: 60L
                blockedUntil = System.currentTimeMillis() + (wait * 1000 * (1.0 + Math.random() * 0.3)).toLong()
                return null
            }
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val body = stream?.use { String(it.readBytes().take(512 * 1024).toByteArray(), Charsets.UTF_8) }.orEmpty()
            return code to body
        } finally { c.disconnect() }
    }

    companion object {
        val USER_AGENT = "Aqualis Client v${BuildConfig.VERSION_NAME} (https://discord.gg/stuVdXYj6)"

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

        /** "[01:02.34] words" (several stamps per line allowed; tags like [ar:...] skipped), sorted by time. */
        fun parseLrc(lrc: String?): List<Line> {
            if (lrc.isNullOrBlank()) return emptyList()
            val stamp = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
            val out = ArrayList<Line>()
            lrc.lineSequence().forEach { raw ->
                val stamps = stamp.findAll(raw).toList()
                if (stamps.isEmpty()) return@forEach
                val text = raw.substring(stamps.last().range.last + 1).trim()
                stamps.forEach { m ->
                    val (mm, ss, frac) = m.destructured
                    val f = when (frac.length) { 0 -> 0; 1 -> frac.toInt() * 100; 2 -> frac.toInt() * 10; else -> frac.take(3).toInt() }
                    out += Line(mm.toLong() * 60_000 + ss.toLong() * 1000 + f, text)
                }
            }
            return out.sortedBy { it.ms }
        }

        /** The line playing at [ms]: the last one that started; "" before the first. */
        fun currentLine(lines: List<Line>, ms: Long): String {
            var lo = 0; var hi = lines.size - 1; var found = -1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (lines[mid].ms <= ms) { found = mid; lo = mid + 1 } else hi = mid - 1
            }
            return if (found < 0) "" else lines[found].text
        }

        /** The "syncedLyrics" string from an LRCLIB record (JSON), unescaped. */
        fun syncedOf(json: String): String? {
            val m = Regex(""""syncedLyrics"\s*:\s*"((?:\\.|[^"\\])*)"""").find(json) ?: return null
            return unescape(m.groupValues[1])
        }

        /** From /api/search results: the synced record whose length is closest to the song (within 3 s when known). */
        fun pickSearch(json: String, seconds: Int): String? {
            val records = Regex("""\{[^{}]*"syncedLyrics"\s*:\s*"(?:\\.|[^"\\])*"[^{}]*\}""").findAll(json).map { it.value }.toList()
            if (records.isEmpty()) return null
            fun dur(r: String) = Regex(""""duration"\s*:\s*([0-9.]+)""").find(r)?.groupValues?.get(1)?.toDoubleOrNull()
            val best = if (seconds > 0) records.filter { r -> dur(r)?.let { kotlin.math.abs(it - seconds) <= 3 } ?: false }
                .minByOrNull { kotlin.math.abs((dur(it) ?: 9999.0) - seconds) } else records.first()
            return best?.let { syncedOf(it) }
        }

        private fun unescape(s: String): String {
            val b = StringBuilder(s.length)
            var i = 0
            while (i < s.length) {
                val ch = s[i]
                if (ch == '\\' && i + 1 < s.length) {
                    when (val n = s[i + 1]) {
                        'n' -> b.append('\n'); 'r' -> {}; 't' -> b.append('\t'); '"' -> b.append('"'); '\\' -> b.append('\\'); '/' -> b.append('/')
                        'u' -> if (i + 5 < s.length) { s.substring(i + 2, i + 6).toIntOrNull(16)?.let { b.append(it.toChar()) }; i += 4 }
                        else -> b.append(n)
                    }
                    i += 2
                } else { b.append(ch); i++ }
            }
            return b.toString()
        }
    }
}
