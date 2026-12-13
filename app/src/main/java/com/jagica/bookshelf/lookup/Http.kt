package com.jagica.bookshelf.lookup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Minimal HTTP client: GET text, download a file. Follows redirects, also http → https. */
object Http {
    const val USER_AGENT = "Bookshelf/0.1 ( https://github.com/jagica/book-shelf )"

    private fun open(url: String): HttpURLConnection {
        var current = url
        repeat(6) {
            val c = URL(current).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 12_000
            c.readTimeout = 15_000
            c.setRequestProperty("User-Agent", USER_AGENT)
            c.setRequestProperty("Accept", "application/json, image/*;q=0.9, */*;q=0.5")
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location") ?: throw IOException("Redirect without location")
                current = URL(URL(current), loc).toString()
                c.disconnect()
            } else {
                return c
            }
        }
        throw IOException("Too many redirects")
    }

    /** Returns the body, or null on 404. Throws on network errors and other HTTP errors. */
    suspend fun get(url: String): String? = withContext(Dispatchers.IO) {
        val c = open(url)
        try {
            when (c.responseCode) {
                200 -> c.inputStream.use { it.readBytes().decodeToString() }
                404 -> null
                else -> throw IOException("HTTP ${c.responseCode} from ${URL(url).host}")
            }
        } finally {
            c.disconnect()
        }
    }

    /** Downloads [url] to [file]. Returns false if not found or not an image. */
    suspend fun download(url: String, file: File): Boolean = withContext(Dispatchers.IO) {
        val c = open(url)
        try {
            if (c.responseCode != 200) return@withContext false
            if (c.contentType?.startsWith("image/") == false) return@withContext false
            file.outputStream().use { out -> c.inputStream.use { it.copyTo(out) } }
            // Open Library returns a 1×1 GIF when there is no cover: ignore tiny files.
            if (file.length() < 1000) { file.delete(); false } else true
        } finally {
            c.disconnect()
        }
    }
}
