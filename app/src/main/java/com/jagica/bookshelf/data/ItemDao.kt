package com.jagica.bookshelf.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {
    // --- items ---
    @Query("SELECT * FROM items ORDER BY creator COLLATE NOCASE, year, title COLLATE NOCASE")
    fun items(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE id = :id")
    fun itemFlow(id: Long): Flow<Item?>

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun item(id: Long): Item?

    @Query("SELECT * FROM items WHERE code = :code AND code != '' LIMIT 1")
    suspend fun byCode(code: String): Item?

    @Insert
    suspend fun insertItem(item: Item): Long

    @Update
    suspend fun updateItem(item: Item)

    @Delete
    suspend fun deleteItem(item: Item)

    // --- shelves ---
    @Query("SELECT * FROM shelves ORDER BY name COLLATE NOCASE")
    fun shelves(): Flow<List<Shelf>>

    @Query("SELECT * FROM shelves WHERE id = :id")
    fun shelfFlow(id: Long): Flow<Shelf?>

    @Insert
    suspend fun insertShelf(shelf: Shelf): Long

    @Update
    suspend fun updateShelf(shelf: Shelf)

    @Query("DELETE FROM shelves WHERE id = :id")
    suspend fun deleteShelf(id: Long)

    // --- places ---
    @Query("SELECT * FROM items WHERE shelfId = :shelfId")
    fun itemsOnShelf(shelfId: Long): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE shelfId IS NULL ORDER BY creator COLLATE NOCASE, title COLLATE NOCASE")
    fun unplaced(): Flow<List<Item>>

    @Query("SELECT COUNT(*) FROM items WHERE shelfId = :shelfId AND slotRow = :row AND slotCol = :col")
    suspend fun slotUsed(shelfId: Long, row: Int, col: Int): Int

    @Query("SELECT COUNT(*) FROM items WHERE shelfId = :shelfId AND (slotRow >= :rows OR slotCol >= :cols)")
    suspend fun itemsOutside(shelfId: Long, rows: Int, cols: Int): Int

    @Query("UPDATE items SET shelfId = :shelfId, slotRow = :row, slotCol = :col WHERE id = :id")
    suspend fun move(id: Long, shelfId: Long?, row: Int?, col: Int?)

    @Query("UPDATE items SET shelfId = NULL, slotRow = NULL, slotCol = NULL WHERE shelfId = :shelfId")
    suspend fun unplaceShelf(shelfId: Long)

    // --- backup ---
    @Query("SELECT * FROM items") suspend fun allItems(): List<Item>
    @Query("SELECT * FROM shelves") suspend fun allShelves(): List<Shelf>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putItems(items: List<Item>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putShelves(items: List<Shelf>)

    @Query("DELETE FROM items") suspend fun clearItems()
    @Query("DELETE FROM shelves") suspend fun clearShelves()
}
