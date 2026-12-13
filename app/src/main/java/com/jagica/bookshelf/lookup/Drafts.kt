package com.jagica.bookshelf.lookup

import com.jagica.bookshelf.Kind
import com.jagica.bookshelf.data.Item
import java.io.File
import java.util.UUID

/** What an online lookup found: item fields (no id, no photo) and cover image URLs to try. */
data class Found(val item: Item, val coverUrl: String?, val altCoverUrl: String? = null)

/** A pre-filled item for the edit screen, with a short note for the user. */
data class Draft(val item: Item, val note: String, val found: Boolean)

object Drafts {
    /** Looks up [code] online. Never throws: a failed lookup gives a draft with the code only. */
    suspend fun fromCode(code: String, coversDir: File, userPhoto: String? = null, fallback: Item? = null): Draft {
        val base = (fallback ?: Item()).copy(code = code, photo = userPhoto)
        val found = try {
            Kind.lookup(code)
        } catch (e: Exception) {
            return Draft(base, "Online lookup failed (${e.message ?: "no connection"}). Fill in by hand.", false)
        }
        if (found == null) return Draft(base, "$code not found online. Fill in by hand.", false)
        val cover = userPhoto
            ?: found.coverUrl?.let { downloadCover(it, coversDir) }
            ?: found.altCoverUrl?.let { downloadCover(it, coversDir) }
        return Draft(found.item.copy(code = code, photo = cover), "Found online. Please check.", true)
    }

    suspend fun downloadCover(url: String, dir: File): String? {
        val name = "cover-${UUID.randomUUID()}.jpg"
        return runCatching { if (Http.download(url, File(dir, name))) name else null }.getOrNull()
    }
}
