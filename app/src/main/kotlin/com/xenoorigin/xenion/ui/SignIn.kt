package com.xenoorigin.xenion.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.BuildConfig
import com.xenoorigin.xenion.cloud.Cloud
import com.xenoorigin.xenion.cloud.GoogleSignIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the sign-in sheet says for each answer. */
internal fun signInMessage(r: Cloud.Result): String? = when (r) {
    Cloud.Result.OK -> null
    Cloud.Result.CHECK_EMAIL -> "Check your email and tap the link to confirm your account, then sign in here."
    Cloud.Result.WRONG -> "Wrong email or password."
    Cloud.Result.TAKEN -> "That email already has an account. Sign in instead."
    Cloud.Result.WEAK -> "Pick a stronger password: at least 8 characters, with letters and numbers."
    Cloud.Result.OFFLINE -> "Couldn't reach Fenix. Check your connection."
    Cloud.Result.NO_MAIL -> "Fenix can't send mail to that address yet, so the account wasn't made."
    Cloud.Result.BAD_MAIL -> "That email address doesn't work. Check it, or try another."
    Cloud.Result.GOOGLE -> "Google sign-in was refused by Fenix. Try again in a few minutes."
    Cloud.Result.SLOW -> "Too many tries. Wait a minute and try again."
}

private fun Context.activity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/**
 * Sign in to (or make) a Fenix ID, with Google or an email and password. Optional: it keeps
 * your Fenix Coins, items, profile and friends if you change or reset your phone.
 */
@Composable
fun SignInSheet(
    vm: LauncherViewModel, googleClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID,
    /** asks Google who you are; tests answer in its place */
    google: suspend (Activity, String) -> GoogleSignIn.Answer = GoogleSignIn::ask,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun run(block: suspend () -> Cloud.Result) {
        if (busy) return
        busy = true; message = null
        scope.launch {
            val r = block()
            busy = false
            if (r == Cloud.Result.OK) vm.afterSignIn() else message = signInMessage(r)
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).pressable(onClick = onClose)
            .semantics { contentDescription = "Close sign in" },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(16.dp).clip(soft(22.dp)).background(Xc.Panel)
                .pressable {}.verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText("Fenix ID", style = Type.Title.copy(fontSize = 20.sp), modifier = Modifier.weight(1f))
                Box(Modifier.size(36.dp).clip(CircleShape).pressable(onClick = onClose).semantics { contentDescription = "Close" }, contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.CLOSE, Xc.Muted, Modifier.size(14.dp))
                }
            }
            if (!vm.cloudOn) {
                AqNote("Accounts aren't set up in this build.")
                return@Column
            }
            AqNote("Your ID in this app, for friends, your profile and your items. It is not your Minecraft account.")
            if (googleClientId.isNotBlank()) {
                AqButton("Continue with Google", filled = false, enabled = !busy) {
                    val act = ctx.activity() ?: return@AqButton
                    busy = true; message = null
                    scope.launch {
                        when (val got = google(act, googleClientId)) {
                            is GoogleSignIn.Answer.Failed -> { busy = false; message = got.why }
                            is GoogleSignIn.Answer.Token -> {
                                val r = withContext(Dispatchers.IO) { Cloud.signInGoogle(ctx.filesDir, got.idToken, got.rawNonce) }
                                busy = false
                                if (r == Cloud.Result.OK) vm.afterSignIn() else message = signInMessage(r)
                            }
                        }
                    }
                }
                AqNote("or with email", Modifier.align(Alignment.CenterHorizontally))
            }
            AqField(email, { email = it.trim() }, "Email", keyboard = KeyboardType.Email)
            AqField(password, { password = it }, "Password", password = true, max = 72)
            message?.let { AqNote(it, color = Xc.Accent) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // The buttons stay tappable: a button that only goes dim doesn't say what's missing.
                fun missing(): String? = when {
                    email.isBlank() || password.isEmpty() -> "Type your email and a password first."
                    !email.contains('@') -> "That doesn't look like an email address. It needs an @, like name@gmail.com."
                    else -> null
                }
                AqButton(if (busy) "Please wait…" else "Sign in", filled = true, enabled = !busy, modifier = Modifier.weight(1f)) {
                    missing()?.let { message = it; return@AqButton }
                    run { withContext(Dispatchers.IO) { Cloud.signInEmail(ctx.filesDir, email, password) } }
                }
                AqButton("Create account", filled = false, enabled = !busy, modifier = Modifier.weight(1f)) {
                    missing()?.let { message = it; return@AqButton }
                    if (password.length < 8 || password.none { it.isDigit() } || password.none { it.isLetter() }) {
                        message = signInMessage(Cloud.Result.WEAK); return@AqButton
                    }
                    run { withContext(Dispatchers.IO) { Cloud.signUpEmail(ctx.filesDir, email, password) } }
                }
            }
            BasicText(
                "Forgot password?",
                style = Type.Small.copy(color = Xc.Accent, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clip(soft(6.dp)).pressable(enabled = !busy && email.contains('@')) {
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { Cloud.resetPassword(email) }
                        message = when (r) {
                            null -> signInMessage(Cloud.Result.OFFLINE)
                            else -> "If that email has an account, a link to set a new password is on its way."
                        }
                    }
                }.padding(vertical = 6.dp),
            )
            AqNote("Your email is only used to sign you in. Friends never see it.")
        }
    }
}
