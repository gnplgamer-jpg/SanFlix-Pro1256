package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.firebase.FirebaseBootstrap
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "SanFlixAuth"
const val SANFLIX_ADMIN_EMAIL = "chanelentertainment93@gmail.com"

fun FirebaseUser?.resolveEffectiveEmail(): String? {
    if (this == null) return null
    val direct = email?.trim()
    if (!direct.isNullOrEmpty()) return direct
    return providerData.firstOrNull { !it.email.isNullOrBlank() }?.email?.trim()
}

fun FirebaseUser?.isSanFlixAdmin(): Boolean {
    return this != null && resolveEffectiveEmail().equals(SANFLIX_ADMIN_EMAIL, ignoreCase = true)
}

private fun isFirebaseReady(context: Context): Boolean =
    FirebaseBootstrap.isFirebaseReady(context)

private fun resolveDefaultWebClientId(context: Context): String? =
    FirebaseBootstrap.resolveDefaultWebClientId(context)

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

suspend fun attemptAutoSignIn(
    activity: Activity,
    credentialManager: CredentialManager
): FirebaseUser? {
    if (!isFirebaseReady(activity)) return null
    val webClientId = resolveDefaultWebClientId(activity) ?: return null
    val googleIdOption = GetGoogleIdOption.Builder()
        .setServerClientId(webClientId)
        .setFilterByAuthorizedAccounts(true)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val user = Firebase.auth.signInWithCredential(firebaseCred).await().user
            if (user != null) {
                runCatching { user.reload().await() }
                runCatching { user.getIdToken(true).await() }
            }
            Firebase.auth.currentUser ?: user
        } else {
            null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: NoCredentialException) {
        Log.d(TAG, "No authorized credential for auto sign-in: ${e.message}")
        null
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Silent auto sign-in cancelled by user", e)
        null
    } catch (e: Exception) {
        Log.d(TAG, "Silent auto sign-in skipped: ${e.message}")
        null
    }
}

suspend fun onGoogleSignInClicked(
    activity: Activity,
    credentialManager: CredentialManager
): Result<FirebaseUser> {
    return try {
        if (!isFirebaseReady(activity)) {
            return Result.failure(
                IllegalStateException(
                    "Firebase is not configured in this APK build (google-services.json missing)."
                )
            )
        }
        val webClientId = resolveDefaultWebClientId(activity)
            ?: return Result.failure(
                IllegalStateException(
                    "Google Sign-In is not configured in this APK build (default_web_client_id missing)."
                )
            )
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val user = Firebase.auth.signInWithCredential(firebaseCred).await().user
                ?: return signInWithGoogleWebOAuth(activity)
            runCatching { user.reload().await() }
            runCatching { user.getIdToken(true).await() }
            Result.success(Firebase.auth.currentUser ?: user)
        } else {
            Log.w(TAG, "Non-GoogleIdToken credential type (${credential.type}) — falling back to Google Web OAuth")
            signInWithGoogleWebOAuth(activity)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
        Result.failure(
            IllegalStateException("Google Sign-In cancelled. Use 'Web Login' to sign in with Gmail & password.")
        )
    } catch (e: NoCredentialException) {
        Log.w("Auth", "No device Google credential available — launching Google Web OAuth fallback", e)
        signInWithGoogleWebOAuth(activity)
    } catch (e: GetCredentialProviderConfigurationException) {
        Log.w("Auth", "Credential Manager provider unavailable — launching Google Web OAuth fallback", e)
        signInWithGoogleWebOAuth(activity)
    } catch (e: GetCredentialUnsupportedException) {
        Log.w("Auth", "Credential Manager unsupported — launching Google Web OAuth fallback", e)
        signInWithGoogleWebOAuth(activity)
    } catch (e: GetCredentialException) {
        Log.w("Auth", "Credential Manager error (${e.type}) — launching Google Web OAuth fallback", e)
        signInWithGoogleWebOAuth(activity)
    } catch (e: Exception) {
        Log.w("Auth", "Google Sign-In failed (${e.javaClass.simpleName}: ${e.message}) — trying Web OAuth fallback", e)
        signInWithGoogleWebOAuth(activity)
    }
}

/**
 * Interactive Google OAuth Web flow via Firebase Auth (`google.com` provider).
 * Opens Google's official sign-in & account creation page in Chrome Custom Tabs so users can
 * manually type their Gmail + password or create a Google account even when Android Credential Manager
 * has no saved account or an APK signing SHA-1 mismatch occurs.
 */
suspend fun signInWithGoogleWebOAuth(activity: Activity): Result<FirebaseUser> {
    return try {
        if (!isFirebaseReady(activity)) {
            return Result.failure(
                IllegalStateException("Firebase is not configured in this APK build.")
            )
        }
        val auth = Firebase.auth
        val pendingResult = runCatching { auth.pendingAuthResult?.await() }.getOrNull()
        val authResult = pendingResult ?: run {
            val provider = OAuthProvider.newBuilder("google.com")
                .setScopes(listOf("email", "profile"))
                .addCustomParameter("prompt", "select_account")
                .build()
            auth.startActivityForSignInWithProvider(activity, provider).await()
        }
        val user = authResult.user
            ?: return Result.failure(
                IllegalStateException("Google Web Login finished but user session was empty. Please try again.")
            )
        runCatching { user.reload().await() }
        runCatching { user.getIdToken(true).await() }
        Result.success(auth.currentUser ?: user)
    } catch (e: CancellationException) {
        throw e
    } catch (e: android.content.ActivityNotFoundException) {
        Log.e("Auth", "No browser available for Google Web OAuth", e)
        Result.failure(IllegalStateException("No web browser found on this device to open Google Sign-In."))
    } catch (e: com.google.firebase.auth.FirebaseAuthException) {
        Log.e("Auth", "Firebase Web OAuth error [${e.errorCode}]: ${e.message}", e)
        val friendly = when (e.errorCode) {
            "ERROR_WEB_CONTEXT_CANCELED", "ERROR_CANCELED" ->
                "Google Web Login was closed before finishing."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error connecting to Google Sign-In. Check your internet and retry."
            "ERROR_WEB_INTERNAL_ERROR", "ERROR_INTERNAL_ERROR" ->
                "Google Sign-In could not open Chrome/WebView cleanly. Please check Chrome or internet connection and try again."
            else -> e.message?.takeIf { it.isNotBlank() } ?: "Google Web Login failed (${e.errorCode})."
        }
        Result.failure(IllegalStateException(friendly, e))
    } catch (e: Exception) {
        Log.e("Auth", "Google Web OAuth sign-in failed: ${e.message}", e)
        val msg = e.message?.takeIf { it.isNotBlank() && !it.contains("unexpected", ignoreCase = true) }
            ?: "Google Sign-In could not complete. Check your internet or Chrome browser and try again."
        Result.failure(IllegalStateException(msg, e))
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "ClearCredentialState notice: ${e.message}")
            }
            runCatching { Firebase.auth.signOut() }
                .onFailure { err -> Log.w(TAG, "Firebase signOut skipped: ${err.message}") }
        }
        onSignOutComplete()
    }
}
