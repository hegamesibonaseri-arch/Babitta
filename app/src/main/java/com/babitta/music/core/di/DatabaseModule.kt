package com.babitta.music.core.di

import android.content.Context
import androidx.room.Room
import com.babitta.music.core.database.BabittaDao
import com.babitta.music.core.database.BabittaDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BabittaDatabase =
        Room.databaseBuilder(
            context,
            BabittaDatabase::class.java,
            "babitta_music.db"
        ).build()

    @Provides
    fun provideBabittaDao(db: BabittaDatabase): BabittaDao = db.babittaDao()

    @Provides
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}
