package com.jagica.bookshelf.data

import androidx.room.withTransaction
import java.io.File

class ItemRepository(private val db: AppDatabase, val coversDir: File) {
    val dao = db.dao()

    fun photoFile(name: String?): File? = name?.let { File(coversDir, it) }?.takeIf { it.exists() }

    suspend fun save(item: Item): Long {
        if (item.id == 0L) return dao.insertItem(item)
        val old = dao.item(item.id)
        if (old?.photo != null && old.photo != item.photo) photoFile(old.photo)?.delete()
        dao.updateItem(item)
        return item.id
    }

    suspend fun delete(item: Item) {
        photoFile(item.photo)?.delete()
        dao.deleteItem(item)
    }

    /** Returns false if the place is already taken. */
    suspend fun place(itemId: Long, shelfId: Long, row: Int, col: Int): Boolean =
        db.withTransaction {
            if (dao.slotUsed(shelfId, row, col) > 0) return@withTransaction false
            dao.move(itemId, shelfId, row, col)
            true
        }

    suspend fun unplace(itemId: Long) = dao.move(itemId, null, null, null)

    suspend fun createShelf(name: String, rows: Int, cols: Int) =
        dao.insertShelf(Shelf(name = name, rowCount = rows, colCount = cols))

    /** Returns false if items would fall outside the new size. */
    suspend fun updateShelf(shelf: Shelf): Boolean {
        if (dao.itemsOutside(shelf.id, shelf.rowCount, shelf.colCount) > 0) return false
        dao.updateShelf(shelf)
        return true
    }

    suspend fun deleteShelf(shelfId: Long) = db.withTransaction {
        dao.unplaceShelf(shelfId)
        dao.deleteShelf(shelfId)
    }

    suspend fun replaceAll(items: List<Item>, shelves: List<Shelf>) = db.withTransaction {
        dao.clearItems(); dao.clearShelves()
        dao.putShelves(shelves); dao.putItems(items)
    }

    /** Deletes cover files no item uses (e.g. from a cancelled scan) older than one day. */
    suspend fun cleanCovers() {
        val used = dao.allItems().mapNotNull { it.photo }.toSet()
        val limit = System.currentTimeMillis() - 24 * 3600 * 1000L
        coversDir.listFiles()?.filter { it.name !in used && it.lastModified() < limit }?.forEach { it.delete() }
    }
}
