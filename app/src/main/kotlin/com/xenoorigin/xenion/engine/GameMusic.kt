package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.ui.soft
import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.glassPanel
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

/**
 * Fenix' own music player. It plays songs from a folder the player picked in the launcher, inside
 * the game's process: Android keeps the game alive while you play, so the music isn't stopped when
 * memory runs low the way a separate music app can be. Nothing leaves the phone; the folder is read
 * with the permission the player gave when picking it.
 */
class GameMusic(private val ctx: Context, private val tree: Uri) {
    data class Song(val uri: Uri, val name: String)

    var songs by mutableStateOf<List<Song>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var queue by mutableStateOf(MusicQueue(0))
        private set
    var playing by mutableStateOf(false)
        private set
    var title by mutableStateOf("")
        private set
    var artist by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "aqualis-music").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var prepared = false
    @Volatile private var track: LyricsFeed.Track? = null
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setOnAudioFocusChangeListener { change ->
            main.post {
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> player?.setVolume(0.3f, 0.3f)
                    AudioManager.AUDIOFOCUS_GAIN -> player?.setVolume(1f, 1f)
                }
            }
        }.build()

    /** Reads the folder (and folders in it) for songs, off the main thread. */
    fun load() {
        io.execute {
            val found = runCatching { scan() }.getOrElse { EngineLog.line("Music: $it"); null }
            main.post {
                loading = false
                if (found == null) error = "Can't open the music folder. Pick it again in Fenix > Settings > Game."
                else { songs = found; queue = MusicQueue(found.size) }
            }
        }
    }

    private fun scan(): List<Song> {
        val out = ArrayList<Song>()
        fun walk(docId: String, depth: Int) {
            if (depth > 3 || out.size >= MAX_SONGS) return
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            val cols = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
            val dirs = ArrayList<String>()
            ctx.contentResolver.query(children, cols, null, null, null)?.use { c ->
                while (c.moveToNext() && out.size < MAX_SONGS) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2).orEmpty()
                    when {
                        mime == DocumentsContract.Document.MIME_TYPE_DIR -> dirs += id
                        MusicQueue.isSong(name, mime) -> out += Song(DocumentsContract.buildDocumentUriUsingTree(tree, id), name)
                    }
                }
            }
            dirs.forEach { walk(it, depth + 1) }
        }
        walk(DocumentsContract.getTreeDocumentId(tree), 0)
        return out.sortedBy { it.name.lowercase() }
    }

    fun play(index: Int) {
        if (index !in songs.indices) return
        queue = queue.jump(index)
        start()
    }

    fun toggle() {
        val p = player
        when {
            p == null || !prepared -> if (songs.isNotEmpty()) play(queue.current)
            p.isPlaying -> pause()
            else -> if (requestFocus()) { p.start(); playing = true }
        }
    }

    fun pause() { player?.takeIf { prepared && it.isPlaying }?.pause(); playing = false }

    fun next() { if (songs.isNotEmpty()) { queue = queue.next(); start() } }

    /** Back to the start of the song, or the song before when it just started. */
    fun previous() {
        val p = player
        if (p != null && prepared && p.currentPosition > 3000) { p.seekTo(0); return }
        if (songs.isNotEmpty()) { queue = queue.previous(); start() }
    }

    fun shuffle(on: Boolean) { queue = queue.shuffled(on, System.nanoTime()) }

    fun positionMs(): Long = player?.takeIf { prepared }?.currentPosition?.toLong() ?: 0L
    fun durationMs(): Long = player?.takeIf { prepared }?.duration?.toLong()?.coerceAtLeast(0L) ?: 0L

    /** For the lyrics: the song playing and where it is, or null when nothing plays. */
    fun nowPlaying(): Pair<LyricsFeed.Track, Long>? {
        val t = track ?: return null
        if (!playing) return null
        return t to runCatching { positionMs() }.getOrDefault(0L)
    }

    private fun requestFocus() = audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED

    private fun start() {
        val song = songs.getOrNull(queue.current) ?: return
        release(keepFocus = true)
        error = null
        val names = MusicQueue.titleOf(song.name)
        title = names.first; artist = names.second; track = null
        if (!requestFocus()) { error = "Another app is using the speaker right now."; return }
        val p = MediaPlayer()
        player = p
        runCatching {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            p.setDataSource(ctx, song.uri)
            p.setOnPreparedListener { if (player === it) { prepared = true; it.start(); playing = true } }
            p.setOnCompletionListener { if (player === it) next() }
            p.setOnErrorListener { mp, _, _ -> if (player === mp) { error = "Can't play ${song.name}"; main.postDelayed({ if (player === mp) next() }, 1500) }; true }
            p.prepareAsync()
        }.onFailure { error = "Can't play ${song.name}"; playing = false }
        // the song's own title and artist, for the screen and its lyrics
        io.execute {
            val r = MediaMetadataRetriever()
            runCatching {
                r.setDataSource(ctx, song.uri)
                val t = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim().orEmpty()
                val a = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST))?.trim().orEmpty()
                val al = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim().orEmpty()
                val secs = ((r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000).toInt()
                val ft = t.ifEmpty { names.first }; val fa = a.ifEmpty { names.second }
                main.post {
                    if (songs.getOrNull(queue.current) != song) return@post
                    title = ft; artist = fa
                    track = if (fa.isNotEmpty()) LyricsFeed.Track(ft, fa, al, secs) else null
                }
            }
            runCatching { r.release() }
        }
    }

    private fun release(keepFocus: Boolean) {
        player?.let { p -> runCatching { p.reset(); p.release() } }
        player = null; prepared = false; playing = false
        if (!keepFocus) audio.abandonAudioFocusRequest(focus)
    }

    fun release() { release(keepFocus = false); io.shutdown() }

    companion object {
        const val PREF = "music_tree"
        const val MAX_SONGS = 2000

        /** The folder the player picked in the launcher, if it can still be read. */
        fun folder(prefs: SharedPreferences): Uri? = prefs.getString(PREF, null)?.let { runCatching { Uri.parse(it) }.getOrNull() }
    }
}

/** Which song plays and in what order: in folder order, or shuffled. Wraps around at both ends. */
data class MusicQueue(val size: Int, val current: Int = 0, val order: List<Int> = (0 until size).toList(), val shuffle: Boolean = false) {
    private val pos get() = order.indexOf(current).coerceAtLeast(0)

    fun next(): MusicQueue = if (size == 0) this else copy(current = order[(pos + 1) % size])
    fun previous(): MusicQueue = if (size == 0) this else copy(current = order[(pos - 1 + size) % size])
    fun jump(i: Int): MusicQueue = if (i in 0 until size) copy(current = i) else this

    /** Shuffles the songs after the one playing (or puts them back in folder order). */
    fun shuffled(on: Boolean, seed: Long): MusicQueue {
        if (size == 0) return copy(shuffle = on)
        if (!on) return copy(order = (0 until size).toList(), shuffle = false)
        val rest = (0 until size).filter { it != current }.shuffled(java.util.Random(seed))
        return copy(order = listOf(current) + rest, shuffle = true)
    }

    companion object {
        private val EXT = setOf("mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wav", "mka")

        fun isSong(name: String, mime: String): Boolean =
            mime.startsWith("audio/") || name.substringAfterLast('.', "").lowercase() in EXT

        /** "01 - Artist - Title.mp3" → ("Title", "Artist"); "Title.mp3" → ("Title", ""). */
        fun titleOf(file: String): Pair<String, String> {
            var n = file.substringBeforeLast('.').trim()
            n = n.replace(Regex("^\\d{1,3}\\s*[-._)]\\s*"), "")
            val parts = n.split(" - ", limit = 2)
            return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) parts[1].trim() to parts[0].trim() else n to ""
        }
    }
}

// ------------------------------------------------------------------ in-game screen

/** The music button on the game screen: the note, with a small bar that moves while a song plays. */
@Composable
internal fun MusicButton(btn: Dp, state: PanelState) {
    val m = state.music ?: return
    Box(
        Modifier.dockFace(state.look, btn, false).semantics { contentDescription = "Music" }.pressable { state.musicOpen = true },
        contentAlignment = Alignment.Center,
    ) {
        ToolIcon("music", if (m.playing) Xc.Accent else Xc.Text, Modifier.size(btn * 0.52f))
    }
}

/** Now playing, the controls and the song list. Tap outside to close; the music keeps playing. */
@Composable
internal fun MusicSheet(m: GameMusic, close: () -> Unit) {
    var pos by remember { mutableLongStateOf(0L) }
    var len by remember { mutableLongStateOf(0L) }
    LaunchedEffect(m) { while (true) { pos = m.positionMs(); len = m.durationMs(); delay(500) } }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            Modifier.padding(end = 72.dp).width(320.dp).heightIn(max = 340.dp).glassPanel(16.dp, 0.95f)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText("MUSIC", style = Type.Label.copy(fontSize = 11.sp, color = Xc.Muted, letterSpacing = 1.5.sp), modifier = Modifier.weight(1f))
                BasicText("Close", style = Type.Small.copy(color = Xc.Muted), modifier = Modifier.pressable(onClick = close).padding(4.dp))
            }
            when {
                m.loading -> BasicText("Reading your music folder…", style = Type.Small)
                m.songs.isEmpty() -> BasicText(m.error ?: "No songs in this folder. Pick another in Fenix > Settings > Game.", style = Type.Small)
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        BasicText(m.title.ifEmpty { "Tap play to start" }, style = Type.Body.copy(fontSize = 16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(m.error ?: m.artist.ifEmpty { "${m.songs.size} songs" }, style = Type.Small.copy(color = if (m.error != null) Color(0xFFE5484D) else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    // progress
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Xc.Text.copy(alpha = 0.12f))) {
                        val f = if (len > 0) (pos.toFloat() / len).coerceIn(0f, 1f) else 0f
                        Box(Modifier.fillMaxWidth(f).height(3.dp).background(Xc.Accent))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        BasicText(clock(pos), style = Type.Small.copy(fontSize = 11.sp))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Transport("shuffle", 34.dp, m.queue.shuffle, "Shuffle") { m.shuffle(!m.queue.shuffle) }
                            Transport("prev", 34.dp, false, "Previous") { m.previous() }
                            Transport(if (m.playing) "pause" else "play", 48.dp, true, if (m.playing) "Pause" else "Play", filled = true) { m.toggle() }
                            Transport("next", 34.dp, false, "Next") { m.next() }
                        }
                        BasicText(clock(len), style = Type.Small.copy(fontSize = 11.sp))
                    }
                    val list = rememberLazyListState(initialFirstVisibleItemIndex = m.queue.current)
                    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), state = list) {
                        itemsIndexed(m.songs, key = { i, _ -> i }) { i, s ->
                            val now = i == m.queue.current
                            Row(
                                Modifier.fillMaxWidth().clip(soft(8.dp)).background(if (now) Xc.Text.copy(alpha = 0.08f) else Color.Transparent)
                                    .pressable { m.play(i) }.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (now) { Box(Modifier.size(6.dp).clip(CircleShape).background(Xc.Accent)); Spacer(Modifier.width(8.dp)) }
                                BasicText(MusicQueue.titleOf(s.name).first, style = Type.Small.copy(color = if (now) Xc.Text else Xc.Muted, fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun clock(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

@Composable
private fun Transport(kind: String, size: Dp, on: Boolean, label: String, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(if (filled) Xc.Text else Color.Transparent)
            .semantics { contentDescription = label }.pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val c = if (filled) Color(0xFF0B0B0D) else if (on || kind != "shuffle") Xc.Text else Xc.Muted
        val tint = if (kind == "shuffle" && on) Xc.Accent else c
        Canvas(Modifier.size(size * 0.42f)) {
            val w = this.size.width; val h = this.size.height
            val st = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
            fun tri(x0: Float, flip: Boolean) {
                val p = Path()
                if (!flip) { p.moveTo(x0, 0f); p.lineTo(x0 + w * 0.5f, h / 2); p.lineTo(x0, h) }
                else { p.moveTo(x0 + w * 0.5f, 0f); p.lineTo(x0, h / 2); p.lineTo(x0 + w * 0.5f, h) }
                p.close(); drawPath(p, tint)
            }
            when (kind) {
                "play" -> { val p = Path(); p.moveTo(w * 0.15f, 0f); p.lineTo(w, h / 2); p.lineTo(w * 0.15f, h); p.close(); drawPath(p, tint) }
                "pause" -> { drawRect(tint, Offset(w * 0.12f, 0f), androidx.compose.ui.geometry.Size(w * 0.26f, h)); drawRect(tint, Offset(w * 0.62f, 0f), androidx.compose.ui.geometry.Size(w * 0.26f, h)) }
                "next" -> { tri(0f, false); tri(w * 0.4f, false); drawLine(tint, Offset(w * 0.95f, 0f), Offset(w * 0.95f, h), w * 0.1f) }
                "prev" -> { tri(w * 0.1f, true); tri(w * 0.5f, true); drawLine(tint, Offset(w * 0.05f, 0f), Offset(w * 0.05f, h), w * 0.1f) }
                "shuffle" -> {
                    drawLine(tint, Offset(0f, h * 0.2f), Offset(w * 0.3f, h * 0.2f), st.width, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.3f, h * 0.2f), Offset(w * 0.7f, h * 0.8f), st.width, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.7f, h * 0.8f), Offset(w, h * 0.8f), st.width, StrokeCap.Round)
                    drawLine(tint, Offset(0f, h * 0.8f), Offset(w * 0.3f, h * 0.8f), st.width, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.3f, h * 0.8f), Offset(w * 0.7f, h * 0.2f), st.width, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.7f, h * 0.2f), Offset(w, h * 0.2f), st.width, StrokeCap.Round)
                }
            }
        }
    }
}
