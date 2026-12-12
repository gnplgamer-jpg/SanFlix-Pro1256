package com.example

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.example.data.firebase.FirebaseBootstrap

/**
 * Custom Application configuring Coil's global ImageLoader with a strict 30 MB disk cache cap
 * and 18% memory cache cap so poster/backdrop browsing stays snappy without bloating app storage.
 * All non-critical startup SDK initialization is safely guarded so release builds never crash
 * to a black screen on launch.
 */
class SanFlixApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        // Guard non-critical startup SDK bootstrap (Firebase, ProfileInstaller/AppStartup, etc.)
        try {
            FirebaseBootstrap.ensureInitialized(this)
        } catch (t: Throwable) {
            Log.w(TAG, "Non-critical Firebase bootstrap notice on startup: ${t.message}", t)
        }
    }

    override fun newImageLoader(): ImageLoader {
        return try {
            ImageLoader.Builder(this)
                .memoryCache {
                    MemoryCache.Builder(this)
                        .maxSizePercent(0.18)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("sanflix_image_cache"))
                        .maxSizeBytes(30L * 1024L * 1024L) // Strict 30 MB disk cache cap
                        .build()
                }
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .respectCacheHeaders(false)
                .allowHardware(true)
                .crossfade(true)
                .build()
        } catch (t: Throwable) {
            Log.w(TAG, "Falling back to minimal Coil ImageLoader: ${t.message}", t)
            ImageLoader.Builder(this).build()
        }
    }

    companion object {
        private const val TAG = "SanFlixApp"
    }
}
