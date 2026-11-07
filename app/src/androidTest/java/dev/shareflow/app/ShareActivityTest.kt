package dev.shareflow.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShareActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun readsPlainTextAndClipDataButIgnoresOtherIntentTypes() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            clipData = ClipData.newPlainText("Shared text", "From a note: https://example.com/clip")
            putExtra(Intent.EXTRA_SUBJECT, "A useful clip")
        }
        val result = readSharedLink(intent)
        assertEquals("https://example.com/clip", result.choices.single().value)
        assertEquals("A useful clip", result.title)

        intent.type = "image/png"
        assertEquals(SharedLinkDraft(), readSharedLink(intent))
        intent.type = "text/plain"
        intent.action = Intent.ACTION_VIEW
        assertEquals(SharedLinkDraft(), readSharedLink(intent))
    }

    @Test
    fun shareRequiresConfirmationAndRecreationDoesNotSaveAgain() {
        val url = "https://example.com/shareflow-test-${UUID.randomUUID()}"
        val dao = LinkDatabase.get(context).links()
        val intent = Intent(Intent.ACTION_SEND).apply {
            setClass(context, ShareActivity::class.java)
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Article: $url")
            putExtra(Intent.EXTRA_SUBJECT, "ShareFlow test article")
        }
        try {
            ActivityScenario.launch<ShareActivity>(intent).use { scenario ->
                compose.onNodeWithText("Review shared link").assertExists()
                assertNull(runBlocking { dao.findByUrl(url) })
                compose.onNodeWithText("Save link").performScrollTo().performClick()
                compose.waitUntil(timeoutMillis = 10_000) {
                    compose.onAllNodesWithText("Link saved").fetchSemanticsNodes().isNotEmpty()
                }
                val saved = runBlocking { checkNotNull(dao.findByUrl(url)) }
                assertEquals("ShareFlow test article", saved.title)
                scenario.recreate()
                compose.onNodeWithText("Link saved").assertExists()
                assertEquals(saved, runBlocking { dao.findByUrl(url) })
            }
        } finally {
            runBlocking { dao.findByUrl(url)?.let { dao.delete(it.id) } }
        }
    }

    @Test
    fun newShareOpensItsOwnReviewWhileFirstDraftStaysOpen() {
        val firstUrl = "https://example.com/first-draft"
        val secondUrl = "https://example.com/second-draft"
        fun share(url: String) = Intent(Intent.ACTION_SEND)
            .setClass(context, ShareActivity::class.java)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, url)

        ActivityScenario.launch<ShareActivity>(share(firstUrl)).use { scenario ->
            compose.onNodeWithText(firstUrl).assertExists()
            scenario.onActivity {
                it.startActivity(share(secondUrl).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodesWithText(secondUrl).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Cancel").performClick()
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodesWithText(firstUrl).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}
