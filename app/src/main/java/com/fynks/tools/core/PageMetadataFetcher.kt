package com.fynks.tools.core

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset

/**
 * Fetches a bounded HTML response for card metadata. Call from a background
 * dispatcher. Every hop, initial URL and each redirect, must resolve to a
 * public address ([UrlSafety]); private-network targets are refused.
 */
class PageMetadataFetcher(
    private val client: OkHttpClient = SafeHttpClient.followingRedirects()
) {
    fun fetch(url: String): LinkMetadata? {
        return try {
            val normalizedUrl = LinkCanonicalizer.normalize(url) ?: return null
            if (!UrlSafety.isSafeHttpUrl(normalizedUrl)) return null
            val request = Request.Builder()
                .url(normalizedUrl)
                .header("User-Agent", "Tools/${com.fynks.tools.BuildConfig.VERSION_NAME} (Android)")
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val contentType = response.header("Content-Type").orEmpty()
                if (contentType.isNotBlank() && !contentType.contains("html", ignoreCase = true)) {
                    return null
                }
                val bytes = response.body.byteStream().use { input -> readLimited(input, MAX_BYTES) }
                val charset = charsetFrom(contentType)
                PageMetadataParser.parse(String(bytes, charset), response.request.url.toString())
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readLimited(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        var tail = ""
        while (total < maxBytes) {
            val count = input.read(buffer, 0, minOf(buffer.size, maxBytes - total))
            if (count <= 0) break
            output.write(buffer, 0, count)
            total += count
            // Metadata lives in <head>; keep a 6-char overlap so "</head>" split across reads still matches.
            val chunk = String(buffer, 0, count, Charsets.ISO_8859_1)
            if ((tail + chunk).contains("</head>", ignoreCase = true)) break
            tail = chunk.takeLast(6)
        }
        return output.toByteArray()
    }

    private fun charsetFrom(contentType: String): Charset {
        val match = CHARSET.find(contentType)
        val name = match?.groupValues?.get(1)?.trim('"', '\'')
        return try {
            if (name.isNullOrBlank()) Charsets.UTF_8 else Charset.forName(name)
        } catch (_: Exception) {
            Charsets.UTF_8
        }
    }

    private companion object {
        const val MAX_BYTES = 512 * 1024
        private val CHARSET = Regex("charset=([^;\\s]+)", RegexOption.IGNORE_CASE)
    }
}
