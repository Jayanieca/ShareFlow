package dev.shareflow.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryScreen(
    library: LibraryState,
    editor: EditorStatus,
    onOpen: (String) -> Boolean,
    onSave: (Long?, LinkDraft) -> Unit,
    onClearStatus: () -> Unit,
    onDelete: suspend (Long) -> Boolean,
    onSaveFolder: suspend (Long?, String) -> Boolean,
    onDeleteFolder: suspend (Long) -> Boolean,
    reminderLink: Long?,
    onReminderOpened: () -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<LinkCategory?>(null) }
    var editorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var folderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var folderEditorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var folderDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val ready = library as? LibraryState.Ready
    val links = ready?.links.orEmpty()
    val folders = ready?.folders.orEmpty()
    val folder = folders.firstOrNull { it.id == folderId }
    val folderNames = remember(folders) { folders.associate { it.id to it.name } }
    val folderCounts = remember(links) { links.groupingBy { it.folderId }.eachCount() }
    val folderMatches = remember(folders, folder, search) {
        if (folder == null) folders.matchingFolders(search) else emptyList()
    }
    val visible = remember(links, folder, search, filter) {
        val scoped = if (folder == null) links else links.filter { it.folderId == folder.id }
        scoped.matching(search, filter)
    }
    val currentId = editorId
    val closeFolder = {
        folderId = null
        filter = null
        search = ""
    }

    LaunchedEffect(reminderLink, currentId) {
        if (reminderLink != null && currentId == null) {
            onClearStatus()
            editorId = reminderLink
            onReminderOpened()
        }
    }
    LaunchedEffect(ready, folderId) {
        if (ready != null && folderId != null && folder == null) closeFolder()
    }
    BackHandler(enabled = folder != null && currentId == null, onBack = closeFolder)

    LaunchedEffect(editor) {
        val result = (editor as? EditorStatus.Finished)?.result as? SaveResult.Saved
        if (result != null) {
            editorId = null
            onClearStatus()
            // Run outside this effect, which is cancelled when the status clears.
            scope.launch {
                snackbar.showSnackbar(
                    if (currentId == 0L) "Saved to ${result.category.label}." else "Link updated.",
                )
            }
        }
    }

    if (currentId != null) {
        val existing = links.firstOrNull { it.id == currentId }
        val cancel = {
            editorId = null
            onClearStatus()
        }
        when {
            currentId == 0L || existing != null -> LinkEditor(
                heading = if (existing == null) "Add a link" else "Edit link",
                initialUrl = existing?.url.orEmpty(),
                initialTitle = existing?.title.orEmpty(),
                initialNote = existing?.note.orEmpty(),
                initialCategory = existing?.category ?: LinkCategory.INBOX,
                initialFolderId = if (existing == null) folder?.id else existing.folderId,
                initialReminderAt = existing?.reminderAt,
                folders = folders,
                helper = "Save the destination and a little context for later.",
                status = editor,
                onCancel = cancel,
                onSave = { onSave(existing?.id, it) },
                onChange = onClearStatus,
            )

            else -> {
                BackHandler(onBack = cancel)
                Scaffold(
                    topBar = { EditorAppBar("Edit link", busy = false, onCancel = cancel) },
                ) { padding ->
                    Column(Modifier.padding(padding).padding(20.dp)) {
                        when (library) {
                            LibraryState.Loading -> CircularProgressIndicator()
                            LibraryState.Failed -> Text("Your library could not be loaded.")
                            is LibraryState.Ready -> Text("This link is no longer in your library.")
                        }
                    }
                }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painterResource(R.drawable.ic_shareflow),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                        )
                        Text("ShareFlow")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 6.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (folder != null) {
                            TextButton(onClick = closeFolder) { Text("Back to library") }
                        }
                        Text(
                            folder?.name ?: "Your link library",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                onClearStatus()
                                editorId = 0L
                            }) { Text("Add link") }
                            if (folder == null) {
                                OutlinedButton(enabled = ready != null, onClick = { folderEditorId = 0L }) {
                                    Text("New folder")
                                }
                            } else {
                                TextButton(onClick = { folderEditorId = folder.id }) { Text("Rename") }
                                TextButton(onClick = { folderDeleteId = folder.id }) { Text("Delete folder") }
                            }
                        }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it.take(200) },
                    label = { Text(if (folder == null) "Search folders and links" else "Search this folder") },
                    placeholder = { Text(if (folder == null) "Folder name, title, URL or note" else "Title, URL or note") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = if (search.isNotEmpty()) {
                        { TextButton(onClick = { search = "" }) { Text("Clear") } }
                    } else {
                        null
                    },
                )
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter == null,
                        onClick = { filter = null },
                        label = { Text("All") },
                    )
                    LinkCategory.entries.forEach { category ->
                        FilterChip(
                            selected = filter == category,
                            onClick = { filter = category },
                            label = { Text(category.label) },
                        )
                    }
                }
            }
            if (folderMatches.isNotEmpty()) {
                item { Text("Folders", style = MaterialTheme.typography.titleMedium) }
                items(folderMatches, key = { "folder-${it.id}" }) { match ->
                    val count = folderCounts[match.id] ?: 0
                    OutlinedCard(
                        onClick = {
                            search = ""
                            filter = null
                            folderId = match.id
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(match.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Text(if (count == 1) "1 link" else "$count links")
                        }
                    }
                }
            }
            when {
                library == LibraryState.Loading -> item { CircularProgressIndicator() }
                library == LibraryState.Failed -> item {
                    Text("Your library could not be loaded. Close ShareFlow and try again.")
                }
                visible.isEmpty() && search.isNotBlank() && folderMatches.isEmpty() -> item {
                    Text("No matches", style = MaterialTheme.typography.titleMedium)
                    Text("Try another search or category.")
                }
                links.isEmpty() && folder == null && search.isBlank() -> item {
                    Text("No saved links yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "In your browser, tap Share and pick ShareFlow. You can also add a link here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                visible.isEmpty() && search.isBlank() -> item {
                    Text(
                        if (folder != null && filter == null) "This folder is empty." else "No links in this category.",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                visible.isNotEmpty() -> {
                    item {
                        val count = if (visible.size == 1) "1 link" else "${visible.size} links"
                        Text(count, style = MaterialTheme.typography.labelLarge)
                    }
                    items(visible, key = { it.id }) { link ->
                        LinkCard(
                            link = link,
                            folderName = if (folder == null) folderNames[link.folderId] else null,
                            onOpen = {
                                if (!onOpen(link.url)) scope.launch {
                                    snackbar.showSnackbar("No app could open this link.")
                                }
                            },
                            onEdit = {
                                onClearStatus()
                                editorId = link.id
                            },
                            onDelete = { deleteId = link.id },
                        )
                    }
                }
            }
        }
    }

    val pendingDelete = links.firstOrNull { it.id == deleteId }
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Delete link?") },
            text = { Text("Remove “${pendingDelete.title}” from your library?") },
            confirmButton = {
                TextButton(onClick = {
                    deleteId = null
                    scope.launch {
                        val deleted = onDelete(pendingDelete.id)
                        snackbar.showSnackbar(if (deleted) "Link deleted." else "Could not delete link.")
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Keep link") } },
        )
    }

    val editFolder = folders.firstOrNull { it.id == folderEditorId }
    if (folderEditorId == 0L || editFolder != null) {
        key(folderEditorId) {
            FolderNameDialog(
                folder = editFolder,
                onCancel = { folderEditorId = null },
                onSave = { name ->
                    onSaveFolder(editFolder?.id, name).also { if (it) folderEditorId = null }
                },
            )
        }
    }

    val removingFolder = folders.firstOrNull { it.id == folderDeleteId }
    if (removingFolder != null) {
        AlertDialog(
            onDismissRequest = { folderDeleteId = null },
            title = { Text("Delete folder?") },
            text = { Text("Links in “${removingFolder.name}” will move to the main library.") },
            confirmButton = {
                TextButton(onClick = {
                    folderDeleteId = null
                    scope.launch {
                        if (onDeleteFolder(removingFolder.id)) closeFolder()
                        else snackbar.showSnackbar("Could not delete folder.")
                    }
                }) { Text("Delete folder") }
            },
            dismissButton = { TextButton(onClick = { folderDeleteId = null }) { Text("Keep folder") } },
        )
    }
}

@Composable
private fun FolderNameDialog(
    folder: LinkFolder?,
    onCancel: () -> Unit,
    onSave: suspend (String) -> Boolean,
) {
    var name by rememberSaveable { mutableStateOf(folder?.name.orEmpty()) }
    var error by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) onCancel() },
        title = { Text(if (folder == null) "New folder" else "Rename folder") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(MAX_FOLDER_NAME_LENGTH)
                    error = false
                },
                label = { Text("Folder name") },
                singleLine = true,
                enabled = !saving,
                isError = error,
                supportingText = if (error) {
                    { Text("Could not save this name. Try a different folder name.") }
                } else null,
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && !saving, onClick = {
                saving = true
                scope.launch {
                    error = !onSave(name)
                    saving = false
                }
            }) { Text(if (folder == null) "Create" else "Save name") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onCancel) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkCard(
    link: SavedLink,
    folderName: String?,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(100.dp),
            ) {
                Text(
                    link.category.label,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Text(
                link.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                link.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (link.note.isNotEmpty()) {
                Text(
                    link.note,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            folderName?.let { Text("Folder · $it", style = MaterialTheme.typography.labelMedium) }
            link.reminderAt?.let {
                Text("Reminder · ${reminderLabel(it)}", style = MaterialTheme.typography.labelMedium)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onOpen) { Text("Open") }
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
