package dev.shareflow.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LinkEditor(
    heading: String,
    initialUrl: String,
    initialTitle: String,
    initialNote: String = "",
    initialCategory: LinkCategory = LinkCategory.INBOX,
    initialFolderId: Long? = null,
    initialReminderAt: Long? = null,
    folders: List<LinkFolder> = emptyList(),
    choices: List<LinkUrl> = emptyList(),
    helper: String,
    status: EditorStatus,
    onCancel: () -> Unit,
    onSave: (LinkDraft) -> Unit,
    onChange: () -> Unit,
    onLibrary: (() -> Unit)? = null,
) {
    var url by rememberSaveable { mutableStateOf(initialUrl) }
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var note by rememberSaveable { mutableStateOf(initialNote) }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var folderId by rememberSaveable { mutableStateOf(initialFolderId) }
    var reminderAt by rememberSaveable { mutableStateOf(initialReminderAt) }
    var choicesOpen by remember { mutableStateOf(false) }
    var foldersOpen by remember { mutableStateOf(false) }
    val busy = status == EditorStatus.Saving
    val result = (status as? EditorStatus.Finished)?.result
    val urlTooLong = url.length > LinkUrl.MAX_LENGTH
    val error = when {
        urlTooLong -> "The web address is too long. Use up to ${LinkUrl.MAX_LENGTH} characters."
        status == EditorStatus.Failed -> "Could not save this link. Try again."
        result == SaveResult.InvalidUrl -> "Enter a supported URL starting with http:// or https://."
        result is SaveResult.Duplicate ->
            "Already saved in ${result.link.category.label} as “${result.link.title}”."
        result == SaveResult.Missing -> "This link is no longer in your library."
        result == SaveResult.FolderMissing -> "That folder was removed. Choose another folder or Unfiled."
        result == SaveResult.InvalidReminder -> "Choose a future reminder time or remove the reminder."
        else -> null
    }
    BackHandler { if (!busy) onCancel() }

    Scaffold(topBar = { EditorAppBar(heading, busy, onCancel) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(helper, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (choices.size > 1) {
                Column {
                    OutlinedButton(enabled = !busy, onClick = { choicesOpen = true }) {
                        Text("Choose from ${choices.size} links")
                    }
                    DropdownMenu(expanded = choicesOpen, onDismissRequest = { choicesOpen = false }) {
                        choices.forEach { choice ->
                            DropdownMenuItem(
                                text = {
                                    Text(choice.value, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                },
                                onClick = {
                                    url = choice.value
                                    choicesOpen = false
                                    onChange()
                                },
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = url,
                onValueChange = {
                    url = it.take(LinkUrl.MAX_LENGTH + 1)
                    onChange()
                },
                label = { Text("Web address") },
                placeholder = { Text("https://example.com") },
                singleLine = true,
                enabled = !busy,
                isError = urlTooLong || result == SaveResult.InvalidUrl || result is SaveResult.Duplicate,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(MAX_TITLE_LENGTH)
                    onChange()
                },
                label = { Text("Title (optional)") },
                placeholder = { Text("Uses the website name if left blank") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = {
                    note = it.take(MAX_NOTE_LENGTH)
                    onChange()
                },
                label = { Text("Why I saved it (optional)") },
                placeholder = { Text("What will you want to remember?") },
                supportingText = { Text("${note.length} / $MAX_NOTE_LENGTH") },
                minLines = 2,
                maxLines = 4,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Category", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LinkCategory.entries.forEach { option ->
                    FilterChip(
                        selected = category == option,
                        onClick = {
                            category = option
                            onChange()
                        },
                        enabled = !busy,
                        label = { Text(option.label) },
                    )
                }
            }
            Column {
                Text("Folder (optional)", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(enabled = !busy, onClick = { foldersOpen = true }) {
                    Text(folders.firstOrNull { it.id == folderId }?.name
                        ?: if (folderId == null) "Unfiled" else "Choose folder")
                }
                DropdownMenu(expanded = foldersOpen, onDismissRequest = { foldersOpen = false }) {
                    DropdownMenuItem(text = { Text("Unfiled") }, onClick = {
                        folderId = null
                        foldersOpen = false
                        onChange()
                    })
                    folders.forEach { folder ->
                        DropdownMenuItem(text = { Text(folder.name) }, onClick = {
                            folderId = folder.id
                            foldersOpen = false
                            onChange()
                        })
                    }
                }
            }
            ReminderField(value = reminderAt, enabled = !busy, onChange = {
                reminderAt = it
                onChange()
            })
            if (error != null) {
                Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Button(
                enabled = !busy && !urlTooLong && url.isNotBlank() && result != SaveResult.Missing,
                onClick = { onSave(LinkDraft(url, title, note, category, folderId, reminderAt)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (busy) "Saving…" else "Save link")
            }
            if (result is SaveResult.Duplicate && onLibrary != null) {
                TextButton(onClick = onLibrary) { Text("Open library") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorAppBar(title: String, busy: Boolean, onCancel: () -> Unit) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        actions = { TextButton(enabled = !busy, onClick = onCancel) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun CaptureComplete(category: LinkCategory, onDone: () -> Unit, onLibrary: () -> Unit) {
    BackHandler(onBack = onDone)
    Scaffold(topBar = { TopAppBar(title = { Text("ShareFlow") }) }) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Link saved", style = MaterialTheme.typography.headlineMedium)
            Text("Find it in ${category.label} in your library.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDone) { Text("Done") }
                OutlinedButton(onClick = onLibrary) { Text("Open library") }
            }
        }
    }
}
