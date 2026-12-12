package com.example

import com.example.player.StreamLinkKind
import com.example.player.StreamLinkResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamLinkResolverTest {

    private val cloudflareR2X264MkvUrl =
        "https://t3bapac.dd2c5fa704bb1216d9d2a699407397e9.r2.cloudflarestorage.com/Proxies.2026.720p.WEB-DL.Hindi.5.1-English.5.1.ESub.x264-HDHub4u.Ms.mkv" +
            "?X-Amz-Algorithm=AWS4-HMAC-SHA256" +
            "&X-Amz-Credential=30a2e7edc39ab286bfc76333178a8e8c%2F20261212%2Fauto%2Fs3%2Faws4_request" +
            "&X-Amz-Date=20261212T003122Z&X-Amz-Expires=28800&X-Amz-SignedHeaders=host" +
            "&response-content-disposition=attachment%3B%20filename%3D%22Proxies.2026.720p.WEB-DL.Hindi.5.1-English.5.1.ESub.x264-HDHub4u.Ms.mkv%22" +
            "&X-Amz-Signature=96987a6ff376061a1bd7c94e4dea300e12aea28545ec3b5496385139d3222bb7"

    private val cloudflareR2ExtensionlessX265MkvUrl =
        "https://546c8ffdbedbf139564599cac30e9eca.r2.cloudflarestorage.com/hub/de0dfacbca8bc9ec8dbceb847bbb1d25" +
            "?X-Amz-Algorithm=AWS4-HMAC-SHA256" +
            "&X-Amz-Credential=617caf311d9b86d50ee4fa0d029abcad%2F20261212%2Fauto%2Fs3%2Faws4_request" +
            "&X-Amz-Date=20261212T005415Z&X-Amz-Expires=28800&X-Amz-SignedHeaders=host" +
            "&response-content-disposition=attachment%3B%20filename%3D%22Proxies.2026.720p.10Bit.WEB-DL.Hindi.5.1-English.HEVC.ESub.x265-HDHub4u.Ms.mkv%22" +
            "&X-Amz-Signature=6eb159e3f0a3e29bf10f6b790f89f47a9d4737a88fdaa71ee9e168a7a080dcc3"

    private val cloudflareR2HubPathX265MkvUrl =
        "https://701ab416771ea1b49a24683d35a33206.r2.cloudflarestorage.com/hub/Proxies.2026.720p.10Bit.WEB-DL.Hindi.5.1-English.HEVC.ESub.x265-HDHub4u.Ms.mkv" +
            "?X-Amz-Algorithm=AWS4-HMAC-SHA256" +
            "&X-Amz-Credential=9117075ae9ab2bd2c1b64fc58debeee0%2F20261212%2Fauto%2Fs3%2Faws4_request" +
            "&X-Amz-Date=20261212T005415Z&X-Amz-Expires=18000&X-Amz-SignedHeaders=host" +
            "&response-content-disposition=attachment%3B%20filename%3D%22Proxies.2026.720p.10Bit.WEB-DL.Hindi.5.1-English.HEVC.ESub.x265-HDHub4u.Ms.mkv%22" +
            "&X-Amz-Signature=29aa487f984405c7b574245aa4f4bff2f1b4e31eafe7215d427776952e1497e6"

    private val watchEmbedUrl = "https://hdplay4u.tv/watch/tt43738410"

    @Test
    fun classifiesAllThreeCloudflareR2PresignedMkvLinksAsSignedCdnDirect() {
        val urls = listOf(
            cloudflareR2X264MkvUrl,
            cloudflareR2ExtensionlessX265MkvUrl,
            cloudflareR2HubPathX265MkvUrl
        )
        urls.forEach { url ->
            val resolved = StreamLinkResolver.classify(url)
            assertEquals(StreamLinkKind.SIGNED_CDN_DIRECT, resolved.kind)
            assertEquals("MKV", resolved.detectedContainer)
            assertEquals("video/x-matroska", resolved.inferredMimeType)
            assertTrue(resolved.kind.isDirectExoPlayable)
            assertFalse(resolved.kind.isWebEmbed)
            assertTrue(StreamLinkResolver.isPresignedCloudUrl(resolved.url))
        }
    }

    @Test
    fun detectsExpiredAndActivePresignedR2UrlsAccurately() {
        // Signed at 2026-12-12T00:31:22Z with 28800s (8 hours) expiry -> expires 2026-12-12T08:31:22Z
        val activeTimeUtc = 1797036000_000L // 2026-12-12T00:40:00Z
        val expiredTimeUtc = 1797070000_000L // 2026-12-12T10:06:40Z

        assertFalse(StreamLinkResolver.isPresignedUrlExpired(cloudflareR2X264MkvUrl, nowMillis = activeTimeUtc))
        assertTrue(StreamLinkResolver.isPresignedUrlExpired(cloudflareR2X264MkvUrl, nowMillis = expiredTimeUtc))
    }

    @Test
    fun classifiesAllGoogleDriveUrlFormatsAndPairsWebEmbedFallback() {
        val fileId = "1aBcDeFgHiJkLmNoPqRsTuVwXyZ012345"
        val directVariants = listOf(
            "https://drive.google.com/file/d/$fileId/view?usp=sharing",
            "https://drive.google.com/open?id=$fileId",
            "https://drive.google.com/uc?export=download&id=$fileId",
            "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"
        )

        directVariants.forEach { raw ->
            assertEquals(fileId, StreamLinkResolver.extractGoogleDriveFileId(raw))
            val resolved = StreamLinkResolver.classify(raw)
            assertEquals(StreamLinkKind.GOOGLE_DRIVE_DIRECT, resolved.kind)
            assertEquals("https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t", resolved.url)
            assertEquals("https://drive.google.com/file/d/$fileId/preview", resolved.fallbackEmbedUrl)
            assertTrue(resolved.kind.isDirectExoPlayable)
            assertFalse(resolved.kind.isWebEmbed)
        }

        val previewResolved = StreamLinkResolver.classify("https://drive.google.com/file/d/$fileId/preview")
        assertEquals(StreamLinkKind.WEB_EMBED, previewResolved.kind)
        assertEquals("https://drive.google.com/file/d/$fileId/preview", previewResolved.url)
        assertNotNull(previewResolved.fallbackEmbedUrl)

        val servers = StreamLinkResolver.buildServerOptions(
            primaryUrl = "https://drive.google.com/file/d/$fileId/view?usp=sharing"
        )
        assertEquals(2, servers.size)
        assertEquals(StreamLinkKind.GOOGLE_DRIVE_DIRECT, servers[0].kind)
        assertEquals("Server 1 (Primary)", servers[0].label)
        assertEquals(StreamLinkKind.WEB_EMBED, servers[1].kind)
        assertEquals("Server 1 (Primary) (Drive Web)", servers[1].label)
        assertEquals("https://drive.google.com/file/d/$fileId/preview", servers[1].url)
    }

    @Test
    fun classifiesWatchPageLinkAsWebEmbed() {
        val resolved = StreamLinkResolver.classify(watchEmbedUrl)

        assertEquals(StreamLinkKind.WEB_EMBED, resolved.kind)
        assertTrue(resolved.kind.isWebEmbed)
        assertFalse(resolved.kind.isDirectExoPlayable)
        assertEquals(watchEmbedUrl, resolved.url)
    }

    @Test
    fun extractsCleanUrlFromPastedIframeSnippet() {
        val iframeHtml = """<iframe src="https://hdplay4u.tv/watch/tt43738410" width="100%" height="100%" allowfullscreen></iframe>"""
        val sanitized = StreamLinkResolver.sanitizeInputUrl(iframeHtml)
        val resolved = StreamLinkResolver.classify(iframeHtml)

        assertEquals(watchEmbedUrl, sanitized)
        assertEquals(StreamLinkKind.WEB_EMBED, resolved.kind)
    }

    @Test
    fun classifiesHlsDashAndMp4DirectLinksProperly() {
        val hls = StreamLinkResolver.classify("https://cdn.example.net/live/channel1/master.m3u8")
        assertEquals(StreamLinkKind.DIRECT_HLS, hls.kind)
        assertEquals("application/x-mpegURL", hls.inferredMimeType)

        val dash = StreamLinkResolver.classify("https://cdn.example.net/movie/stream.mpd")
        assertEquals(StreamLinkKind.DIRECT_DASH, dash.kind)
        assertEquals("application/dash+xml", dash.inferredMimeType)

        val mp4 = StreamLinkResolver.classify("https://cdn.example.net/movie/full_hd.mp4")
        assertEquals(StreamLinkKind.DIRECT_PROGRESSIVE_VIDEO, mp4.kind)
        assertEquals("video/mp4", mp4.inferredMimeType)
    }

    @Test
    fun blocksUnsafeNonHttpSchemes() {
        assertEquals("", StreamLinkResolver.sanitizeInputUrl("javascript:alert(1)"))
        assertEquals("", StreamLinkResolver.sanitizeInputUrl("file:///etc/passwd"))
        assertEquals("", StreamLinkResolver.sanitizeInputUrl("content://media/external/video/1"))
        assertEquals("", StreamLinkResolver.sanitizeInputUrl("data:text/html,<script>alert(1)</script>"))
        assertEquals("", StreamLinkResolver.sanitizeInputUrl("intent://evil#Intent;end"))
        assertEquals(StreamLinkKind.INVALID, StreamLinkResolver.classify("javascript:void(0)").kind)
    }

    @Test
    fun buildsOrderedDeduplicatedMultiServerListMixingCdnEmbedAndQualities() {
        val servers = StreamLinkResolver.buildServerOptions(
            primaryUrl = cloudflareR2X264MkvUrl,
            backupUrls = listOf(
                watchEmbedUrl,
                cloudflareR2X264MkvUrl, // duplicate should be skipped
                "https://cdn.example.net/backup/movie.m3u8"
            ),
            download1080p = "https://cdn.example.net/movie/1080p.mp4",
            download720p = "https://cdn.example.net/movie/720p.mp4"
        )

        assertEquals(5, servers.size)
        assertEquals("Server 1 (Primary)", servers[0].label)
        assertEquals(StreamLinkKind.SIGNED_CDN_DIRECT, servers[0].kind)

        assertEquals("Server 2", servers[1].label)
        assertEquals(StreamLinkKind.WEB_EMBED, servers[1].kind)

        assertEquals("Server 3", servers[2].label)
        assertEquals(StreamLinkKind.DIRECT_HLS, servers[2].kind)

        assertEquals("1080p FHD Direct", servers[3].label)
        assertEquals("720p HD Direct", servers[4].label)
    }
}
