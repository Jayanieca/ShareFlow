package dev.shareflow.app

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal sealed interface LibraryState {
    data object Loading : LibraryState
    data object Failed : LibraryState
    data class Ready(val links: List<SavedLink>, val folders: List<LinkFolder>) : LibraryState
}

internal sealed interface EditorStatus {
    data object Ready : EditorStatus
    data object Saving : EditorStatus
    data object Failed : EditorStatus
    data class Finished(val result: SaveResult) : EditorStatus
}

internal class ShareFlowModel(
    private val application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {
    private val store = LinkStore(LinkDatabase.get(application))
    private val editorStatus = MutableStateFlow<EditorStatus>(
        savedState.get<String>("savedCategory")?.let {
            EditorStatus.Finished(SaveResult.Saved(LinkCategory.valueOf(it), savedState["savedId"] ?: 0L))
        } ?: EditorStatus.Ready,
    )
    val editor = editorStatus.asStateFlow()
    val reminderLink = savedState.getStateFlow<Long?>("reminderLink", null)
    val library = store.observeAll()
        .combine<List<SavedLink>, List<LinkFolder>, LibraryState>(store.observeFolders()) { links, folders ->
            LibraryState.Ready(links, folders)
        }
        .catch { error ->
            if (error is SQLiteException) emit(LibraryState.Failed) else throw error
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState.Loading)
    val folders = store.observeFolders()
        .catch { error -> if (error is SQLiteException) emit(emptyList()) else throw error }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun openReminder(id: Long?) {
        savedState["reminderLink"] = id
    }

    fun refreshReminders() {
        viewModelScope.launch {
            try {
                LinkReminders.syncAll(application)
            } catch (error: SQLiteException) {
                Log.w("ShareFlow", "Could not restore link reminders", error)
            }
        }
    }

    fun clearEditorStatus() {
        if (editorStatus.value == EditorStatus.Saving) return
        savedState.remove<String>("savedCategory")
        savedState.remove<Long>("savedId")
        editorStatus.value = EditorStatus.Ready
    }

    fun save(id: Long?, draft: LinkDraft) {
        if (editorStatus.value == EditorStatus.Saving) return
        editorStatus.value = EditorStatus.Saving
        viewModelScope.launch {
            editorStatus.value = try {
                val result = store.save(
                    id, draft.url, draft.title, draft.note, draft.category, draft.folderId, draft.reminderAt,
                )
                if (result is SaveResult.Saved) {
                    LinkReminders.sync(application, result.id)
                    savedState["savedCategory"] = result.category.name
                    savedState["savedId"] = result.id
                }
                EditorStatus.Finished(result)
            } catch (_: SQLiteException) {
                EditorStatus.Failed
            }
        }
    }

    suspend fun delete(id: Long): Boolean = try {
        store.delete(id)
        LinkReminders.sync(application, id)
        true
    } catch (_: SQLiteException) {
        false
    }

    suspend fun saveFolder(id: Long?, name: String): Boolean = try {
        store.saveFolder(id, name)
    } catch (_: SQLiteException) {
        false
    }

    suspend fun deleteFolder(id: Long): Boolean = try {
        store.deleteFolder(id)
    } catch (_: SQLiteException) {
        false
    }
}
