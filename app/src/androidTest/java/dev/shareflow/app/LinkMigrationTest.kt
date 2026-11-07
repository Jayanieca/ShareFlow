package dev.shareflow.app

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LinkMigrationTest {
    @Test
    fun updatingVersionOnePreservesSavedLinks() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        val url = "https://example.com/saved-before-update"
        val schema = instrumentation.context.assets.open("dev.shareflow.app.LinkDatabase/1.json")
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        val entity = schema.getJSONArray("entities").getJSONObject(0)
        val placeholder = "${'$'}{TABLE_NAME}"
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { old ->
                old.execSQL(entity.getString("createSql").replace(placeholder, "links"))
                val index = entity.getJSONArray("indices").getJSONObject(0)
                old.execSQL(index.getString("createSql").replace(placeholder, "links"))
                val setup = schema.getJSONArray("setupQueries")
                repeat(setup.length()) { old.execSQL(setup.getString(it)) }
                old.execSQL(
                    "INSERT INTO links VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf(42, url, "Saved before update", "Keep this note", "READ", 12345),
                )
                old.version = 1
            }

            val updated = Room.databaseBuilder(context, LinkDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2).build()
            try {
                assertEquals(
                    SavedLink(42, url, "Saved before update", "Keep this note", LinkCategory.READ, 12345),
                    updated.links().findByUrl(url),
                )
                assertEquals(true, LinkStore(updated).saveFolder(null, "After update"))
            } finally {
                updated.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
