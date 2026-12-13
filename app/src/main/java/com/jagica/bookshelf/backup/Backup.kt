package com.jagica.bookshelf.backup

import android.content.Context
import android.net.Uri
import com.jagica.bookshelf.Kind
import com.jagica.bookshelf.data.Item
import com.jagica.bookshelf.data.ItemRepository
import com.jagica.bookshelf.data.Shelf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup = one .zip file: backup.json (all data) + covers/ (cover photos).
 * Restore replaces everything in the app.
 */
object Backup {
    private const val VERSION = 1

    suspend fun export(context: Context, repo: ItemRepository, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val d = repo.dao
            val items = d.allItems()
            val json = JSONObject()
                .put("app", Kind.APP)
                .put("version", VERSION)
                .put("exportedAt", System.currentTimeMillis())
                .put("items", JSONArray(items.map(::itemJson)))
                .put("shelves", JSONArray(d.allShelves().map(::shelfJson)))

            val out = context.contentResolver.openOutputStream(uri) ?: error("Cannot open the backup file")
            var photos = 0
            ZipOutputStream(out.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(json.toString(2).toByteArray())
                zip.closeEntry()
                items.mapNotNull { repo.photoFile(it.photo) }.forEach { f ->
                    zip.putNextEntry(ZipEntry("covers/${f.name}"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    photos++
                }
            }
            "Saved ${items.size} ${Kind.MANY} and $photos photos."
        }

    suspend fun import(context: Context, repo: ItemRepository, uri: Uri): String =
        withContext(Dispatchers.IO) {
            var json: JSONObject? = null
            val tmp = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
            val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open the backup file")
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    when {
                        e.name == "backup.json" -> json = JSONObject(zip.readBytes().decodeToString())
                        e.name.startsWith("covers/") && !e.isDirectory -> {
                            val name = File(e.name).name // no path tricks
                            File(tmp, name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
            }
            val j = json ?: error("Not a ${Kind.APP} backup (backup.json missing)")
            val app = j.optString("app")
            if (app.isNotEmpty() && app != Kind.APP) error("This is a backup of $app, not of ${Kind.APP}")
            val items = j.getJSONArray("items").objects().map(::itemFrom)
            val shelves = j.getJSONArray("shelves").objects().map(::shelfFrom)

            repo.replaceAll(items, shelves)
            repo.coversDir.listFiles()?.forEach { it.delete() }
            tmp.listFiles()?.forEach { it.copyTo(File(repo.coversDir, it.name), overwrite = true) }
            tmp.deleteRecursively()
            "Restored ${items.size} ${Kind.MANY} and ${shelves.size} ${Kind.SHELF.lowercase()}s."
        }

    // --- JSON mapping ---
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.intOrNull(k: String) = if (has(k) && !isNull(k)) getInt(k) else null
    private fun JSONObject.longOrNull(k: String) = if (has(k) && !isNull(k)) getLong(k) else null
    private fun JSONObject.doubleOrNull(k: String) = if (has(k) && !isNull(k)) getDouble(k) else null
    private fun JSONObject.str(k: String) = if (has(k) && !isNull(k)) getString(k) else ""
    private fun JSONObject.strOrNull(k: String) = if (has(k) && !isNull(k)) getString(k) else null
    private fun Any?.orNull(): Any = this ?: JSONObject.NULL

    private fun itemJson(i: Item) = JSONObject()
        .put("id", i.id).put("title", i.title).put("creator", i.creator).put("publisher", i.publisher)
        .put("year", i.year.orNull()).put("code", i.code).put("genre", i.genre).put("format", i.format)
        .put("count", i.count.orNull()).put("price", i.price.orNull()).put("notes", i.notes)
        .put("photo", i.photo.orNull()).put("shelfId", i.shelfId.orNull())
        .put("row", i.slotRow.orNull()).put("col", i.slotCol.orNull()).put("createdAt", i.createdAt)

    private fun itemFrom(o: JSONObject) = Item(
        id = o.getLong("id"), title = o.str("title"), creator = o.str("creator"), publisher = o.str("publisher"),
        year = o.intOrNull("year"), code = o.str("code"), genre = o.str("genre"), format = o.str("format"),
        count = o.intOrNull("count"), price = o.doubleOrNull("price"), notes = o.str("notes"),
        photo = o.strOrNull("photo"), shelfId = o.longOrNull("shelfId"),
        slotRow = o.intOrNull("row"), slotCol = o.intOrNull("col"),
        createdAt = o.longOrNull("createdAt") ?: System.currentTimeMillis(),
    )

    private fun shelfJson(s: Shelf) = JSONObject()
        .put("id", s.id).put("name", s.name).put("rows", s.rowCount).put("cols", s.colCount)

    private fun shelfFrom(o: JSONObject) =
        Shelf(id = o.getLong("id"), name = o.str("name"), rowCount = o.getInt("rows"), colCount = o.getInt("cols"))
}
