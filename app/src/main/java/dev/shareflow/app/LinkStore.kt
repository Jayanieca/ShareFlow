package dev.shareflow.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.Locale
import kotlinx.coroutines.flow.Flow

internal enum class LinkCategory(val label: String) {
    INBOX("Inbox"),
    READ("Read"),
    WATCH("Watch"),
    REFERENCE("Reference"),
}

@Entity(tableName = "folders", indices = [Index(value = ["nameKey"], unique = true)])
internal data class LinkFolder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameKey: String,
)

@Entity(
    tableName = "links",
    indices = [Index(value = ["url"], unique = true), Index(value = ["folderId"])],
    foreignKeys = [ForeignKey(
        entity = LinkFolder::class,
        parentColumns = ["id"],
        childColumns = ["folderId"],
        onDelete = ForeignKey.SET_NULL,
    )],
)
internal data class SavedLink(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val note: String,
    val category: LinkCategory,
    val createdAt: Long,
    val folderId: Long? = null,
    val reminderAt: Long? = null,
)

@Dao
internal interface LinkDao {
    @Query("SELECT * FROM links ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<SavedLink>>

    @Query("SELECT * FROM links WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): SavedLink?

    @Query("SELECT * FROM links WHERE id = :id")
    suspend fun findById(id: Long): SavedLink?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(link: SavedLink): Long

    @Update(onConflict = OnConflictStrategy.IGNORE)
    suspend fun update(link: SavedLink): Int

    @Query("DELETE FROM links WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Query("SELECT * FROM links WHERE reminderAt IS NOT NULL")
    suspend fun withReminders(): List<SavedLink>

    @Query("UPDATE links SET reminderAt = NULL WHERE id = :id AND reminderAt = :scheduledAt")
    suspend fun clearReminder(id: Long, scheduledAt: Long)
}

@Dao
internal interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<LinkFolder>>

    @Query("SELECT EXISTS(SELECT 1 FROM folders WHERE id = :id)")
    suspend fun exists(id: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(folder: LinkFolder): Long

    @Query("UPDATE OR IGNORE folders SET name = :name, nameKey = :nameKey WHERE id = :id")
    suspend fun rename(id: Long, name: String, nameKey: String): Int

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun delete(id: Long): Int
}

internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS folders (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, nameKey TEXT NOT NULL)",
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_folders_nameKey ON folders (nameKey)")
        db.execSQL("ALTER TABLE links ADD COLUMN folderId INTEGER REFERENCES folders(id) ON DELETE SET NULL")
        db.execSQL("ALTER TABLE links ADD COLUMN reminderAt INTEGER")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_links_folderId ON links (folderId)")
    }
}

@Database(entities = [SavedLink::class, LinkFolder::class], version = 2)
internal abstract class LinkDatabase : RoomDatabase() {
    abstract fun links(): LinkDao
    abstract fun folders(): FolderDao

    companion object {
        @Volatile private var instance: LinkDatabase? = null

        fun get(context: Context): LinkDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                LinkDatabase::class.java,
                "shareflow.db",
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}

internal const val MAX_TITLE_LENGTH = 120
internal const val MAX_NOTE_LENGTH = 500
internal const val MAX_FOLDER_NAME_LENGTH = 60

internal data class LinkDraft(
    val url: String,
    val title: String,
    val note: String,
    val category: LinkCategory,
    val folderId: Long?,
    val reminderAt: Long?,
)

internal sealed interface SaveResult {
    data class Saved(val category: LinkCategory, val id: Long) : SaveResult
    data class Duplicate(val link: SavedLink) : SaveResult
    data object InvalidUrl : SaveResult
    data object Missing : SaveResult
    data object FolderMissing : SaveResult
    data object InvalidReminder : SaveResult
}

internal class LinkStore(private val database: LinkDatabase) {
    private val dao = database.links()
    private val folders = database.folders()

    fun observeAll(): Flow<List<SavedLink>> = dao.observeAll()
    fun observeFolders(): Flow<List<LinkFolder>> = folders.observeAll()

    suspend fun saveFolder(id: Long?, input: String): Boolean {
        val name = input.trim()
        if (name.length !in 1..MAX_FOLDER_NAME_LENGTH) return false
        val key = name.lowercase(Locale.ROOT)
        return if (id == null) {
            folders.insert(LinkFolder(name = name, nameKey = key)) != -1L
        } else {
            folders.rename(id, name, key) == 1
        }
    }

    suspend fun deleteFolder(id: Long): Boolean = folders.delete(id) == 1

    suspend fun save(
        id: Long?,
        url: String,
        title: String,
        note: String,
        category: LinkCategory,
        folderId: Long? = null,
        reminderAt: Long? = null,
    ): SaveResult {
        val normalized = LinkUrl.parse(url) ?: return SaveResult.InvalidUrl

        return database.withTransaction {
            val original = id?.let { dao.findById(it) }
            if (id != null && original == null) return@withTransaction SaveResult.Missing
            if (folderId != null && !folders.exists(folderId)) return@withTransaction SaveResult.FolderMissing
            val now = System.currentTimeMillis()
            if (reminderAt != null && reminderAt <= now && reminderAt != original?.reminderAt) {
                return@withTransaction SaveResult.InvalidReminder
            }

            val existing = dao.findByUrl(normalized.value)
            if (existing != null && existing.id != id) {
                return@withTransaction SaveResult.Duplicate(existing)
            }

            val link = SavedLink(
                id = original?.id ?: 0,
                url = normalized.value,
                title = title.trim().take(MAX_TITLE_LENGTH).ifEmpty { normalized.host },
                note = note.trim().take(MAX_NOTE_LENGTH),
                category = category,
                createdAt = original?.createdAt ?: now,
                folderId = folderId,
                reminderAt = reminderAt,
            )
            val savedId = if (original == null) {
                dao.insert(link).also { check(it != -1L) }
            } else {
                check(dao.update(link) == 1)
                original.id
            }
            SaveResult.Saved(category, savedId)
        }
    }

    suspend fun delete(id: Long) {
        dao.delete(id)
    }
}

internal fun List<LinkFolder>.matchingFolders(query: String): List<LinkFolder> {
    val term = query.trim()
    return filter { it.name.contains(term, ignoreCase = true) }
}

internal fun List<SavedLink>.matching(query: String, category: LinkCategory?): List<SavedLink> {
    val term = query.trim()
    return filter { link ->
        (category == null || link.category == category) &&
            (link.title.contains(term, ignoreCase = true) ||
                link.url.contains(term, ignoreCase = true) ||
                link.note.contains(term, ignoreCase = true) ||
                link.category.label.contains(term, ignoreCase = true))
    }
}
