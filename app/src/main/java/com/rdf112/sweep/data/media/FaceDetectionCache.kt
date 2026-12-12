package com.rdf112.sweep.data.media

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

@Entity(tableName = "face_detection_cache")
data class FaceCacheRow(
    @PrimaryKey val mediaId: String,
    val dateModified: Long,
    val containsFace: Boolean,
)

@Dao
interface FaceDetectionCacheDao {
    @Query("SELECT containsFace FROM face_detection_cache WHERE mediaId = :mediaId AND dateModified = :modified LIMIT 1")
    suspend fun get(mediaId: String, modified: Long): Boolean?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(row: FaceCacheRow)

    @Query("DELETE FROM face_detection_cache WHERE mediaId = :mediaId AND dateModified != :modified")
    suspend fun discardStale(mediaId: String, modified: Long)
}

@Database(entities = [FaceCacheRow::class], version = 1, exportSchema = false)
abstract class FaceDetectionCacheDatabase : RoomDatabase() {
    abstract fun faceDao(): FaceDetectionCacheDao

    companion object {
        @Volatile private var instance: FaceDetectionCacheDatabase? = null
        fun get(context: Context): FaceDetectionCacheDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                FaceDetectionCacheDatabase::class.java,
                "face_detection_cache.db",
            ).build().also { instance = it }
        }
    }
}
