package com.jagica.bookshelf.lookup

import com.jagica.bookshelf.data.Item
import org.json.JSONObject

/**
 * ISBN → book data. Open Library first (good for European books), then Google Books
 * to fill the gaps. No account or key needed.
 */
object BookLookup {
    suspend fun lookup(isbn: String): Found? {
        var error: Exception? = null
        val ol = try {
            Http.get("https://openlibrary.org/api/books?bibkeys=ISBN:$isbn&format=json&jscmd=data")
                ?.let { parseOpenLibrary(it, isbn) }
        } catch (e: Exception) { error = e; null }
        val gb = try {
            Http.get("https://www.googleapis.com/books/v1/volumes?q=isbn:$isbn")?.let { parseGoogle(it) }
        } catch (e: Exception) { error = error ?: e; null }
        if (ol == null && gb == null) {
            error?.let { throw it }
            return null
        }
        return merge(ol, gb)
    }

    /** Open Library wins for each field it has; Google Books fills the rest. Genre: Google first. */
    fun merge(ol: Found?, gb: Found?): Found {
        val a = ol?.item ?: Item()
        val b = gb?.item ?: Item()
        val item = Item(
            title = a.title.ifBlank { b.title },
            creator = a.creator.ifBlank { b.creator },
            publisher = a.publisher.ifBlank { b.publisher },
            year = a.year ?: b.year,
            genre = b.genre.ifBlank { a.genre },
            count = a.count ?: b.count,
        )
        return Found(item, ol?.coverUrl ?: gb?.coverUrl, gb?.coverUrl)
    }

    fun parseOpenLibrary(body: String, isbn: String): Found? {
        val root = JSONObject(body)
        val b = root.optJSONObject("ISBN:$isbn") ?: return null
        val title = listOf(b.optString("title"), b.optString("subtitle")).filter { it.isNotBlank() }.joinToString(": ")
        val cover = b.optJSONObject("cover")?.let { c -> c.optString("large").ifBlank { c.optString("medium") } }
        return Found(
            Item(
                title = title,
                creator = names(b, "authors"),
                publisher = names(b, "publishers"),
                year = yearOf(b.optString("publish_date")),
                genre = b.optJSONArray("subjects")?.optJSONObject(0)?.optString("name").orEmpty(),
                count = b.optInt("number_of_pages", 0).takeIf { it > 0 },
            ),
            cover?.ifBlank { null },
        )
    }

    fun parseGoogle(body: String): Found? {
        val items = JSONObject(body).optJSONArray("items") ?: return null
        val v = items.optJSONObject(0)?.optJSONObject("volumeInfo") ?: return null
        val title = listOf(v.optString("title"), v.optString("subtitle")).filter { it.isNotBlank() }.joinToString(": ")
        val authors = v.optJSONArray("authors")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        val cover = v.optJSONObject("imageLinks")?.let { l -> l.optString("thumbnail").ifBlank { l.optString("smallThumbnail") } }
            ?.replace("http://", "https://")?.replace("&edge=curl", "")
        return Found(
            Item(
                title = title,
                creator = authors.joinToString(", "),
                publisher = v.optString("publisher"),
                year = yearOf(v.optString("publishedDate")),
                genre = v.optJSONArray("categories")?.optString(0).orEmpty(),
                count = v.optInt("pageCount", 0).takeIf { it > 0 },
            ),
            cover?.ifBlank { null },
        )
    }

    private fun names(o: JSONObject, key: String): String {
        val a = o.optJSONArray(key) ?: return ""
        return (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("name") }
            .filter { it.isNotBlank() }.joinToString(", ")
    }

    fun yearOf(s: String?): Int? = s?.let { Regex("""\b(1[4-9]\d\d|20\d\d)\b""").find(it)?.value?.toInt() }
}
