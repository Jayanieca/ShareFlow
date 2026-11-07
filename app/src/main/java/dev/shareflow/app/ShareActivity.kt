package dev.shareflow.app

import android.content.Intent
import android.os.BadParcelableException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class ShareActivity : ComponentActivity() {
    private val model: ShareFlowModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val draft = readSharedLink(intent)
        setContent {
            ShareFlowTheme {
                val status by model.editor.collectAsStateWithLifecycle()
                val folders by model.folders.collectAsStateWithLifecycle()
                val saved = (status as? EditorStatus.Finished)?.result as? SaveResult.Saved
                if (saved != null) {
                    CaptureComplete(saved.category, onDone = ::finish, onLibrary = ::openLibrary)
                } else {
                    LinkEditor(
                        heading = "Review shared link",
                        initialUrl = draft.choices.firstOrNull()?.value.orEmpty(),
                        initialTitle = draft.title,
                        choices = draft.choices,
                        folders = folders,
                        helper = if (draft.choices.isEmpty()) {
                            "No supported web link was found. Paste a full http:// or https:// URL."
                        } else {
                            "Check the destination and add a note for later."
                        },
                        status = status,
                        onCancel = ::finish,
                        onSave = { model.save(null, it) },
                        onChange = model::clearEditorStatus,
                        onLibrary = ::openLibrary,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refreshReminders()
    }

    private fun openLibrary() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }
}

internal data class SharedLinkDraft(
    val choices: List<LinkUrl> = emptyList(),
    val title: String = "",
)

internal fun readSharedLink(intent: Intent): SharedLinkDraft {
    if (intent.action != Intent.ACTION_SEND || intent.type != "text/plain") return SharedLinkDraft()

    return try {
        val primary = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        val text = primary?.takeUnless { it.isEmpty() }
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text
        val choices = LinkUrl.fromSharedText(text ?: "")
        val title = if (choices.size == 1) {
            intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)
                ?.take(MAX_TITLE_LENGTH)?.toString()?.trim()
                ?.takeUnless { LinkUrl.parse(it) != null }
                .orEmpty()
        } else {
            ""
        }
        SharedLinkDraft(choices, title)
    } catch (_: BadParcelableException) {
        SharedLinkDraft()
    }
}
