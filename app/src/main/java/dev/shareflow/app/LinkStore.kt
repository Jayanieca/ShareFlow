package dev.shareflow.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

internal enum class LinkCategory(val label: String) {
    INBOX("Inbox"),
    READ("Read"),
    WATCH("Watch"),
    REFERENCE("Reference"),
}

@Entity(tableName = "links", indices = [Index(value = ["url"], unique = true)])
internal data class SavedLink(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val note: String,
    val category: LinkCategory,
    val createdAt: Long,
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
}

@Database(entities = [SavedLink::class], version = 1)
internal abstract class LinkDatabase : RoomDatabase() {
    abstract fun links(): LinkDao

    companion object {
        @Volatile private var instance: LinkDatabase? = null

        fun get(context: Context): LinkDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                LinkDatabase::class.java,
                "shareflow.db",
            ).build().also { instance = it }
        }
    }
}

internal const val MAX_TITLE_LENGTH = 120
internal const val MAX_NOTE_LENGTH = 500

internal sealed interface SaveResult {
    data class Saved(val category: LinkCategory) : SaveResult
    data class Duplicate(val link: SavedLink) : SaveResult
    data object InvalidUrl : SaveResult
    data object Missing : SaveResult
}

internal class LinkStore(private val database: LinkDatabase) {
    private val dao = database.links()

    fun observeAll(): Flow<List<SavedLink>> = dao.observeAll()

    suspend fun save(
        id: Long?,
        url: String,
        title: String,
        note: String,
        category: LinkCategory,
    ): SaveResult {
        val normalized = LinkUrl.parse(url) ?: return SaveResult.InvalidUrl

        return database.withTransaction {
            val original = id?.let { dao.findById(it) }
            if (id != null && original == null) return@withTransaction SaveResult.Missing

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
                createdAt = original?.createdAt ?: System.currentTimeMillis(),
            )
            if (original == null) {
                check(dao.insert(link) != -1L)
            } else {
                check(dao.update(link) == 1)
            }
            SaveResult.Saved(category)
        }
    }

    suspend fun delete(id: Long) {
        dao.delete(id)
    }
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
