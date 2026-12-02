package com.example.data.local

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

@Entity(tableName = "local_projects")
data class LocalProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val editorType: String,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val accentHex: String,
    val layerCount: Int,
    val summaryText: String,
    val payloadJson: String,
    val imageUriString: String?,
    val updatedAtMillis: Long,
    val folder: String = "General",
    val isFavorite: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAtMillis: Long = 0L,
    val thumbnailPath: String? = null,
    val ownerUsername: String = "guest"
)

@Entity(tableName = "studio_accounts")
data class StudioAccountEntity(
    @PrimaryKey val id: String,
    val username: String,
    val displayName: String,
    val role: String, // "OWNER" or "ADMIN"
    val passwordHash: String,
    val passwordSalt: String,
    val permissionsCsv: String,
    val isActive: Boolean = true,
    val failedAttempts: Int = 0,
    val lockedUntilMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val lastLoginMillis: Long = 0L
)

@Entity(tableName = "studio_sessions")
data class StudioSessionEntity(
    @PrimaryKey val sessionId: String,
    val accountId: String,
    val username: String,
    val role: String,
    val deviceLabel: String,
    val createdAtMillis: Long,
    val lastActiveMillis: Long,
    val isActive: Boolean = true
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val actorId: String,
    val actorUsername: String,
    val actorRole: String,
    val action: String,
    val target: String,
    val details: String,
    val severity: String = "INFO", // INFO, WARN, SECURITY
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_palettes")
data class SavedPaletteEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorsCsv: String,
    val harmonyName: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "export_history")
data class ExportRecordEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val format: String,
    val width: Int,
    val height: Int,
    val byteSize: Long,
    val uriString: String,
    val sourceTool: String,
    val exportedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface LocalProjectDao {
    @Query("SELECT * FROM local_projects WHERE isDeleted = 0 ORDER BY isFavorite DESC, updatedAtMillis DESC")
    fun observeActive(): Flow<List<LocalProjectEntity>>

    @Query("SELECT * FROM local_projects ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<LocalProjectEntity>>

    @Query("SELECT * FROM local_projects")
    suspend fun getAllOnce(): List<LocalProjectEntity>

    @Query("SELECT * FROM local_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocalProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: LocalProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(projects: List<LocalProjectEntity>)

    @Query("UPDATE local_projects SET title = :newTitle, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun rename(id: String, newTitle: String, updatedAt: Long)

    @Query("UPDATE local_projects SET isFavorite = :favorite, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, updatedAt: Long)

    @Query("UPDATE local_projects SET folder = :folder, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun setFolder(id: String, folder: String, updatedAt: Long)

    @Query("UPDATE local_projects SET isDeleted = 1, deletedAtMillis = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long)

    @Query("UPDATE local_projects SET isDeleted = 0, deletedAtMillis = 0, updatedAtMillis = :restoredAt WHERE id = :id")
    suspend fun restore(id: String, restoredAt: Long)

    @Query("DELETE FROM local_projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM local_projects WHERE isDeleted = 1")
    suspend fun emptyTrash()
}

@Dao
interface StudioAccountDao {
    @Query("SELECT * FROM studio_accounts ORDER BY CASE WHEN role = 'OWNER' THEN 0 ELSE 1 END, createdAtMillis ASC")
    fun observeAllAccounts(): Flow<List<StudioAccountEntity>>

    @Query("SELECT * FROM studio_accounts WHERE role = 'OWNER' LIMIT 1")
    fun observeOwner(): Flow<StudioAccountEntity?>

    @Query("SELECT * FROM studio_accounts WHERE role = 'OWNER' LIMIT 1")
    suspend fun getOwnerOnce(): StudioAccountEntity?

    @Query("SELECT * FROM studio_accounts WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun getByUsername(username: String): StudioAccountEntity?

    @Query("SELECT * FROM studio_accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): StudioAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: StudioAccountEntity)

    @Query("DELETE FROM studio_accounts WHERE id = :id AND role != 'OWNER'")
    suspend fun deleteAdminById(id: String)
}

@Dao
interface StudioSessionDao {
    @Query("SELECT * FROM studio_sessions WHERE isActive = 1 ORDER BY lastActiveMillis DESC")
    fun observeActiveSessions(): Flow<List<StudioSessionEntity>>

    @Query("SELECT * FROM studio_sessions WHERE sessionId = :sessionId AND isActive = 1 LIMIT 1")
    suspend fun getActiveSession(sessionId: String): StudioSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: StudioSessionEntity)

    @Query("UPDATE studio_sessions SET isActive = 0 WHERE sessionId = :sessionId")
    suspend fun deactivateSession(sessionId: String)

    @Query("UPDATE studio_sessions SET isActive = 0 WHERE accountId = :accountId")
    suspend fun deactivateSessionsForAccount(accountId: String)

    @Query("UPDATE studio_sessions SET isActive = 0")
    suspend fun deactivateAll()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestampMillis DESC LIMIT 300")
    fun observeRecent(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun clearAll()
}

@Dao
interface SavedPaletteDao {
    @Query("SELECT * FROM saved_palettes ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<SavedPaletteEntity>>

    @Query("SELECT * FROM saved_palettes")
    suspend fun getAllOnce(): List<SavedPaletteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(palette: SavedPaletteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(palettes: List<SavedPaletteEntity>)

    @Query("DELETE FROM saved_palettes WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ExportRecordDao {
    @Query("SELECT * FROM export_history ORDER BY exportedAtMillis DESC LIMIT 100")
    fun observeAll(): Flow<List<ExportRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ExportRecordEntity)

    @Query("DELETE FROM export_history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM export_history")
    suspend fun clearAll()
}

@Database(
    entities = [
        LocalProjectEntity::class,
        StudioAccountEntity::class,
        StudioSessionEntity::class,
        ActivityLogEntity::class,
        SavedPaletteEntity::class,
        ExportRecordEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LocalProjectDatabase : RoomDatabase() {
    abstract fun projectDao(): LocalProjectDao
    abstract fun accountDao(): StudioAccountDao
    abstract fun sessionDao(): StudioSessionDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun savedPaletteDao(): SavedPaletteDao
    abstract fun exportRecordDao(): ExportRecordDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_projects ADD COLUMN folder TEXT NOT NULL DEFAULT 'General'")
                db.execSQL("ALTER TABLE local_projects ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_projects ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_projects ADD COLUMN deletedAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_projects ADD COLUMN thumbnailPath TEXT")
                db.execSQL("ALTER TABLE local_projects ADD COLUMN ownerUsername TEXT NOT NULL DEFAULT 'guest'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `studio_accounts` (
                        `id` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL,
                        `passwordSalt` TEXT NOT NULL,
                        `permissionsCsv` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `failedAttempts` INTEGER NOT NULL,
                        `lockedUntilMillis` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `lastLoginMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `studio_sessions` (
                        `sessionId` TEXT NOT NULL,
                        `accountId` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `deviceLabel` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `lastActiveMillis` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        PRIMARY KEY(`sessionId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activity_logs` (
                        `id` TEXT NOT NULL,
                        `actorId` TEXT NOT NULL,
                        `actorUsername` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `target` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        `severity` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_palettes` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorsCsv` TEXT NOT NULL,
                        `harmonyName` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `export_history` (
                        `id` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `byteSize` INTEGER NOT NULL,
                        `uriString` TEXT NOT NULL,
                        `sourceTool` TEXT NOT NULL,
                        `exportedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: LocalProjectDatabase? = null

        fun getInstance(context: Context): LocalProjectDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalProjectDatabase::class.java,
                    "zchilucxs_local_projects.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
