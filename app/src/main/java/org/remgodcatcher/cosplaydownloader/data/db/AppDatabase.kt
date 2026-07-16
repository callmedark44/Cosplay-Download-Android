package org.remgodcatcher.cosplaydownloader.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "downloaded_urls")
data class DownloadedUrl(
    @PrimaryKey val url: String
)

@Entity(tableName = "image_hashes")
data class ImageHash(
    @PrimaryKey val hash: String,
    val path: String,
    val size: Long = 0
)

@Dao
interface DownloadedUrlDao {
    @Query("SELECT url FROM downloaded_urls")
    suspend fun getAll(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(url: DownloadedUrl)

    @Query("DELETE FROM downloaded_urls WHERE url = :url")
    suspend fun delete(url: String)

    @Query("SELECT EXISTS(SELECT 1 FROM downloaded_urls WHERE url = :url)")
    suspend fun exists(url: String): Boolean
}

@Dao
interface ImageHashDao {
    @Query("SELECT * FROM image_hashes")
    suspend fun getAll(): List<ImageHash>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(hash: ImageHash)

    @Query("SELECT hash FROM image_hashes")
    suspend fun getAllHashes(): List<String>

    @Query("DELETE FROM image_hashes WHERE hash = :hash")
    suspend fun delete(hash: String)
}

@Database(entities = [DownloadedUrl::class, ImageHash::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadedUrlDao(): DownloadedUrlDao
    abstract fun imageHashDao(): ImageHashDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "cosplay_downloader.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
