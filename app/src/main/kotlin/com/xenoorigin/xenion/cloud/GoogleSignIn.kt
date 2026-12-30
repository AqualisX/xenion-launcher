package com.xenoorigin.xenion.cloud

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * "Continue with Google" through Android's Credential Manager. Google gets the SHA-256 of a fresh
 * random nonce and puts it in the ID token; Supabase gets the raw nonce and checks the two match, so a
 * stolen ID token can't be replayed. No Google password or client secret ever touches this app.
 */
object GoogleSignIn {
    sealed interface Answer {
        data class Token(val idToken: String, val rawNonce: String) : Answer
        /** It didn't work; [why] is what to show, with Google's own words so a wrong setting can be found. */
        data class Failed(val why: String) : Answer
    }

    suspend fun ask(activity: Activity, webClientId: String): Answer {
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val hashed = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }
        val option = GetSignInWithGoogleOption.Builder(webClientId).setNonce(hashed).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val cred = CredentialManager.create(activity).getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
                Answer.Token(GoogleIdTokenCredential.createFrom(cred.data).idToken, raw)
            else Answer.Failed("Google sign-in gave back something else.")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Answer.Failed(why("Google sign-in was closed before it finished.", e.errorMessage))
        } catch (e: Exception) {
            Answer.Failed(why("Google sign-in didn't work on this phone.", e.message ?: e.javaClass.simpleName))
        }
    }

    private fun why(says: String, detail: CharSequence?): String =
        detail?.toString()?.trim()?.take(120)?.takeIf { it.isNotEmpty() }?.let { "$says ($it)" } ?: says
}
