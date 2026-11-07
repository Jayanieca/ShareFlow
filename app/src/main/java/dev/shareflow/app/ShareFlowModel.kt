package dev.shareflow.app

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal sealed interface LibraryState {
    data object Loading : LibraryState
    data object Failed : LibraryState
    data class Ready(val links: List<SavedLink>) : LibraryState
}

internal sealed interface EditorStatus {
    data object Ready : EditorStatus
    data object Saving : EditorStatus
    data object Failed : EditorStatus
    data class Finished(val result: SaveResult) : EditorStatus
}

internal class ShareFlowModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {
    private val store = LinkStore(LinkDatabase.get(application))
    private val editorStatus = MutableStateFlow<EditorStatus>(
        savedState.get<String>("savedCategory")?.let {
            EditorStatus.Finished(SaveResult.Saved(LinkCategory.valueOf(it)))
        } ?: EditorStatus.Ready,
    )
    val editor = editorStatus.asStateFlow()
    val library = store.observeAll()
        .map<List<SavedLink>, LibraryState> { LibraryState.Ready(it) }
        .catch { error ->
            if (error is SQLiteException) emit(LibraryState.Failed) else throw error
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState.Loading)

    fun clearEditorStatus() {
        if (editorStatus.value == EditorStatus.Saving) return
        savedState.remove<String>("savedCategory")
        editorStatus.value = EditorStatus.Ready
    }

    fun save(id: Long?, url: String, title: String, note: String, category: LinkCategory) {
        if (editorStatus.value == EditorStatus.Saving) return
        editorStatus.value = EditorStatus.Saving
        viewModelScope.launch {
            editorStatus.value = try {
                val result = store.save(id, url, title, note, category)
                if (result is SaveResult.Saved) savedState["savedCategory"] = result.category.name
                EditorStatus.Finished(result)
            } catch (_: SQLiteException) {
                EditorStatus.Failed
            }
        }
    }

    suspend fun delete(id: Long): Boolean = try {
        store.delete(id)
        true
    } catch (_: SQLiteException) {
        false
    }
}
