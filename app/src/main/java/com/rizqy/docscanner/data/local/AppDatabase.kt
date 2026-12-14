package com.rizqy.docscanner.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.rizqy.docscanner.data.local.entity.DocumentEntity
import com.rizqy.docscanner.data.local.entity.PageEntity

@Database(
    entities = [DocumentEntity::class, PageEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
}
