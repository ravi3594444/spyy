package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun resolveDefaultWebClientId(context: Context): String? {
    return try {
        context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}

private fun getAppSigningSha1(context: Context): String? {
    return runCatching {
        val pm = context.packageManager
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return null
            val sigs = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            sigs.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return null

        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrNull()
}

private fun buildDiagnosticSuffix(context: Context, clientId: String?): String {
    val sha1 = getAppSigningSha1(context) ?: "unknown"
    val clientPrefix = clientId?.take(18)?.plus("...") ?: "missing"
    return "\nAPK SHA-1: $sha1\nClient: $clientPrefix"
}

private fun formatGoogleSignInError(context: Context, clientId: String?, error: Throwable): String {
    val raw = error.localizedMessage ?: error.message.orEmpty()
    val lower = raw.lowercase()
    val diag = buildDiagnosticSuffix(context, clientId)

    return when {
        lower.contains("28444") ||
            lower.contains("developer console") ||
            lower.contains("developer_error") ||
            lower.contains("10:") ||
            lower.contains("sha") -> {
            "Google Sign-In config mismatch (SHA-1 or OAuth client not matched in Firebase).$diag"
        }
        lower.contains("16:") || lower.contains("reauth") -> {
            "Google account sign-in was rejected by Play Services ($raw). Check that APK SHA-1 matches Firebase.$diag"
        }
        error is NoCredentialException || lower.contains("no credential") || lower.contains("cannot find a matching") -> {
            "No matching Google credential found or APK SHA-1 not registered in Firebase.$diag"
        }
        lower.contains("network") -> {
            "Network error during Google Sign-In. Check your internet connection and try again."
        }
        raw.isNotBlank() -> "$raw$diag"
        else -> "Google Sign-In failed (${error::class.java.simpleName}).$diag"
    }
}

private fun isRecoverableGoogleConfigCancel(message: String?): Boolean {
    val lower = message?.lowercase().orEmpty()
    return lower.contains("28444") ||
        lower.contains("developer console") ||
        lower.contains("developer_error") ||
        lower.contains("not set up correctly") ||
        lower.contains("16:") ||
        lower.contains("10:") ||
        lower.contains("reauth") ||
        lower.contains("blocked") ||
        lower.contains("failed") ||
        lower.contains("sha")
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
): Job? {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return null
    }
    val clientId = resolveDefaultWebClientId(context)
    if (clientId == null) {
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return scope.launch {
        try {
            val activityContext = context.findActivity() ?: context
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: (String?) -> Unit = {},
) {
    val clientId = resolveDefaultWebClientId(context)
    if (clientId == null) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to open Google Sign-In dialog from current context.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                if (isRecoverableGoogleConfigCancel(e.message)) {
                    onAuthError(formatGoogleSignInError(context, clientId, e))
                } else {
                    val detail = e.message?.takeIf { it.isNotBlank() } ?: "dismissed"
                    onAuthCancelled("Sign-in closed ($detail).${buildDiagnosticSuffix(context, clientId)}")
                }
                return@launch
            } catch (primaryError: GetCredentialException) {
                // Retry once with a separate single-option GetGoogleIdOption request
                Log.w(TAG, "Primary Google Sign-In request failed (${primaryError.type}): ${primaryError.message}; trying Google ID option fallback")
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                try {
                    credentialManager.getCredential(activity, fallbackRequest).credential
                } catch (e: GetCredentialCancellationException) {
                    Log.w(TAG, "Google Sign-In fallback cancelled or dismissed: ${e.message}", e)
                    if (isRecoverableGoogleConfigCancel(e.message)) {
                        onAuthError(formatGoogleSignInError(context, clientId, e))
                    } else {
                        val detail = e.message?.takeIf { it.isNotBlank() } ?: "dismissed"
                        onAuthCancelled("Sign-in closed ($detail).${buildDiagnosticSuffix(context, clientId)}")
                    }
                    return@launch
                } catch (_: Exception) {
                    throw primaryError
                }
            }

            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned by Google Sign-In.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            val detail = e.message?.takeIf { it.isNotBlank() } ?: "dismissed"
            onAuthCancelled("Sign-in closed ($detail).${buildDiagnosticSuffix(context, clientId)}")
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(formatGoogleSignInError(context, clientId, e))
        }
    }
}

fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeSignOut: () -> Unit = {},
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
