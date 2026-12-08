package com.notis.choir.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DoNotDisturbOff
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notis.choir.data.Concert
import com.notis.choir.data.Song

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConcertsScreen(
    concerts: List<Concert>,
    concertModeOn: Boolean,
    onToggleConcertMode: () -> Unit,
    onHelp: () -> Unit,
    snackbar: SnackbarHostState,
    onOpen: (Concert) -> Unit,
    onCreate: (String) -> Unit,
    onRename: (Concert, String) -> Unit,
    onDelete: (Concert) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Concert?>(null) }
    var deleting by remember { mutableStateOf<Concert?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Concerts") },
                actions = {
                    ConcertModeChip(concertModeOn, onToggleConcertMode)
                    HelpButton(onHelp)
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("New concert") },
            )
        },
    ) { padding ->
        if (concerts.isEmpty()) {
            EmptyState(
                Modifier.padding(padding),
                title = "No concerts yet",
                body = "Create a folder for each concert, then add its sheet music.",
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(280.dp),
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(concerts, key = { it.dir.path }) { concert ->
                    ConcertCard(
                        concert,
                        onClick = { onOpen(concert) },
                        onRename = { renaming = concert },
                        onDelete = { deleting = concert },
                    )
                }
            }
        }
    }

    if (creating) {
        NameDialog("New concert", "", "Create", onDismiss = { creating = false }) {
            creating = false
            onCreate(it)
        }
    }
    renaming?.let { concert ->
        NameDialog("Rename concert", concert.name, "Rename", onDismiss = { renaming = null }) {
            renaming = null
            onRename(concert, it)
        }
    }
    deleting?.let { concert ->
        ConfirmDialog(
            title = "Delete ${concert.name}?",
            body = "This removes all ${concert.songCount} songs in it and your notes on them.",
            confirm = "Delete",
            onDismiss = { deleting = null },
        ) {
            deleting = null
            onDelete(concert)
        }
    }
}

@Composable
private fun ConcertCard(concert: Concert, onClick: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 20.dp, top = 20.dp, bottom = 20.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Folder, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(concert.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(songCountLabel(concert.songCount), style = MaterialTheme.typography.bodyMedium)
            }
            ItemMenu(onRename, onDelete)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongsScreen(
    concert: Concert,
    songs: List<Song>,
    importing: Boolean,
    concertModeOn: Boolean,
    onToggleConcertMode: () -> Unit,
    onHelp: () -> Unit,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
    onImportFiles: () -> Unit,
    onScan: () -> Unit,
    onMove: (Song, Int) -> Unit,
    onRename: (Song, String) -> Unit,
    onDelete: (Song) -> Unit,
) {
    var renaming by remember { mutableStateOf<Song?>(null) }
    var deleting by remember { mutableStateOf<Song?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(concert.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    ConcertModeChip(concertModeOn, onToggleConcertMode)
                    TextButton(onClick = onScan) {
                        Icon(Icons.Default.CameraAlt, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Scan")
                    }
                    TextButton(onClick = onImportFiles) {
                        Icon(Icons.Default.FolderOpen, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add files")
                    }
                    HelpButton(onHelp)
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (songs.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { onOpen(0) },
                    icon = { Icon(Icons.Default.MusicNote, null) },
                    text = { Text("Open sheets") },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (importing) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (songs.isEmpty()) {
                EmptyState(
                    Modifier.weight(1f),
                    title = "No songs in this concert",
                    body = "Add PDFs or photos from Google Drive or the tablet, or scan paper sheets with the camera. " +
                        "You can also share files here from WhatsApp, Gmail, or Drive with Share → Notis Koristam.",
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Button(onClick = onImportFiles) { Text("Add files") }
                        FilledTonalButton(onClick = onScan) { Text("Scan with camera") }
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(songs, key = { _, s -> s.file.path }) { index, song ->
                        ListItem(
                            modifier = Modifier.clickable { onOpen(index) },
                            leadingContent = {
                                Text("${index + 1}.", style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(40.dp))
                            },
                            headlineContent = { Text(song.name, style = MaterialTheme.typography.titleLarge) },
                            trailingContent = {
                                Row {
                                    IconButton(onClick = { onMove(song, -1) }, enabled = index > 0) {
                                        Icon(Icons.Default.KeyboardArrowUp, "Move up")
                                    }
                                    IconButton(onClick = { onMove(song, 1) }, enabled = index < songs.lastIndex) {
                                        Icon(Icons.Default.KeyboardArrowDown, "Move down")
                                    }
                                    ItemMenu(onRename = { renaming = song }, onDelete = { deleting = song })
                                }
                            },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    renaming?.let { song ->
        NameDialog("Rename song", song.name, "Rename", onDismiss = { renaming = null }) {
            renaming = null
            onRename(song, it)
        }
    }
    deleting?.let { song ->
        ConfirmDialog(
            title = "Delete ${song.name}?",
            body = "This removes the sheet music and your notes on it from this concert.",
            confirm = "Delete",
            onDismiss = { deleting = null },
        ) {
            deleting = null
            onDelete(song)
        }
    }
}

/** Asks which concert gets the files shared from another app. */
@Composable
fun ShareTargetDialog(fileCount: Int, concerts: List<Concert>, onPick: (Concert?) -> Unit, onCreate: (String) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        NameDialog("New concert", "", "Create", onDismiss = { creating = false }) {
            creating = false
            onCreate(it)
        }
        return
    }
    AlertDialog(
        onDismissRequest = { onPick(null) },
        title = { Text(if (fileCount == 1) "Add sheet music to…" else "Add $fileCount files to…") },
        text = {
            LazyColumn {
                itemsIndexed(concerts) { _, concert ->
                    ListItem(
                        modifier = Modifier.clickable { onPick(concert) },
                        leadingContent = { Icon(Icons.Default.Folder, null) },
                        headlineContent = { Text(concert.name) },
                        supportingContent = { Text(songCountLabel(concert.songCount)) },
                    )
                }
                item {
                    ListItem(
                        modifier = Modifier.clickable { creating = true },
                        leadingContent = { Icon(Icons.Default.Add, null) },
                        headlineContent = { Text("New concert") },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { onPick(null) }) { Text("Cancel") } },
    )
}

@Composable
private fun HelpButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(Icons.AutoMirrored.Filled.HelpOutline, "Help / Palīdzība") }
}

/** Shows whether concert mode silences the tablet, and switches it. */
@Composable
fun ConcertModeChip(on: Boolean, onToggle: () -> Unit) {
    FilterChip(
        selected = on,
        onClick = onToggle,
        label = { Text(if (on) "Concert mode on" else "Concert mode") },
        leadingIcon = {
            Icon(
                if (on) Icons.Default.DoNotDisturbOn else Icons.Default.DoNotDisturbOff,
                null,
                Modifier.size(FilterChipDefaults.IconSize),
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Color(0xFFD32F2F),
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White,
        ),
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

/** Explains why Android Settings is about to open when concert mode is first turned on. */
@Composable
fun ConcertModeAccessDialog(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Allow concert mode") },
        text = {
            Text(
                "Concert mode turns on Do Not Disturb so calls, messages, notifications and alarms stay silent. " +
                    "Android asks you once to allow this: in the list that opens, turn on Notis Koristam, then come back."
            )
        },
        confirmButton = { TextButton(onClick = onOpenSettings) { Text("Open settings") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ItemMenu(onRename: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, "More") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Rename") }, onClick = { open = false; onRename() })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { open = false; onDelete() })
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier, title: String, body: String, actions: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxSize().padding(48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        actions()
    }
}

@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    val submit = { if (text.isNotBlank()) onConfirm(text.trim()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Name") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.focusRequester(focus),
            )
            androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(onClick = submit, enabled = text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun songCountLabel(n: Int) = if (n == 1) "1 song" else "$n songs"
