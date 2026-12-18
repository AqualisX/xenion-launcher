package com.xenoorigin.xenion.cloud

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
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
    /** (ID token, raw nonce), or null if the player closed the sheet or Google sign-in isn't there. */
    suspend fun idToken(activity: Activity, webClientId: String): Pair<String, String>? {
        if (webClientId.isBlank()) return null
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val hashed = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }
        val option = GetSignInWithGoogleOption.Builder(webClientId).setNonce(hashed).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return runCatching {
            val cred = CredentialManager.create(activity).getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
                GoogleIdTokenCredential.createFrom(cred.data).idToken to raw
            else null
        }.getOrNull()
    }
}
