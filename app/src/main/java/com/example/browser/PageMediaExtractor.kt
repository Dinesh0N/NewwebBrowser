package com.example.browser

import com.example.data.TrackerBlocker
import org.json.JSONArray
import org.json.JSONObject

enum class MediaKind(val label: String) {
    VIDEO("Video"),
    IMAGE("Image"),
    AUDIO("Audio"),
}

data class DetectedMediaItem(
    val url: String,
    val kind: MediaKind,
    val fileName: String,
    val mimeType: String,
    val metaLabel: String,
)

object PageMediaExtractor {

    private val videoExtensions = mapOf(
        "mp4" to "video/mp4",
        "webm" to "video/webm",
        "m3u8" to "application/vnd.apple.mpegurl",
        "mpd" to "application/dash+xml",
        "mov" to "video/quicktime",
        "mkv" to "video/x-matroska",
        "m4v" to "video/x-m4v",
        "ts" to "video/mp2t",
        "ogv" to "video/ogg",
    )

    private val audioExtensions = mapOf(
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "ogg" to "audio/ogg",
        "wav" to "audio/wav",
        "flac" to "audio/flac",
        "opus" to "audio/opus",
    )

    private val imageExtensions = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "avif" to "image/avif",
        "bmp" to "image/bmp",
        "svg" to "image/svg+xml",
    )

    /**
     * Pure-Kotlin media URL classifier used for passive network sniffing in
     * WebViewClient.shouldInterceptRequest and DOM extraction normalization.
     */
    fun classifyMediaUrl(rawUrl: String?, explicitKind: MediaKind? = null): DetectedMediaItem? {
        val url = rawUrl?.trim().orEmpty()
        if (url.isBlank()) return null
        val lower = url.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null
        if (TrackerBlocker.shouldBlock(url)) return null

        val pathPart = url.substringBefore('?').substringBefore('#')
        val lastSegment = pathPart.substringAfterLast('/', "")
        val ext = lastSegment.substringAfterLast('.', "").lowercase()
            .takeIf { lastSegment.contains('.') && it.length in 2..5 }
            .orEmpty()

        val (kind, mime, label) = when {
            ext in videoExtensions -> Triple(
                MediaKind.VIDEO,
                videoExtensions.getValue(ext),
                if (ext == "m3u8" || ext == "mpd") "Stream (${ext.uppercase()})" else ext.uppercase(),
            )
            ext in audioExtensions -> Triple(
                MediaKind.AUDIO,
                audioExtensions.getValue(ext),
                ext.uppercase(),
            )
            ext in imageExtensions -> Triple(
                MediaKind.IMAGE,
                imageExtensions.getValue(ext),
                ext.uppercase(),
            )
            lower.contains("mime=video") || lower.contains("videoplayback") -> Triple(
                MediaKind.VIDEO,
                "video/mp4",
                "Video stream",
            )
            lower.contains("mime=audio") -> Triple(
                MediaKind.AUDIO,
                "audio/mpeg",
                "Audio stream",
            )
            explicitKind == MediaKind.VIDEO -> Triple(MediaKind.VIDEO, "video/mp4", "Web video")
            explicitKind == MediaKind.AUDIO -> Triple(MediaKind.AUDIO, "audio/mpeg", "Web audio")
            explicitKind == MediaKind.IMAGE -> Triple(MediaKind.IMAGE, "image/jpeg", "Web image")
            else -> return null
        }

        // Skip tiny favicon / tracking pixel URLs during passive sniffing
        if (explicitKind == null && kind == MediaKind.IMAGE) {
            if (lower.contains("favicon") || lower.contains("pixel") || lower.contains("1x1")) {
                return null
            }
        }

        val defaultExt = when (kind) {
            MediaKind.VIDEO -> if (ext.isNotBlank()) ext else "mp4"
            MediaKind.AUDIO -> if (ext.isNotBlank()) ext else "mp3"
            MediaKind.IMAGE -> if (ext.isNotBlank()) ext else "jpg"
        }
        val safeName = sanitizeFileName(lastSegment, defaultExt)
        return DetectedMediaItem(
            url = url,
            kind = kind,
            fileName = safeName,
            mimeType = mime,
            metaLabel = label,
        )
    }

    private fun sanitizeFileName(segment: String, fallbackExt: String): String {
        val cleaned = segment
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
        return when {
            cleaned.isBlank() -> "oxide_media_${System.currentTimeMillis() % 100000}.$fallbackExt"
            cleaned.contains('.') -> cleaned.take(72)
            else -> "${cleaned.take(60)}.$fallbackExt"
        }
    }

    /**
     * JavaScript DOM inspector that gathers all videos, video sources, audio tracks,
     * images, picture srcset candidates, OpenGraph media tags, and large background images.
     */
    const val EXTRACT_PAGE_MEDIA_JS: String = """
(function() {
  try {
    var out = [];
    var seen = {};
    function abs(u) {
      if (!u) return '';
      try { return new URL(u, document.baseURI).href; } catch (e) { return ''; }
    }
    function pushItem(url, kind, meta) {
      var full = abs(url);
      if (!full || (!full.startsWith('http://') && !full.startsWith('https://'))) return;
      if (seen[full]) return;
      seen[full] = true;
      out.push({ url: full, kind: kind, meta: meta || '' });
    }
    document.querySelectorAll('video').forEach(function(v) {
      var dim = (v.videoWidth && v.videoHeight) ? (v.videoWidth + 'x' + v.videoHeight) : 'HTML5 Video';
      if (v.currentSrc) pushItem(v.currentSrc, 'VIDEO', dim);
      if (v.src) pushItem(v.src, 'VIDEO', dim);
      v.querySelectorAll('source').forEach(function(s) {
        if (s.src) pushItem(s.src, 'VIDEO', s.type || dim);
      });
      if (v.poster) pushItem(v.poster, 'IMAGE', 'Video poster');
    });
    document.querySelectorAll('audio').forEach(function(a) {
      if (a.currentSrc) pushItem(a.currentSrc, 'AUDIO', 'HTML5 Audio');
      if (a.src) pushItem(a.src, 'AUDIO', 'HTML5 Audio');
      a.querySelectorAll('source').forEach(function(s) {
        if (s.src) pushItem(s.src, 'AUDIO', s.type || 'Audio');
      });
    });
    document.querySelectorAll('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"]').forEach(function(m) {
      if (m.content) pushItem(m.content, 'VIDEO', 'OG Video');
    });
    document.querySelectorAll('meta[property="og:image"], meta[name="twitter:image"]').forEach(function(m) {
      if (m.content) pushItem(m.content, 'IMAGE', 'Featured image');
    });
    document.querySelectorAll('picture source').forEach(function(s) {
      var srcset = s.getAttribute('srcset') || '';
      var parts = srcset.split(',');
      if (parts.length > 0) {
        var best = parts[parts.length - 1].trim().split(/\s+/)[0];
        if (best) pushItem(best, 'IMAGE', 'High-res picture');
      }
    });
    document.querySelectorAll('img').forEach(function(img) {
      var w = img.naturalWidth || img.width || 0;
      var h = img.naturalHeight || img.height || 0;
      if (w > 0 && h > 0 && w < 48 && h < 48) return;
      var dim = (w > 0 && h > 0) ? (w + 'x' + h) : 'Image';
      var candidate = img.currentSrc || img.src || img.getAttribute('data-src') || img.getAttribute('data-original') || '';
      if (candidate) pushItem(candidate, 'IMAGE', dim);
    });
    return JSON.stringify(out.slice(0, 140));
  } catch (e) {
    return '[]';
  }
})();
"""

    fun parseExtractedMediaJson(raw: String?): List<DetectedMediaItem> {
        if (raw.isNullOrBlank() || raw == "null") return emptyList()
        return runCatching {
            val unwrapped = JSONObject("{\"v\":$raw}").getString("v")
            val array = JSONArray(unwrapped)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "")
                    val kind = when (obj.optString("kind", "").uppercase()) {
                        "VIDEO" -> MediaKind.VIDEO
                        "AUDIO" -> MediaKind.AUDIO
                        else -> MediaKind.IMAGE
                    }
                    val meta = obj.optString("meta", "").trim()
                    val classified = classifyMediaUrl(url, explicitKind = kind) ?: continue
                    add(
                        if (meta.isNotBlank()) classified.copy(metaLabel = meta) else classified,
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
