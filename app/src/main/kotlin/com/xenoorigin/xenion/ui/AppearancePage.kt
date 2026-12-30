package com.xenoorigin.xenion.ui

import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.imageResource
import com.xenoorigin.xenion.R
import androidx.compose.foundation.layout.size
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.Sky
import com.xenoorigin.xenion.ui.world.WorldArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings > Appearance. There is no preview box: the whole app is the preview and changes under your
 * finger. Every choice is drawn as what it does, so the words stay short.
 */
@Composable
internal fun AppearancePage(vm: LauncherViewModel) {
    val s = vm.settings
    vm.settingsRev.let { }
    // the look from before the last ready-made or loaded one, for Undo
    var before by remember { mutableStateOf<Map<String, String>?>(null) }
    fun wear(look: Map<String, String>) { before = LookCode.changed(s); LookCode.use(look, s) }

    val parts = inSteps(7) // what is below the edge of the screen comes in the next frames
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Part("Looks") {
            val now = LookCode.changed(s)
            val along = rememberScrollState()
            val step = with(androidx.compose.ui.platform.LocalDensity.current) { 214.dp.roundToPx() }
            LaunchedEffect(Unit) { along.scrollTo(LookCode.READY.indexOfFirst { it.values == now }.coerceAtLeast(0) * step) } // the one you wear is in view
            Row(Modifier.horizontalScroll(along), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LookCode.READY.forEach { l -> LookCard(l, now == l.values) { wear(l.values) } }
            }
            ShareRow(vm, before, onWear = ::wear, onUndo = { before?.let { LookCode.use(it, s) }; before = null })
        }

        if (parts >= 2) Part("Colour") {
            val theme = s.choice(Setting.AppTheme)
            XTheme.entries.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { t -> ThemeSwatch(t, t.label == theme, Modifier.weight(1f).height(58.dp)) { s.set(Setting.AppTheme, t.label) } }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText("Highlight", style = Type.Body, modifier = Modifier.weight(1f))
                AccentDots(s.choice(Setting.AccentColor)) { s.set(Setting.AccentColor, it) }
            }
            Tiles(vm, Setting.UiMode, 46.dp) { name, _ ->
                val light = name == "Light"
                drawRect(if (light) Color(0xFFF1EBEC) else Color(0xFF0D0809))
                drawRoundRect(if (light) Color.White else Color(0xFF241A1D), Offset(size.width * 0.18f, size.height * 0.26f), Size(size.width * 0.64f, size.height * 0.74f), CornerRadius(5.dp.toPx()))
                bars(size.width * 0.27f, size.height * 0.48f, size.width * 0.3f, if (light) Color(0xFF17131A) else Color.White, 2)
            }
        }

        if (parts >= 3) Part("World") {
            val place = s.choice(Setting.WorldPlace); val time = s.choice(Setting.WorldTime)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Island.entries.forEach { i ->
                    Tile(i.label, i.label == place, Modifier.width(112.dp), { s.set(Setting.WorldPlace, i.label) }) { Scenery(i.label, time, light = Xc.light, Modifier.fillMaxWidth().height(64.dp)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sky.entries.forEach { t ->
                    Tile(t.label, t.label == time, Modifier.weight(1f), { s.set(Setting.WorldTime, t.label) }) { Scenery(place, t.label, light = Xc.light, Modifier.fillMaxWidth().height(46.dp)) }
                }
            }
            Line(Setting.WorldBlocks.title) { Picks(Setting.WorldBlocks.options, s.choice(Setting.WorldBlocks)) { s.set(Setting.WorldBlocks, it) } }
        }

        if (parts >= 4) Part("Glass") {
            Tiles(vm, Setting.GlassStyle, 60.dp) { name, _ -> glassSample(GlassKind.of(name)) }
            AnimatedVisibility(Xc.glass != GlassKind.SOLID) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { Dial(vm, Setting.BlurStrength, "Blur"); Dial(vm, Setting.GlassTint, "Colour") }
            }
        }

        if (parts >= 5) Part("Shapes") {
            Tiles(vm, Setting.Corners, 46.dp) { name, on ->
                val r = 14.dp.toPx() * CornerKind.of(name).times
                val w = 34.dp.toPx()
                // only the corner that changes, drawn large
                drawRoundRect(if (on) Xc.aTop else Xc.Muted, Offset(size.width / 2 - w / 2, size.height * 0.3f), Size(w * 2.4f, w * 2.4f), CornerRadius(r), style = Stroke(2.dp.toPx()))
            }
            Tiles(vm, Setting.ButtonLook, 46.dp) { name, _ ->
                val at = Offset(size.width * 0.2f, size.height * 0.28f); val sz = Size(size.width * 0.6f, size.height * 0.44f)
                val r = CornerRadius(minOf(7.dp.toPx() * Xc.corners.times, sz.height / 2))
                when (ButtonKind.of(name)) {
                    ButtonKind.FILLED -> drawRoundRect(Xc.aBase, at, sz, r)
                    ButtonKind.GLASS -> { drawRoundRect(Xc.aBase.copy(alpha = 0.34f), at, sz, r); drawRoundRect(Xc.faint(0.24f), at, sz, r, style = Stroke(1.dp.toPx())) }
                    ButtonKind.OUTLINE -> drawRoundRect(Xc.aTop, at, sz, r, style = Stroke(1.5.dp.toPx()))
                }
            }
            val font = s.choice(Setting.FontSet)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FontKind.entries.forEach { f ->
                    Tile(f.label, f.label == font, Modifier.weight(1f), { s.set(Setting.FontSet, f.label) }) {
                        Box(Modifier.fillMaxWidth().height(50.dp), contentAlignment = Alignment.Center) {
                            BasicText("Aa", style = Type.Title.copy(fontFamily = f.head, fontWeight = FontWeight.Bold, fontSize = 24.sp))
                        }
                    }
                }
            }
        }

        if (parts >= 6) Part("Layout") {
            Tiles(vm, Setting.TabsPlace, 52.dp) { name, on ->
                screen { w, h ->
                    val c = if (on) Xc.aTop else Xc.Muted
                    when (NavPlace.of(name)) {
                        NavPlace.TOP -> piece(0.06f * w, 0.1f * h, 0.88f * w, 0.17f * h, c)
                        NavPlace.BOTTOM -> piece(0.06f * w, 0.73f * h, 0.88f * w, 0.17f * h, c)
                        NavPlace.SIDE -> piece(0.06f * w, 0.1f * h, 0.12f * w, 0.8f * h, c)
                    }
                }
            }
            Tiles(vm, Setting.PanelSide, 52.dp) { name, on ->
                screen { w, h -> piece(if (name == "Left") 0.06f * w else 0.94f * w - w * Xc.panelWidth * 0.88f, 0.12f * h, w * Xc.panelWidth * 0.88f, 0.76f * h, if (on) Xc.aTop else Xc.Muted) }
            }
            Dial(vm, Setting.PanelWidth, "Page width")
            Line(Setting.UiSize.title) { Picks(Setting.UiSize.options, s.choice(Setting.UiSize)) { s.set(Setting.UiSize, it) } }
            Switches(vm, listOf(Setting.ShowCoins))
        }

        if (parts >= 7) Part("Motion and details") {
            Switches(vm, listOf(Setting.PlayerGlow, Setting.SimpleWorld, Setting.ReduceMotion, Setting.ButtonSounds, Setting.ButtonParticles))
        }
        Box(Modifier.height(2.dp))
    }
}

/** A ready-made look: the app itself wearing it, not a drawing of it. */
@Composable
private fun LookCard(l: LookCode.Ready, on: Boolean, onWear: () -> Unit) {
    val shape = soft(14.dp)
    val lit by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.tween(200), label = "lit")
    Box(
        Modifier.width(204.dp).aspectRatio(640f / 304f).clip(shape)
            .border((1f + lit).dp, androidx.compose.ui.graphics.lerp(Xc.faint(0.16f), Xc.aTop, lit), shape)
            .pressable(role = Role.RadioButton, onClick = onWear)
            .semantics(mergeDescendants = true) { contentDescription = l.name; stateDescription = if (on) "Selected" else "Not selected" },
    ) {
        ArtImage(lookArt(l.name), Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f))))
        // the name stands where the picture has no card
        val right = l.values[Setting.PanelSide.key] == "Left"
        Row(Modifier.align(if (right) Alignment.BottomEnd else Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (on) Box(Modifier.size(18.dp).clip(soft(9.dp)).background(Xc.aBase), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.CHECK, Xc.OnAccent, Modifier.size(10.dp)) }
            BasicText(l.name, style = Type.Label.copy(fontSize = 14.sp, color = Color.White))
        }
    }
}

/** Home in each ready-made look (ScreenShots.lookPictures and art/look_pictures.py). */
internal fun lookArt(name: String) = when (name) {
    "Tide" -> R.drawable.look_tide; "Grove" -> R.drawable.look_grove; "Paper" -> R.drawable.look_paper
    "Blocks" -> R.drawable.look_blocks; "Dusk" -> R.drawable.look_dusk; else -> R.drawable.look_fenix
}

/** Share and load: a look is one short code (see [LookCode]), to send or to keep as a file. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ShareRow(vm: LauncherViewModel, before: Map<String, String>?, onWear: (Map<String, String>) -> Unit, onUndo: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf<Map<String, String>?>(null) }
    var note by remember { mutableStateOf("") }
    // what the third button does now: a file is the other way to share, and to load
    var file by remember { mutableStateOf<String?>(null) }
    val clips = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    fun take(text: String?, none: String) { found = text?.let { LookCode.read(it) }; note = if (found == null) none else "" }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            take(withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)?.use { String(com.xenoorigin.xenion.core.Streams.readUpTo(it, 20_000)) } }.getOrNull() }, "No Fenix look in that file.")
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { it.write(LookCode.write(vm.settings).toByteArray()) } }.isSuccess }
            note = if (ok) "Saved." else "Couldn't save there."
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Small("Share") {
            clips.setPrimaryClip(ClipData.newPlainText("Fenix look", LookCode.write(vm.settings)))
            found = null; note = "Copied. Send it to a friend."; file = "Save as file"
        }
        Small("Load") {
            take(clips.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString(), "Copy a friend's code first."); file = "Open file"
        }
        file?.let { f -> Small(f) { runCatching { if (f == "Open file") open.launch(arrayOf("text/*", "application/octet-stream")) else save.launch("my-fenix-look.txt") } } }
        if (before != null) Small("Undo", onUndo)
    }
    val here = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(found) { if (found != null) { kotlinx.coroutines.delay(260); here.bringIntoView() } } // it opens below what can be seen
    AnimatedVisibility(found != null) {
        val look = found ?: emptyMap()
        Row(Modifier.fillMaxWidth().bringIntoViewRequester(here), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LookPicture(look, Modifier.width(150.dp))
            BasicText("Wear it?", style = Type.Label, modifier = Modifier.weight(1f))
            XenionButton("No", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { found = null; note = "" }
            XenionButton("Yes", size = ButtonSize.SM, enableParticles = false) { onWear(look); found = null; note = "" }
        }
    }
    if (note.isNotEmpty()) BasicText(note, style = Type.Small)
}

@Composable
private fun Small(label: String, onClick: () -> Unit) = XenionButton(label, variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, onClick = onClick)

/** A small picture of the world [place] at [time]. */
@Composable
private fun Scenery(place: String?, time: String?, light: Boolean, modifier: Modifier) =
    ArtImage(WorldArt.of(Island.of(place), Sky.of(time), dark = !light), modifier)

/** A look someone made, as a small picture of the app wearing it: its world, its glass and where things go. */
@Composable
private fun LookPicture(look: Map<String, String>, modifier: Modifier) {
    val t = XTheme.of(look[Setting.AppTheme.key])
    val a = look[Setting.AccentColor.key]?.let { Accent.of(it) }?.takeIf { it != Accent.AQUALIS } ?: t.accent
    val light = look[Setting.UiMode.key] == "Light"
    val solid = look[Setting.GlassStyle.key] == GlassKind.SOLID.label
    val round = CornerKind.of(look[Setting.Corners.key]).times
    val nav = NavPlace.of(look[Setting.TabsPlace.key])
    val left = look[Setting.PanelSide.key] == "Left"
    val wide = (look[Setting.PanelWidth.key]?.toIntOrNull() ?: Setting.PanelWidth.default) / 100f
    val kind = ButtonKind.of(look[Setting.ButtonLook.key])
    val shape = soft(10.dp)
    Box(modifier.aspectRatio(1.72f).clip(shape)) {
    Scenery(look[Setting.WorldPlace.key], look[Setting.WorldTime.key], light, Modifier.fillMaxSize())
    val ctx = LocalContext.current
    val you by androidx.compose.runtime.produceState(Art.ready(R.drawable.look_you)) { value = Art.read(ctx.applicationContext, R.drawable.look_you) }
    Canvas(Modifier.fillMaxSize().border(1.dp, Xc.faint(0.14f), shape)) {
        val w = size.width; val h = size.height
        // you
        val px = if (left) w * 0.8f else w * 0.2f
        val yh = h * 0.5f
        you?.let { you -> val yw = yh * you.width / you.height; drawImage(you, dstOffset = androidx.compose.ui.unit.IntOffset((px - yw / 2).toInt(), (h * 0.36f).toInt()), dstSize = androidx.compose.ui.unit.IntSize(yw.toInt(), yh.toInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium) }
        val glass = (if (light) Color.White else t.panel).copy(alpha = if (solid) 1f else 0.74f)
        val edge = (if (light) Color.Black else Color.White).copy(alpha = 0.18f)
        val r = CornerRadius(h * 0.045f * round)
        fun pane(x: Float, y: Float, pw: Float, ph: Float) {
            drawRoundRect(glass, Offset(x, y), Size(pw, ph), r); drawRoundRect(edge, Offset(x, y), Size(pw, ph), r, style = Stroke(1f))
        }
        val m = w * 0.03f
        val bar = h * 0.13f
        when (nav) {
            NavPlace.TOP -> { pane(m, m, w - 2 * m, bar); drawRoundRect(a.base, Offset(w * 0.4f, m + bar * 0.2f), Size(w * 0.12f, bar * 0.6f), r) }
            NavPlace.BOTTOM -> { pane(m, h - m - bar, w - 2 * m, bar); drawRoundRect(a.base, Offset(w * 0.4f, h - m - bar * 0.8f), Size(w * 0.12f, bar * 0.6f), r) }
            NavPlace.SIDE -> { pane(m, m, bar, h - 2 * m); drawRoundRect(a.base, Offset(m + bar * 0.2f, h * 0.36f), Size(bar * 0.6f, h * 0.12f), r) }
        }
        val x0 = if (nav == NavPlace.SIDE) m * 2 + bar else m
        val y0 = if (nav == NavPlace.TOP) m * 2 + bar else m
        val y1 = if (nav == NavPlace.BOTTOM) h - m * 2 - bar else h - m
        val pw = (w - 2 * m) * wide * 0.92f
        val x = if (left) x0 else w - m - pw
        pane(x, y0, pw, y1 - y0)
        bars(x + pw * 0.1f, y0 + (y1 - y0) * 0.16f, pw * 0.5f, if (light) Color(0xFF17131A) else Color.White, 3)
        val by = y1 - (y1 - y0) * 0.34f; val bs = Size(pw * 0.44f, (y1 - y0) * 0.22f)
        when (kind) {
            ButtonKind.FILLED -> drawRoundRect(a.base, Offset(x + pw * 0.1f, by), bs, r)
            ButtonKind.GLASS -> drawRoundRect(a.base.copy(alpha = 0.45f), Offset(x + pw * 0.1f, by), bs, r)
            ButtonKind.OUTLINE -> drawRoundRect(a.top, Offset(x + pw * 0.1f, by), bs, r, style = Stroke(1.5f))
        }
    }
    }
}

private fun DrawScope.bars(x: Float, y: Float, w: Float, c: Color, n: Int) {
    val t = 3.dp.toPx().coerceAtMost(size.height * 0.07f)
    for (i in 0 until n) drawRoundRect(c.copy(alpha = if (i == 0) 0.85f else 0.35f), Offset(x, y + i * t * 2.2f), Size(if (i == 0) w else w * (1.35f - i * 0.2f), t), CornerRadius(t / 2))
}

/** The four kinds of glass over the same stripes: what each does to a straight line. */
private fun DrawScope.glassSample(k: GlassKind) {
    val w = size.width; val h = size.height
    val a = Xc.aTop; val b = Xc.aLip
    val step = w / 9f
    fun stripes(shift: Float, alpha: Float) { for (i in -2..12) if (i % 2 == 0) drawLine(a.copy(alpha = alpha), Offset(i * step + shift + h * 0.4f, 0f), Offset(i * step + shift, h), step * 0.55f) }
    drawRect(b); stripes(0f, 0.75f)
    val x0 = w * 0.24f; val x1 = w * 0.76f; val y0 = h * 0.2f; val y1 = h * 0.8f
    val r = CornerRadius(9.dp.toPx() * Xc.corners.times.coerceAtMost(1.4f))
    val p = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(androidx.compose.ui.geometry.Rect(x0, y0, x1, y1), r)) }
    val base = if (Xc.light) Color.White else Xc.theme.panel
    drawContext.canvas.save(); drawContext.canvas.clipPath(p)
    when (k) {
        GlassKind.LIQUID, GlassKind.CLEAR -> {
            drawRect(b); stripes(step * 0.9f, if (k == GlassKind.CLEAR) 0.75f else 0.5f)
            drawRect(base.copy(alpha = if (k == GlassKind.CLEAR) 0.22f else 0.45f))
        }
        GlassKind.FROSTED -> { drawRect(b); drawRect(a.copy(alpha = 0.36f)); drawRect(base.copy(alpha = 0.5f)) }
        GlassKind.SOLID -> drawRect(base)
    }
    drawContext.canvas.restore()
    drawPath(p, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.35f)), Offset(x0, y0), Offset(x1, y1)), style = Stroke(1.2.dp.toPx()))
}

private fun DrawScope.screen(draw: DrawScope.(Float, Float) -> Unit) {
    val h = size.height * 0.64f; val w = minOf(h * 1.8f, size.width * 0.8f)
    drawContext.transform.translate((size.width - w) / 2, (size.height - h) / 2)
    drawRoundRect(Xc.faint(0.24f), Offset.Zero, Size(w, h), CornerRadius(4.dp.toPx()), style = Stroke(1.dp.toPx()))
    draw(w, h)
}
private fun DrawScope.piece(x: Float, y: Float, w: Float, h: Float, c: Color) = drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(2.dp.toPx()))

// ---- the pieces every part is built from

@Composable
private fun Part(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText(title, style = Type.Label.copy(fontSize = 15.sp))
        content()
    }
}

/** One tile per option of [set], each with its own drawing. */
@Composable
private fun Tiles(vm: LauncherViewModel, set: Setting.Choice, height: Dp, draw: DrawScope.(String, Boolean) -> Unit) {
    val now = vm.settings.choice(set)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        set.options.forEach { o ->
            Tile(o, o == now, Modifier.weight(1f), { vm.settings.set(set, o) }) { Canvas(Modifier.fillMaxWidth().height(height)) { draw(o, o == now) } }
        }
    }
}

@Composable
private fun Tile(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit, picture: @Composable () -> Unit) {
    val shape = soft(12.dp)
    Column(
        modifier.clip(shape).background(if (on) Xc.aBase.copy(alpha = 0.18f) else Xc.Fill)
            .border(if (on) 1.5.dp else 1.dp, if (on) Xc.aTop else Color.Transparent, shape)
            .pressable(role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = if (on) "Selected" else "Not selected" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        picture()
        BasicText(label, style = Type.Small.copy(color = if (on) Xc.Text else Xc.Muted), maxLines = 1, modifier = Modifier.padding(top = 5.dp, bottom = 7.dp))
    }
}

@Composable
private fun Dial(vm: LauncherViewModel, set: Setting.Slider, name: String) = Line(name) {
    XSlider(vm.settings.int(set), set.min, set.max, set.step, set.unit) { vm.settings.set(set, it) }
}

@Composable
private fun Line(name: String, content: @Composable () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    BasicText(name, style = Type.Body, modifier = Modifier.weight(1f)); content()
}

@Composable
private fun Switches(vm: LauncherViewModel, list: List<Setting.Toggle>) = Column {
    list.forEach { t -> Line(t.title) { XSwitch(vm.settings.bool(t)) { vm.settings.set(t, it) } } }
}

/** A row of words where the picked one is lit: for choices that need no drawing. */
@Composable
internal fun Picks(options: List<String>, picked: String, onPick: (String) -> Unit) {
    val shape = soft(12.dp)
    Row(Modifier.clip(shape).background(Xc.Fill).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { o ->
            val on = o == picked
            Box(
                Modifier.height(36.dp).clip(soft(10.dp)).background(if (on) Xc.aBase else Color.Transparent)
                    .pressable(role = Role.RadioButton) { onPick(o) }.semantics { contentDescription = o; stateDescription = if (on) "Selected" else "Not selected" }
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center,
            ) { BasicText(o, style = Type.Small.copy(fontWeight = FontWeight.Medium, color = if (on) Xc.OnAccent else Xc.Muted), maxLines = 1) }
        }
    }
}
