package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.data.firebase.FirebaseBootstrap
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "SanFlixAppCheck"

/**
 * Configures Firebase App Check before any Firebase SDK or Compose UI initialization.
 * Wrapped in try/catch(Throwable) so a missing provider, reCAPTCHA issue, or R8 runtime
 * mismatch can never cause a black-screen crash on app launch.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val app = FirebaseBootstrap.ensureInitialized(context) ?: return
        val appCheck = FirebaseAppCheck.getInstance(app)
        if (BuildConfig.DEBUG) {
            intent?.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")
                ?.takeIf { it.isNotBlank() }
                ?.let { token ->
                    val prefsName = "com.google.firebase.appcheck.debug.store.${app.persistenceKey}"
                    context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
                        .edit()
                        .putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", token)
                        .commit()
                }
            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        } else {
            val siteKey = FirebaseBootstrap.resolveRecaptchaSiteKey(context)
            if (siteKey.isNotEmpty()) {
                appCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
            }
        }
    } catch (t: Throwable) {
        Log.w(TAG, "Non-critical App Check init skipped on startup: ${t.message}", t)
    }
}
