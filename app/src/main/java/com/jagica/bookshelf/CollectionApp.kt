package com.jagica.bookshelf

import android.app.Application
import com.jagica.bookshelf.data.AppDatabase
import com.jagica.bookshelf.data.ItemRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class CollectionApp : Application() {
    lateinit var repo: ItemRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val covers = File(filesDir, "covers").apply { mkdirs() }
        repo = ItemRepository(AppDatabase.create(this), covers)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { repo.cleanCovers() } }
    }
}
