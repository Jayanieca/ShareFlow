package dev.shareflow.app

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LinkStoreTest {
    private lateinit var database: LinkDatabase
    private lateinit var store: LinkStore

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, LinkDatabase::class.java).build()
        store = LinkStore(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun duplicateIsGlobalAndLeavesOriginalIntact() = runBlocking {
        store.save(null, "HTTPS://EXAMPLE.COM:443", "First", "Keep me", LinkCategory.READ)
        val duplicate = store.save(null, "https://example.com/", "Second", "", LinkCategory.WATCH)
        assertTrue(duplicate is SaveResult.Duplicate)

        val saved = store.observeAll().first().single()
        assertEquals("First", saved.title)
        assertEquals("Keep me", saved.note)
        assertEquals(LinkCategory.READ, saved.category)
    }

    @Test
    fun concurrentSavesProduceOneRow() = runBlocking {
        val results = (1..8).map {
            async { store.save(null, "https://example.com/once", "", "", LinkCategory.INBOX) }
        }.awaitAll()
        assertEquals(1, results.count { it is SaveResult.Saved })
        assertEquals(7, results.count { it is SaveResult.Duplicate })
        assertEquals(1, store.observeAll().first().size)
    }

    @Test
    fun editRetainsIdAndCreationTimeAndRejectsCollision() = runBlocking {
        store.save(null, "https://example.com/a", "", "", LinkCategory.INBOX)
        store.save(null, "https://example.com/b", "B", "", LinkCategory.WATCH)
        val a = store.observeAll().first().single { it.url.endsWith("/a") }

        val rejected = store.save(a.id, "https://example.com/b", "Edited", "context", LinkCategory.REFERENCE)
        assertTrue(rejected is SaveResult.Duplicate)
        assertEquals(a, database.links().findById(a.id))

        val accepted = store.save(a.id, "https://example.com/a2", "Edited", "context", LinkCategory.REFERENCE)
        assertEquals(SaveResult.Saved(LinkCategory.REFERENCE), accepted)
        assertEquals(
            a.copy(url = "https://example.com/a2", title = "Edited", note = "context", category = LinkCategory.REFERENCE),
            database.links().findById(a.id),
        )
    }

    @Test
    fun invalidSaveAndStaleEditDoNotCreateRows() = runBlocking {
        val invalid = store.save(null, "file:///etc/hosts", "", "", LinkCategory.INBOX)
        assertEquals(SaveResult.InvalidUrl, invalid)
        store.save(null, "https://example.com/", "", "", LinkCategory.INBOX)
        val saved = store.observeAll().first().single()
        assertEquals("example.com", saved.title)
        store.delete(saved.id)
        val stale = store.save(saved.id, saved.url, "", "", LinkCategory.INBOX)
        assertEquals(SaveResult.Missing, stale)
        assertTrue(store.observeAll().first().isEmpty())
    }
}
