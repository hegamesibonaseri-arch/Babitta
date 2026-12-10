package com.babitta.music.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [TrackEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class BabittaDatabase : RoomDatabase() {
    abstract fun babittaDao(): BabittaDao
}
