package com.example.data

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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val status: String,
    val aspectRatio: String,
    val durationMs: Long,
    val thumbnailPath: String?,
    val updatedAt: Long,
    val lastOpenedAt: Long = updatedAt,
    val isCustomCover: Boolean = false,
    val timelineJson: String
)

@Entity(tableName = "cached_assets")
data class CachedAssetEntity(
    @PrimaryKey val assetId: String,
    val title: String,
    val kind: String,
    val category: String,
    val source: String,
    val remoteUrl: String,
    val thumbnailUrl: String?,
    val localPath: String,
    val mimeType: String,
    val cachedAt: Long
)

@Entity(tableName = "saved_audio")
data class SavedAudioEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val sourceLabel: String,
    val localPath: String,
    val durationMs: Long,
    val createdAt: Long
)

@Entity(tableName = "template_prefs")
data class TemplatePrefEntity(
    @PrimaryKey val templateId: String,
    val isBookmarked: Boolean = false,
    val isBlocked: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "generated_assets")
data class GeneratedAssetEntity(
    @PrimaryKey val id: String,
    val type: String, // IMAGE, VOICE_TTS, SCRIPT_TEXT, VIDEO_CLIP
    val title: String,
    val prompt: String,
    val aspectRatio: String,
    val localFilePath: String?,
    val textContent: String?,
    val durationMs: Long,
    val providerName: String,
    val createdAt: Long
)

@Entity(tableName = "json_extensions")
data class JsonExtensionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sourceUrl: String,
    val rawJson: String,
    val isEnabled: Boolean = true,
    val sizeBytes: Int,
    val lastSyncedAt: Long
)

@Entity(tableName = "custom_templates")
data class CustomTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val creatorHandle: String,
    val creatorName: String,
    val tagsCsv: String,
    val durationMs: Long,
    val clipCount: Int,
    val aspectRatio: String,
    val timelineJson: String,
    val createdAt: Long
)

@Entity(tableName = "saved_collections")
data class SavedCollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val templateIdsCsv: String,
    val isSystemDefault: Boolean = false,
    val createdAt: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY lastOpenedAt DESC, updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun countProjects(): Int
}

@Dao
interface CachedAssetDao {
    @Query("SELECT * FROM cached_assets ORDER BY cachedAt DESC")
    fun observeAll(): Flow<List<CachedAssetEntity>>

    @Query("SELECT * FROM cached_assets WHERE assetId = :assetId LIMIT 1")
    suspend fun getById(assetId: String): CachedAssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CachedAssetEntity)

    @Query("DELETE FROM cached_assets WHERE assetId = :assetId")
    suspend fun deleteById(assetId: String)
}

@Dao
interface SavedAudioDao {
    @Query("SELECT * FROM saved_audio ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedAudioEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SavedAudioEntity)

    @Query("DELETE FROM saved_audio WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface TemplatePrefDao {
    @Query("SELECT * FROM template_prefs")
    fun observeAll(): Flow<List<TemplatePrefEntity>>

    @Query("SELECT * FROM template_prefs WHERE templateId = :templateId LIMIT 1")
    suspend fun getById(templateId: String): TemplatePrefEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pref: TemplatePrefEntity)
}

@Dao
interface GeneratedAssetDao {
    @Query("SELECT * FROM generated_assets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<GeneratedAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: GeneratedAssetEntity)

    @Query("DELETE FROM generated_assets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface JsonExtensionDao {
    @Query("SELECT * FROM json_extensions ORDER BY lastSyncedAt DESC")
    fun observeAll(): Flow<List<JsonExtensionEntity>>

    @Query("SELECT * FROM json_extensions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): JsonExtensionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: JsonExtensionEntity)

    @Query("UPDATE json_extensions SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM json_extensions WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CustomTemplateDao {
    @Query("SELECT * FROM custom_templates ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomTemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CustomTemplateEntity)

    @Query("DELETE FROM custom_templates WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SavedCollectionDao {
    @Query("SELECT * FROM saved_collections ORDER BY isSystemDefault DESC, createdAt ASC")
    fun observeAll(): Flow<List<SavedCollectionEntity>>

    @Query("SELECT * FROM saved_collections WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavedCollectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SavedCollectionEntity)

    @Query("DELETE FROM saved_collections WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        ProjectEntity::class,
        CachedAssetEntity::class,
        SavedAudioEntity::class,
        TemplatePrefEntity::class,
        GeneratedAssetEntity::class,
        JsonExtensionEntity::class,
        CustomTemplateEntity::class,
        SavedCollectionEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun cachedAssetDao(): CachedAssetDao
    abstract fun savedAudioDao(): SavedAudioDao
    abstract fun templatePrefDao(): TemplatePrefDao
    abstract fun generatedAssetDao(): GeneratedAssetDao
    abstract fun jsonExtensionDao(): JsonExtensionDao
    abstract fun customTemplateDao(): CustomTemplateDao
    abstract fun savedCollectionDao(): SavedCollectionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_assets` (
                        `assetId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `remoteUrl` TEXT NOT NULL,
                        `thumbnailUrl` TEXT,
                        `localPath` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`assetId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_audio` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `localPath` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `template_prefs` (
                        `templateId` TEXT NOT NULL,
                        `isBookmarked` INTEGER NOT NULL,
                        `isBlocked` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`templateId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `generated_assets` (
                        `id` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `prompt` TEXT NOT NULL,
                        `aspectRatio` TEXT NOT NULL,
                        `localFilePath` TEXT,
                        `textContent` TEXT,
                        `durationMs` INTEGER NOT NULL,
                        `providerName` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `json_extensions` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `sourceUrl` TEXT NOT NULL,
                        `rawJson` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `lastSyncedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_templates` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `creatorHandle` TEXT NOT NULL,
                        `creatorName` TEXT NOT NULL,
                        `tagsCsv` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `clipCount` INTEGER NOT NULL,
                        `aspectRatio` TEXT NOT NULL,
                        `timelineJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_collections` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `templateIdsCsv` TEXT NOT NULL,
                        `isSystemDefault` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `lastOpenedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `projects` SET `lastOpenedAt` = `updatedAt` WHERE `lastOpenedAt` = 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `isCustomCover` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "edit_everything.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
