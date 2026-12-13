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

/**
 * A saved device. kind = "TV" (Haier TV) or "PROJECTOR" (Epson projector).
 * mode = "IR", "WIFI" (TV: Android TV Remote v2; projector: ESC/VP.net LAN control) or "ADB".
 * password = projector LAN password (empty if none).
 */
@Entity(tableName = "tvs")
data class TvDevice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val host: String = "",
    val mode: String,
    val irSetIndex: Int = 0,
    val paired: Boolean = false,
    val lastUsed: Long = System.currentTimeMillis(),
    val kind: String = KIND_TV,
    val password: String = "",
) {
    val isProjector get() = kind == KIND_PROJECTOR

    companion object {
        const val KIND_TV = "TV"
        const val KIND_PROJECTOR = "PROJECTOR"
    }
}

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

@Database(entities = [TvDevice::class], version = 2, exportSchema = false)
abstract class TvDatabase : RoomDatabase() {
    abstract fun tvDao(): TvDao
}

/** v1 -> v2: projector support (keeps saved TVs). */
val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tvs ADD COLUMN kind TEXT NOT NULL DEFAULT 'TV'")
        db.execSQL("ALTER TABLE tvs ADD COLUMN password TEXT NOT NULL DEFAULT ''")
    }
}
