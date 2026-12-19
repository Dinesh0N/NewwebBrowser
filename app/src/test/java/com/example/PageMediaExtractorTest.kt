package com.example

import com.example.browser.MediaKind
import com.example.browser.PageMediaExtractor
import com.example.security.OfflineArchiveHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PageMediaExtractorTest {

    @Test
    fun detectsMp4AndHlsVideoStreams() {
        val mp4 = PageMediaExtractor.classifyMediaUrl("https://cdn.example.com/media/clip_1080p.mp4?token=abc")
        assertNotNull(mp4)
        assertEquals(MediaKind.VIDEO, mp4?.kind)
        assertEquals("video/mp4", mp4?.mimeType)
        assertEquals("clip_1080p.mp4", mp4?.fileName)

        val hls = PageMediaExtractor.classifyMediaUrl("https://video.example.org/live/master.m3u8")
        assertNotNull(hls)
        assertEquals(MediaKind.VIDEO, hls?.kind)
        assertTrue(hls?.metaLabel?.contains("M3U8") == true)
    }

    @Test
    fun detectsImagesAndAudioAndSkipsTrackers() {
        val img = PageMediaExtractor.classifyMediaUrl("https://images.example.com/photo/hero_banner.webp")
        assertNotNull(img)
        assertEquals(MediaKind.IMAGE, img?.kind)
        assertEquals("image/webp", img?.mimeType)

        val audio = PageMediaExtractor.classifyMediaUrl("https://podcast.example.com/ep42.mp3")
        assertNotNull(audio)
        assertEquals(MediaKind.AUDIO, audio?.kind)

        // Known tracker URL must be ignored
        val tracker = PageMediaExtractor.classifyMediaUrl("https://doubleclick.net/pixel/track.gif")
        assertNull(tracker)

        // Favicon passive sniff must be ignored
        val favicon = PageMediaExtractor.classifyMediaUrl("https://example.com/favicon.png")
        assertNull(favicon)
    }

    @Test
    fun offlineArchiveHelperBlocksPathTraversal() {
        val baseDir = File(System.getProperty("java.io.tmpdir"), "oxide_offline_test_${System.currentTimeMillis()}")
        baseDir.mkdirs()
        try {
            val validArchive = File(baseDir, "article_123.mht")
            assertTrue(OfflineArchiveHelper.isTrustedArchivePath(baseDir, validArchive.absolutePath))

            // Path traversal outside offline_pages must be rejected
            val traversal = File(baseDir, "../secret.mht").absolutePath
            assertFalse(OfflineArchiveHelper.isTrustedArchivePath(baseDir, traversal))

            // Non-.mht file inside dir must be rejected
            val wrongExt = File(baseDir, "payload.html").absolutePath
            assertFalse(OfflineArchiveHelper.isTrustedArchivePath(baseDir, wrongExt))
        } finally {
            baseDir.deleteRecursively()
        }
    }
}
