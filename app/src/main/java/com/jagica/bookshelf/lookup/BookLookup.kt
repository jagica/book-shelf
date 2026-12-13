package com.jagica.bookshelf.lookup

import com.jagica.bookshelf.data.Item
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.io.IOException

/**
 * ISBN → book data. Asks several free sources at once (no account or key needed)
 * and merges what they find. Order = priority for each field.
 */
object BookLookup {
    private class Source(val name: String, val fetch: suspend (String) -> Found?)

    private val sources = listOf(
        Source("Open Library") { isbn ->
            Http.get("https://openlibrary.org/api/books?bibkeys=ISBN:$isbn&format=json&jscmd=data")
                ?.let { parseOpenLibrary(it, isbn) }
        },
        Source("Open Library search") { isbn ->
            Http.get(
                "https://openlibrary.org/search.json?isbn=$isbn&limit=1&fields=" +
                    "title,subtitle,author_name,publisher,first_publish_year,number_of_pages_median,cover_i,subject"
            )?.let { parseOpenLibrarySearch(it) }
        },
        Source("BnF") { isbn ->
            Http.get(
                "https://catalogue.bnf.fr/api/SRU?version=1.2&operation=searchRetrieve" +
                    "&query=bib.isbn%20all%20%22$isbn%22&recordSchema=dublincore&maximumRecords=1"
            )?.let { parseDublinCore(it) }
        },
        Source("DNB") { isbn ->
            Http.get(
                "https://services.dnb.de/sru/dnb?version=1.1&operation=searchRetrieve" +
                    "&query=num%3D$isbn&recordSchema=oai_dc&maximumRecords=1"
            )?.let { parseDublinCore(it) }
        },
        Source("Google Books") { isbn ->
            Http.get("https://www.googleapis.com/books/v1/volumes?q=isbn:$isbn")?.let { parseGoogle(it) }
        },
    )

    suspend fun lookup(isbn: String): Found? = coroutineScope {
        val results = sources.map { s -> async { s.name to runCatching { s.fetch(isbn) } } }.awaitAll()
        val found = results.mapNotNull { (name, r) -> r.getOrNull()?.let { name to it } }
        if (found.isEmpty()) {
            val errors = results.mapNotNull { (name, r) ->
                r.exceptionOrNull()?.let { "$name: ${it.message ?: it.javaClass.simpleName}" }
            }
            if (errors.isNotEmpty()) throw IOException("no source found it (" + errors.joinToString("; ") + ")")
            return@coroutineScope null
        }
        val google = found.firstOrNull { it.first == "Google Books" }?.second
        mergeAll(found.map { it.second }, google, isbn)
    }

    /** First non-blank value per field, in source order. Genre: Google's category first (cleaner). */
    fun mergeAll(list: List<Found>, google: Found?, isbn: String): Found {
        fun pick(f: (Item) -> String) = list.map { f(it.item) }.firstOrNull { it.isNotBlank() }.orEmpty()
        val item = Item(
            title = pick { it.title },
            creator = pick { it.creator },
            publisher = pick { it.publisher },
            year = list.firstNotNullOfOrNull { it.item.year },
            genre = google?.item?.genre?.ifBlank { null } ?: pick { it.genre },
            count = list.firstNotNullOfOrNull { it.item.count },
        )
        // Open Library also serves covers by ISBN (404 when it has none): used as a fallback.
        val byIsbn = "https://covers.openlibrary.org/b/isbn/$isbn-L.jpg?default=false"
        val cover = list.firstNotNullOfOrNull { it.coverUrl }
        return if (cover != null) Found(item, cover, byIsbn) else Found(item, byIsbn)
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

    fun parseOpenLibrarySearch(body: String): Found? {
        val d = JSONObject(body).optJSONArray("docs")?.optJSONObject(0) ?: return null
        fun first(key: String) = d.optJSONArray(key)?.optString(0).orEmpty()
        val authors = d.optJSONArray("author_name")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        val title = listOf(d.optString("title"), d.optString("subtitle")).filter { it.isNotBlank() }.joinToString(": ")
        if (title.isBlank()) return null
        val coverId = d.optLong("cover_i", 0)
        return Found(
            Item(
                title = title,
                creator = authors.joinToString(", "),
                publisher = first("publisher"),
                year = d.optInt("first_publish_year", 0).takeIf { it > 0 },
                genre = first("subject"),
                count = d.optInt("number_of_pages_median", 0).takeIf { it > 0 },
            ),
            if (coverId > 0) "https://covers.openlibrary.org/b/id/$coverId-L.jpg" else null,
        )
    }

    fun parseGoogle(body: String): Found? {
        val items = JSONObject(body).optJSONArray("items") ?: return null
        val v = items.optJSONObject(0)?.optJSONObject("volumeInfo") ?: return null
        val title = listOf(v.optString("title"), v.optString("subtitle")).filter { it.isNotBlank() }.joinToString(": ")
        val authors = v.optJSONArray("authors")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        val cover = v.optJSONObject("imageLinks")
            ?.let { l -> l.optString("thumbnail").ifBlank { l.optString("smallThumbnail") } }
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

    // ------------------------------------------------ library catalogues (BnF, DNB): Dublin Core XML

    private val dcTag = Regex("""<dc:(\w+)[^>]*>(.*?)</dc:\1>""", RegexOption.DOT_MATCHES_ALL)

    /** Parses the first record of an SRU response in Dublin Core. Null if there is no record. */
    fun parseDublinCore(xml: String): Found? {
        val fields = dcTag.findAll(xml).map { it.groupValues[1] to unescape(it.groupValues[2].trim()) }.toList()
        fun all(k: String) = fields.filter { it.first == k }.map { it.second }
        val rawTitle = all("title").firstOrNull() ?: return null
        // "L'étranger / Albert Camus" or "Der Vorleser : Roman / Bernhard Schlink"
        val title = rawTitle.substringBefore(" / ").replace(Regex("""\s+:\s+"""), ": ").trim()
        val creators = all("creator").map(::personName).filter { it.isNotBlank() }
        val publisher = all("publisher").firstOrNull()?.let(::publisherName).orEmpty()
        val year = all("date").firstNotNullOfOrNull { yearOf(it) }
        val pages = all("format").firstNotNullOfOrNull {
            Regex("""(\d+)\s*(p\.|S\.|pages|Seiten)""").find(it)?.groupValues?.get(1)?.toIntOrNull()
        }
        return Found(
            Item(title = title, creator = creators.joinToString(", "), publisher = publisher, year = year, count = pages),
            null,
        )
    }

    /** "Camus, Albert (1913-1960). Auteur du texte" or "Schlink, Bernhard [Verfasser]" → "Albert Camus". */
    fun personName(s: String): String {
        val clean = s.replace(Regex("""\([^)]*\)|\[[^\]]*]"""), "").substringBefore(". ").trim().trimEnd('.', ',', ' ')
        val parts = clean.split(", ", limit = 2)
        return if (parts.size == 2) "${parts[1].trim()} ${parts[0].trim()}" else clean
    }

    /** "Gallimard (Paris)" → "Gallimard"; "Zürich : Diogenes" → "Diogenes". */
    fun publisherName(s: String): String =
        s.replace(Regex("""\([^)]*\)"""), "").substringAfter(" : ").trim().trimEnd(',', ';')

    private fun unescape(s: String): String = s
        .replace(Regex("""&#x([0-9a-fA-F]+);""")) { it.groupValues[1].toInt(16).toChar().toString() }
        .replace(Regex("""&#(\d+);""")) { it.groupValues[1].toInt().toChar().toString() }
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
        .replace("&amp;", "&")

    private fun names(o: JSONObject, key: String): String {
        val a = o.optJSONArray(key) ?: return ""
        return (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("name") }
            .filter { it.isNotBlank() }.joinToString(", ")
    }

    fun yearOf(s: String?): Int? = s?.let { Regex("""\b(1[4-9]\d\d|20\d\d)\b""").find(it)?.value?.toInt() }
}
