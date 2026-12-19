package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pixel.XenionButton
import dev.chrisbanes.haze.HazeState

/** ข้อความข้อตกลงและข้อมูลผู้พัฒนา (เปลี่ยนเวอร์ชันข้อตกลง = ผู้ใช้ต้องกดยอมรับใหม่) */
object Legal {
    const val TERMS_VERSION = 1

    // TODO: ใส่ชื่อผู้พัฒนาและช่องทางติดต่อ (ผู้ใช้จะกรอกทีหลัง)
    const val DEVELOPER = ""
    const val CONTACT = ""

    val developerLine get() = "Developer: ${DEVELOPER.ifBlank { "to be added" }}  ·  Contact: ${CONTACT.ifBlank { "to be added" }}"

    val SECTIONS = listOf(
        "What Aqualis is" to
            "Aqualis Client is an unofficial launcher for Minecraft: Java Edition on Android. " +
            "NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT. " +
            "It does not include any game files: each player downloads them from Mojang, and you need to own Minecraft: Java Edition to play.",
        "What stays on this phone" to
            "Your accounts (offline names and Microsoft sign-in tokens), settings, mods, worlds, screenshots and logs are kept on this phone. " +
            "Aqualis has no analytics, no ads and no tracking. Its own server (Supabase) holds only the optional things below: the player list, your Aqua Coins and items, and an Aqualis account if you make one.",
        "Who Aqualis talks to" to
            "To work, Aqualis connects to: Mojang and Microsoft/Xbox (game files and sign-in), Modrinth (mod search, downloads, and checking mods by their file fingerprint), " +
            "FabricMC (the Fabric loader) and GitHub (app updates and news). Like any download, these services see your IP address " +
            "and handle it under their own privacy policies. If you turn on the Aqualis player list, it also talks to Supabase (supabase.com), which hosts that list.",
        "Aqualis player list (optional)" to
            "Off unless you turn on \"Show to other Aqualis players\" (Client menu > Aqualis mark). When on, Aqualis sends your player name, " +
            "your Minecraft UUID and your Aqualis cape design (only the built-in designs, never your own picture) to the Aqualis player list, " +
            "and sends the names of players near you in game to check which of them use Aqualis. Nothing else is stored: no email, no IP address, no chat. " +
            "Players not seen for 30 days are not shown. Turning it off removes your entry the next time you play. " +
            "While it is on and you play on a server, the emotes you play are sent live, with your player name, to other Aqualis players " +
            "on that server (the server is identified by a hash, not its address). Emotes are not stored.",
        "Aqua Coins and the Shop" to
            "Your coins and the items you own are kept on the Aqualis server so they can't be faked. Without an account they are filed " +
            "under a random key made on this phone, not your name. \"Delete my Aqualis data\" in Settings removes them.",
        "Aqualis account, profile and friends (optional)" to
            "You never need an account to play. If you make one (with Google or an email), the Aqualis server keeps your email, " +
            "your coins and items, your profile name, banner and friend code, and your friends list. Other players never see your email. " +
            "While you play, friends see that you're online, the version you play and the server: \"Singleplayer\", the server's name, " +
            "or \"A private server\" for an IP address or a home network. They never see an IP address. Turn this off with " +
            "\"Show friends what I play\" in Edit profile. \"Delete my Aqualis data\" deletes the account and everything in it.",
        "Play recap (optional)" to
            "If you turn on Play recap, Aqualis counts how long you play each version so it can show you a year-end recap. " +
            "It is off unless you choose it, it stays on this phone and is never sent anywhere. You can turn it off any time in Settings.",
        "Lyrics and kill effects (optional)" to
            "Lyrics are off unless you turn them on and allow music access. Then Aqualis reads which song is playing on this phone " +
            "and sends its title, artist, album and length to LRCLIB (lrclib.net) to get the words; nothing else about you is sent. " +
            "Kill effects are drawn only on your screen and send nothing.",
        "Mods and the game engine" to
            "Mods come from third parties and you install them at your own risk. The game engine is a modified version of Amethyst-Android " +
            "(a PojavLauncher fork) under the GNU LGPL v3.0; its source code is at github.com/XenoORIGIN/aqualis-engine. " +
            "Aqualis is provided as is, without any warranty.",
    )

    const val AI_NOTICE =
        "Aqualis is built mainly with the help of AI, with a person deciding what goes in and testing it. " +
            "We check what we can, but there may be mistakes. If you are not comfortable using an app made this way, " +
            "you are free to uninstall it. Nothing is lost on our side: your data was never sent to us."

    val GUIDE = listOf(
        "Pick a version" to "Open Versions, choose a Minecraft release (or a Fabric one for mods) and install it. It downloads straight from Mojang.",
        "Add an account" to "Accounts holds your player names. Microsoft sign-in is coming once Mojang approves the app.",
        "Add mods" to "In Mods, search Modrinth and install a mod for the version you play. Each version keeps its own mods.",
        "Play" to "Back on Home, tap Play. In game, the menu button opens settings, controls and performance stats.",
    )
}

/**
 * ครั้งแรกที่เปิดแอป: ข้อตกลง → แจ้งว่าพัฒนาด้วย AI → เลือกธีม → ตั้งชื่อ + เลือกเก็บสถิติการเล่น → แนะนำการใช้งาน (ข้ามได้)
 * ไม่ยอมรับ = ปิดแอป (ผู้ใช้ถอนการติดตั้งเองได้)
 */
@Composable
fun Onboarding(vm: LauncherViewModel, haze: HazeState, reduced: Boolean, onDone: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    val ctx = LocalContext.current
    fun quit() { (ctx as? android.app.Activity)?.finishAffinity() }
    Box(
        Modifier.fillMaxSize().background(Surf.App.copy(alpha = 0.55f))
            .clickable(androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(vertical = 18.dp).widthIn(max = 640.dp).fillMaxWidth(0.82f).fillMaxHeight()
                .glass(haze, 16.dp).padding(horizontal = 26.dp, vertical = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                XenionMark(26.dp)
                BasicText("Aqualis", style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp))
                Spacer(Modifier.weight(1f))
                StepDots(step, 5)
            }
            AnimatedContent(
                step,
                Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp),
                transitionSpec = {
                    if (reduced) fadeIn(tween(120)) togetherWith fadeOut(tween(80))
                    else {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { dir * it / 6 } + fadeIn(tween(260)))
                            .togetherWith(slideOutHorizontally(tween(240)) { -dir * it / 8 } + fadeOut(tween(160)))
                    }
                },
                label = "step",
            ) { s ->
                when (s) {
                    0 -> TermsStep(onDecline = ::quit) { step = 1 }
                    1 -> AiStep(onLeave = ::quit) { step = 2 }
                    2 -> ThemeStep(vm, onBack = { step = 1 }) { step = 3 }
                    3 -> SetupStep(vm, onBack = { step = 2 }) { step = 4 }
                    else -> GuideStep(onDone)
                }
            }
        }
    }
}

@Composable
private fun StepDots(current: Int, count: Int) {
    Row(
        Modifier.semantics { stateDescription = "Step ${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            val on = i == current
            val w by androidx.compose.animation.core.animateDpAsState(if (on) 18.dp else 6.dp, tween(260), label = "dot")
            Box(Modifier.width(w).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (i <= current) Xc.Accent else Color.White.copy(alpha = 0.18f)))
        }
    }
}

@Composable
private fun StepTitle(title: String, sub: String? = null) {
    BasicText(title, Modifier.semantics { heading() }, style = Type.Title.copy(fontSize = 24.sp))
    if (sub != null) BasicText(sub, Modifier.padding(top = 4.dp), style = Type.Body.copy(color = Xc.Muted, fontSize = 13.sp, lineHeight = 19.sp))
}

@Composable
private fun Footer(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
        content()
    }
}

@Composable
private fun TermsStep(onDecline: () -> Unit, onAgree: () -> Unit) {
    var agreed by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        StepTitle("Welcome to Aqualis", "Before you start, here is what Aqualis does with your data. Please read it.")
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp).glassChip(10.dp).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Legal.SECTIONS.forEach { (h, body) ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    BasicText(h, style = Type.Label.copy(fontSize = 14.sp))
                    BasicText(body, style = Type.Body.copy(color = Xc.Text.copy(alpha = 0.82f), lineHeight = 19.sp))
                }
            }
            BasicText(Legal.developerLine, style = Type.Small)
        }
        Row(
            Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp))
                .pressable(role = Role.Checkbox) { agreed = !agreed }
                .semantics { stateDescription = if (agreed) "Checked" else "Not checked" }
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CheckBox(agreed)
            BasicText("I have read and agree to these terms", style = Type.Body.copy(fontSize = 14.sp))
        }
        Footer {
            XenionButton("Decline and close", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, onClick = onDecline)
            XenionButton("Agree and continue", enabled = agreed, size = ButtonSize.SM, enableParticles = false, onClick = onAgree)
        }
    }
}

@Composable
fun CheckBox(on: Boolean) {
    val bg by androidx.compose.animation.animateColorAsState(if (on) ButtonVariant.EMERALD.base else Color.Transparent, tween(180), label = "cb")
    Box(
        Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(bg)
            .border(1.5.dp, if (on) ButtonVariant.EMERALD.rim else Color.White.copy(alpha = 0.35f), RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Canvas(Modifier.size(12.dp)) {
            val w = size.width
            drawLine(Color.White, Offset(w * 0.08f, w * 0.52f), Offset(w * 0.4f, w * 0.82f), 2.2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.4f, w * 0.82f), Offset(w * 0.94f, w * 0.18f), 2.2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

@Composable
private fun AiStep(onLeave: () -> Unit, onOk: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        StepTitle("Made with AI")
        Column(Modifier.weight(1f).fillMaxWidth().padding(top = 14.dp).glassChip(10.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicText(Legal.AI_NOTICE, style = Type.Body.copy(fontSize = 14.sp, lineHeight = 21.sp))
            BasicText(
                "To uninstall: tap \"Uninstall\" below, or long-press the Aqualis icon and choose Uninstall.",
                style = Type.Small.copy(lineHeight = 18.sp),
            )
        }
        Footer {
            XenionButton("Uninstall", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                runCatching {
                    ctx.startActivity(
                        android.content.Intent(android.content.Intent.ACTION_DELETE, android.net.Uri.parse("package:${ctx.packageName}")),
                    )
                }.onFailure { onLeave() }
            }
            XenionButton("I understand", size = ButtonSize.SM, enableParticles = false, onClick = onOk)
        }
    }
}

@Composable
private fun ThemeStep(vm: LauncherViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    vm.settingsRev.let { }
    val current = vm.settings.choice(Setting.AppTheme)
    Column(Modifier.fillMaxSize()) {
        StepTitle("Pick a look", "Plain black, or a picture behind everything. You can change it later in Settings.")
        Row(Modifier.weight(1f).fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            XTheme.entries.forEach { t ->
                val on = t.label == current
                Column(
                    Modifier.weight(1f).fillMaxHeight().glassChip(12.dp, selected = on)
                        .pressable(role = Role.RadioButton) { vm.settings.set(Setting.AppTheme, t.label) }
                        .semantics { stateDescription = if (on) "Selected" else "Not selected" }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.weight(1f).fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(12.dp)).background(t.bg)) {
                        if (t.wall != 0) Image(androidx.compose.ui.res.painterResource(t.wall), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        else GlowField(t.glow, still = true, Modifier.fillMaxSize())
                        Box(
                            Modifier.align(Alignment.BottomStart).padding(8.dp).size(36.dp, 10.dp).clip(RoundedCornerShape(5.dp))
                                .background(Brush.horizontalGradient(listOf(t.link, t.bar))),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CheckBox(on)
                        BasicText(t.label, style = Type.Label)
                    }
                }
            }
        }
        Footer {
            XenionButton("Back", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, onClick = onBack)
            XenionButton("Continue", size = ButtonSize.SM, enableParticles = false, onClick = onNext)
        }
    }
}

@Composable
private fun SetupStep(vm: LauncherViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    vm.settingsRev.let { }
    val hasAccount = vm.accounts.activeAccount != null
    var name by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        StepTitle("Set up", "Both are optional. You can change them later.")
        Column(Modifier.weight(1f).fillMaxWidth().padding(top = 14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.fillMaxWidth().glassChip(10.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText("Player name", style = Type.Label)
                if (hasAccount) BasicText("You already have an account: ${vm.accounts.activeAccount?.name}.", style = Type.Small)
                else {
                    BasicTextField(
                        name, { name = it.take(16); error = null },
                        singleLine = true,
                        textStyle = Type.Body.copy(fontSize = 16.sp),
                        cursorBrush = SolidColor(Xc.Accent),
                        modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.25f)).border(1.dp, Surf.Border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .semantics { contentDescription = "Player name" },
                    )
                    BasicText(
                        error ?: "3–16 letters, numbers or _. This makes an offline account; Microsoft sign-in comes later.",
                        style = Type.Small.copy(color = if (error != null) Color(0xFFFF9C9C) else Xc.Muted),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().glassChip(10.dp).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    BasicText("Play recap", style = Type.Label)
                    BasicText(
                        "Count how long you play for a year-end recap. Stays on this phone, never sent anywhere. Off by default.",
                        style = Type.Small.copy(lineHeight = 17.sp),
                    )
                }
                XSwitch(vm.settings.bool(Setting.PlayRecap)) { vm.settings.set(Setting.PlayRecap, it) }
            }
        }
        Footer {
            XenionButton("Back", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, onClick = onBack)
            XenionButton("Continue", size = ButtonSize.SM, enableParticles = false) {
                val n = name.trim()
                if (hasAccount || n.isEmpty()) onNext()
                else { error = vm.addOffline(n); if (error == null) onNext() }
            }
        }
    }
}

@Composable
private fun GuideStep(onDone: () -> Unit) {
    var i by rememberSaveable { mutableStateOf(0) }
    val last = i == Legal.GUIDE.lastIndex
    Column(Modifier.fillMaxSize()) {
        StepTitle("Quick guide", "${i + 1} of ${Legal.GUIDE.size}")
        AnimatedContent(i, Modifier.weight(1f).fillMaxWidth().padding(top = 14.dp), transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(140)) }, label = "slide") { k ->
            val (t, b) = Legal.GUIDE[k]
            Column(Modifier.fillMaxSize().glassChip(10.dp).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                BasicText("${k + 1}", style = Type.Title.copy(fontSize = 34.sp, color = Xc.Accent))
                BasicText(t, style = Type.Title.copy(fontSize = 20.sp))
                BasicText(b, style = Type.Body.copy(fontSize = 14.sp, lineHeight = 21.sp, color = Xc.Text.copy(alpha = 0.85f)))
            }
        }
        Footer {
            if (!last) XenionButton("Skip", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, onClick = onDone)
            if (i > 0) XenionButton("Back", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { i-- }
            XenionButton(if (last) "Start playing" else "Next", size = ButtonSize.SM, enableParticles = false) { if (last) onDone() else i++ }
        }
    }
}
