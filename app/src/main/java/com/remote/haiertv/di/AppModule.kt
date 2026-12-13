package com.remote.haiertv.di

import android.content.Context
import androidx.room.Room
import com.remote.haiertv.data.TvDao
import com.remote.haiertv.data.TvDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun db(@ApplicationContext c: Context): TvDatabase =
        Room.databaseBuilder(c, TvDatabase::class.java, "tvs.db").addMigrations(com.remote.haiertv.data.MIGRATION_1_2).fallbackToDestructiveMigration(true).build()

    @Provides
    fun dao(db: TvDatabase): TvDao = db.tvDao()

    @Provides @Singleton @AppScope
    fun scope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
