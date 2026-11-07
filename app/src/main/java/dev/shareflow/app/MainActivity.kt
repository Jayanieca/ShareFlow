package dev.shareflow.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val model: ShareFlowModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleReminder(intent)
        setContent {
            ShareFlowTheme {
                val library by model.library.collectAsStateWithLifecycle()
                val editor by model.editor.collectAsStateWithLifecycle()
                val reminderLink by model.reminderLink.collectAsStateWithLifecycle()
                LibraryScreen(
                    library = library,
                    editor = editor,
                    onOpen = ::openLink,
                    onSave = model::save,
                    onClearStatus = model::clearEditorStatus,
                    onDelete = model::delete,
                    onSaveFolder = model::saveFolder,
                    onDeleteFolder = model::deleteFolder,
                    reminderLink = reminderLink,
                    onReminderOpened = { model.openReminder(null) },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refreshReminders()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleReminder(intent)
    }

    private fun handleReminder(intent: Intent) {
        if (intent.action == LinkReminders.OPEN_LINK) {
            LinkReminders.linkId(intent)?.let(model::openReminder)
        }
    }

    private fun openLink(value: String): Boolean {
        val url = LinkUrl.parse(value) ?: return false
        val intent = Intent(Intent.ACTION_VIEW, url.value.toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
        return try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
