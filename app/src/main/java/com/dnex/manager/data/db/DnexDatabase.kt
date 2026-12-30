package com.dnex.manager.data.db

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "file_tags")
data class FileTagEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: Long,
    val isBuiltIn: Boolean = false
)

@Entity(
    tableName = "file_tag_assignments",
    primaryKeys = ["filePath", "tagId"]
)
data class FileTagAssignmentEntity(
    val filePath: String,
    val tagId: String,
    val taggedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "workspace_bookmarks")
data class WorkspaceBookmarkEntity(
    @PrimaryKey val path: String,
    val name: String,
    val accentHex: Long = 0xFF2563EB,
    val sortOrder: Int = 0
)

@Entity(tableName = "playback_positions")
data class PlaybackPositionEntity(
    @PrimaryKey val filePath: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface DnexDao {

    @Query("SELECT * FROM file_tags ORDER BY isBuiltIn DESC, name ASC")
    fun observeAllTags(): Flow<List<FileTagEntity>>

    @Query("SELECT COUNT(*) FROM file_tags")
    suspend fun tagCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTag(tag: FileTagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTags(tags: List<FileTagEntity>)

    @Query("DELETE FROM file_tags WHERE id = :tagId AND isBuiltIn = 0")
    suspend fun deleteCustomTag(tagId: String)

    @Query("SELECT * FROM file_tag_assignments ORDER BY taggedAtMillis DESC")
    fun observeAllAssignments(): Flow<List<FileTagAssignmentEntity>>

    @Query("SELECT filePath FROM file_tag_assignments WHERE tagId = :tagId ORDER BY taggedAtMillis DESC")
    suspend fun getFilePathsForTag(tagId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun assignTag(entity: FileTagAssignmentEntity)

    @Query("DELETE FROM file_tag_assignments WHERE filePath = :filePath AND tagId = :tagId")
    suspend fun removeTagAssignment(filePath: String, tagId: String)

    @Query("SELECT * FROM workspace_bookmarks ORDER BY sortOrder ASC, name ASC")
    fun observeBookmarks(): Flow<List<WorkspaceBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: WorkspaceBookmarkEntity)

    @Query("DELETE FROM workspace_bookmarks WHERE path = :path")
    suspend fun deleteBookmark(path: String)

    // Video playback position memory
    @Query("SELECT * FROM playback_positions WHERE filePath = :filePath LIMIT 1")
    suspend fun getPlaybackPosition(filePath: String): PlaybackPositionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlaybackPosition(entity: PlaybackPositionEntity)

    @Query("DELETE FROM playback_positions WHERE filePath = :filePath")
    suspend fun clearPlaybackPosition(filePath: String)
}

@Database(
    entities = [
        FileTagEntity::class,
        FileTagAssignmentEntity::class,
        WorkspaceBookmarkEntity::class,
        PlaybackPositionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DnexDatabase : RoomDatabase() {
    abstract fun dnexDao(): DnexDao

    companion object {
        @Volatile
        private var INSTANCE: DnexDatabase? = null

        fun getInstance(context: Context): DnexDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DnexDatabase::class.java,
                    "dnex_manager.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        val defaultTags = listOf(
            FileTagEntity("work", "Work", 0xFF2563EB, isBuiltIn = true),
            FileTagEntity("invoices", "Invoices", 0xFFD4AF37, isBuiltIn = true),
            FileTagEntity("client", "Client", 0xFF059669, isBuiltIn = true),
            FileTagEntity("personal", "Personal", 0xFF7C3AED, isBuiltIn = true),
            FileTagEntity("urgent", "Urgent", 0xFFDC2626, isBuiltIn = true)
        )
    }
}
