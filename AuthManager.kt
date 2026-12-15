package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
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

/**
 * Recovers a completed Firebase Web OAuth session if Android recreated the Activity
 * while Chrome Custom Tabs was open.
 */
suspend fun checkPendingOAuthResult(): Result<FirebaseUser?> {
    return try {
        val pendingTask = Firebase.auth.pendingAuthResult
        if (pendingTask != null) {
            val authResult = pendingTask.await()
            val user = authResult.user
            if (user != null) {
                runCatching { user.reload().await() }
                    .onFailure { Log.w(TAG, "Non-fatal pending user.reload() warning: ${it.message}") }
                Result.success(user)
            } else {
                Result.success(Firebase.auth.currentUser)
            }
        } else {
            Result.success(Firebase.auth.currentUser)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Pending OAuth check notice: ${e.message}")
        Result.failure(e)
    }
}

suspend fun attemptAutoSignIn(
    activity: Activity,
    credentialManager: CredentialManager
): FirebaseUser? {
    if (!isFirebaseReady(activity)) return null
    val webClientId = resolveDefaultWebClientId(activity) ?: return null
    Firebase.auth.currentUser?.let { return it }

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
            }
            user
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

/**
 * 3-Tier resilient Google Sign-In:
 * 1. Credential Manager (GetSignInWithGoogleOption)
 * 2. Credential Manager fallback (GetGoogleIdOption with filterByAuthorizedAccounts = false)
 * 3. Firebase OAuthProvider ("google.com") Web Login fallback
 */
suspend fun onGoogleSignInClicked(
    activity: Activity,
    credentialManager: CredentialManager
): Result<FirebaseUser> {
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

    // Tier 1: Bottom-sheet Sign-In With Google
    try {
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        return handleCredentialResponse(credentialManager.getCredential(activity, request))
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
        return Result.failure(
            IllegalStateException("Google Sign-In cancelled. Use 'Gmail Web Login / Create' to sign in.")
        )
    } catch (e: GetCredentialException) {
        Log.w(TAG, "Tier 1 Credential Manager error (${e.type}) — trying Tier 2 GetGoogleIdOption", e)
    } catch (e: Exception) {
        Log.e(TAG, "Tier 1 Google Sign-In failed: ${e.message}", e)
        return Result.failure(e)
    }

    // Tier 2: One-Tap / All-Accounts GetGoogleIdOption fallback
    return try {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        handleCredentialResponse(credentialManager.getCredential(activity, request))
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Tier 2 Google Sign-In cancelled: ${e.message}", e)
        Result.failure(
            IllegalStateException("Google Sign-In cancelled. Use 'Gmail Web Login / Create' to sign in.")
        )
    } catch (e: NoCredentialException) {
        Log.w(TAG, "No device Google credential available — launching Google Web OAuth fallback", e)
        signInWithGoogleWebOAuth(activity)
    } catch (e: GetCredentialProviderConfigurationException) {
        Log.w(TAG, "Credential Manager provider unavailable — launching Google Web OAuth fallback", e)
        signInWithGoogleWebOAuth(activity)
    } catch (e: GetCredentialUnsupportedException) {
        Log.w(TAG, "Credential Manager unsupported — launching Google Web OAuth fallback", e)
        signInWithGoogleWebOAuth(activity)
    } catch (e: GetCredentialException) {
        Log.w(TAG, "Credential Manager error (${e.type}) — launching Google Web OAuth fallback", e)
        signInWithGoogleWebOAuth(activity)
    } catch (e: Exception) {
        Log.e(TAG, "Google Sign-In failed: ${e.message}", e)
        Result.failure(e)
    }
}

private suspend fun handleCredentialResponse(
    result: GetCredentialResponse
): Result<FirebaseUser> {
    val credential = result.credential
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
        val user = Firebase.auth.signInWithCredential(firebaseCred).await().user
            ?: return Result.failure(
                IllegalStateException("Google Sign-In succeeded but user session was empty.")
            )
        runCatching { user.reload().await() }
            .onFailure { Log.w(TAG, "Non-fatal user.reload() warning: ${it.message}") }
        return Result.success(user)
    }
    return Result.failure(IllegalStateException("Unexpected credential type received."))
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
        val provider = OAuthProvider.newBuilder("google.com")
            .setScopes(listOf("email", "profile"))
            .addCustomParameter("prompt", "select_account")
            .build()
        val authResult = Firebase.auth
            .startActivityForSignInWithProvider(activity, provider)
            .await()
        val user = authResult.user
            ?: return Result.failure(
                IllegalStateException("Google Web Login succeeded but user session was empty.")
            )
        runCatching { user.reload().await() }
            .onFailure { Log.w(TAG, "Non-fatal user.reload() warning: ${it.message}") }
        Result.success(user)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Google Web OAuth sign-in failed: ${e.message}", e)
        val friendlyMessage = when {
            e.message?.contains("canceled", ignoreCase = true) == true ||
                e.message?.contains("cancelled", ignoreCase = true) == true ->
                "Web Login was cancelled. Please try again."
            e.message?.contains("network", ignoreCase = true) == true ->
                "Network error during login. Check your internet connection and retry."
            else -> e.message ?: "Google Web Login failed. Please try again."
        }
        Result.failure(IllegalStateException(friendlyMessage, e))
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
