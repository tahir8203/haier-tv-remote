package com.remote.haiertv.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** A saved TV. mode = "IR", "WIFI" (Android TV Remote v2) or "ADB". */
@Entity(tableName = "tvs")
data class TvDevice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val host: String = "",
    val mode: String,
    val irSetIndex: Int = 0,
    val paired: Boolean = false,
    val lastUsed: Long = System.currentTimeMillis(),
)

@Dao
interface TvDao {
    @Query("SELECT * FROM tvs ORDER BY lastUsed DESC")
    fun observeAll(): Flow<List<TvDevice>>

    @Query("SELECT * FROM tvs WHERE id = :id")
    suspend fun get(id: Long): TvDevice?

    @Query("SELECT * FROM tvs WHERE host = :host AND mode = :mode LIMIT 1")
    suspend fun findByHost(host: String, mode: String): TvDevice?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tv: TvDevice): Long

    @Delete
    suspend fun delete(tv: TvDevice)

    @Query("DELETE FROM tvs")
    suspend fun deleteAll()
}

@Database(entities = [TvDevice::class], version = 1, exportSchema = false)
abstract class TvDatabase : RoomDatabase() {
    abstract fun tvDao(): TvDao
}
