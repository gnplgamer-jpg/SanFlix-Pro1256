package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy

/**
 * Custom Application configuring Coil's global ImageLoader with a strict 30 MB disk cache cap
 * and 18% memory cache cap so poster/backdrop browsing stays snappy without bloating app storage.
 */
class SanFlixApplication : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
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
    }
}
