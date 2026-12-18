package com.example.player

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.video.MediaCodecVideoDecoderException
import androidx.media3.extractor.DefaultExtractorsFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Shared resilient Media3 ExoPlayer factory for both Fullscreen Player and Admin Mini-Player.
 *
 * Key stability & format fixes:
 * 1. Uses `OkHttpDataSource` (HTTP/2 + TLS 1.3 + automatic redirects + connection pooling)
 *    for rock-solid Cloudflare R2, AWS S3, and Google Drive large-file `.mkv`/`.mp4` Range streaming.
 * 2. Enables Jellyfin Media3 FFmpeg extension renderer (`EXTENSION_RENDERER_MODE_ON` + decoder fallback)
 *    so 5.1 AC-3 / E-AC-3 (Dolby Digital Plus), DTS, TrueHD, Opus & FLAC audio inside MKV files
 *    decodes cleanly on every Android device & emulator.
 * 3. Disables experimental extraction-time subtitle transcoding on `DefaultMediaSourceFactory`
 *    so complex embedded `.mkv` ESub tracks (ASS/SSA/PGS/SRT) never abort playback.
 * 4. Disables asynchronous MediaCodec queueing (`forceDisableMediaCodecAsynchronousQueueing()`)
 *    which prevents `IllegalStateException: flush() is valid only at Executing states; currently
 *    at Released state` when a decoder aborts mid-playback.
 * 5. Orders hardware-accelerated video decoders ahead of software decoders while preserving fallbacks.
 */
@OptIn(UnstableApi::class)
object SanFlixExoPlayerFactory {

    private const val TAG = "SanFlixExoFactory"
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val sharedOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun createRenderersFactory(context: Context): DefaultRenderersFactory {
        val safeSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val decoders = try {
                MediaCodecUtil.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
            } catch (err: Exception) {
                Log.w(TAG, "MediaCodecUtil lookup failed for $mimeType: ${err.message}")
                emptyList<MediaCodecInfo>()
            }
            if (mimeType.startsWith("video/") && decoders.size > 1) {
                val hardware = decoders.filter { it.hardwareAccelerated }
                val software = decoders.filterNot { it.hardwareAccelerated }
                hardware + software
            } else {
                decoders
            }
        }

        // EXTENSION_RENDERER_MODE_ON lets hardware decoders run first and automatically engages
        // Jellyfin's bundled FFmpeg audio decoder for AC-3 / E-AC-3 5.1 / DTS / TrueHD / Opus!
        return DefaultRenderersFactory(context.applicationContext)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
            .forceDisableMediaCodecAsynchronousQueueing()
            .setMediaCodecSelector(safeSelector)
    }

    fun createTrackSelector(
        context: Context,
        dataSaverEnabled: Boolean = false,
        disableVideoTrack: Boolean = false
    ): DefaultTrackSelector {
        val adaptiveFactory = AdaptiveTrackSelection.Factory()
        return DefaultTrackSelector(context.applicationContext, adaptiveFactory).apply {
            parameters = buildUponParameters()
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowVideoNonSeamlessAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .setAllowMultipleAdaptiveSelections(true)
                .setExceedAudioConstraintsIfNecessary(true)
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, disableVideoTrack)
                .apply {
                    if (dataSaverEnabled) {
                        setMaxVideoSize(854, 480)
                    }
                }
                .build()
        }
    }

    fun createHttpDataSourceFactory(): DataSource.Factory {
        return OkHttpDataSource.Factory(sharedOkHttpClient)
            .setUserAgent(BROWSER_USER_AGENT)
            .setDefaultRequestProperties(
                mapOf(
                    "Accept" to "*/*"
                )
            )
    }

    fun buildPlayer(
        context: Context,
        dataSaverEnabled: Boolean = false,
        disableVideoTrack: Boolean = false,
        forMiniPreview: Boolean = false
    ): ExoPlayer {
        val appCtx = context.applicationContext
        val dataSourceFactory = createHttpDataSourceFactory()
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(appCtx, extractorsFactory)
            .setDataSourceFactory(dataSourceFactory)
            .experimentalParseSubtitlesDuringExtraction(false)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                if (forMiniPreview) 5_000 else 12_000,
                if (forMiniPreview) 15_000 else 40_000,
                if (forMiniPreview) 800 else 1_000,
                if (forMiniPreview) 1_500 else 2_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(5_000, false)
            .build()

        val bandwidthMeter = DefaultBandwidthMeter.Builder(appCtx).build()

        val builder = ExoPlayer.Builder(appCtx, createRenderersFactory(appCtx))
            .setTrackSelector(createTrackSelector(appCtx, dataSaverEnabled, disableVideoTrack))
            .setBandwidthMeter(bandwidthMeter)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)

        if (!forMiniPreview) {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            builder
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
        }

        return builder.build()
    }

    /**
     * Returns true when a PlaybackException is caused by a device/emulator video codec limitation
     * (such as 10-bit HEVC/x265 `NO_EXCEEDS_CAPABILITIES` or `MediaCodecVideoDecoderException`).
     */
    fun isVideoDecoderUnsupportedError(error: PlaybackException): Boolean {
        if (error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
        ) {
            return true
        }
        var current: Throwable? = error.cause
        var depth = 0
        while (current != null && depth < 5) {
            if (current is MediaCodecVideoDecoderException) return true
            val msg = current.message.orEmpty()
            if (msg.contains("NO_EXCEEDS_CAPABILITIES", ignoreCase = true) ||
                msg.contains("hevc", ignoreCase = true) ||
                msg.contains("Decoder failed", ignoreCase = true)
            ) {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }
}
