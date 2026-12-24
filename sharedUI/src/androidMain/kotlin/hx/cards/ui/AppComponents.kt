package hx.cards.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchableTopBar(
    title: String,
    query: String,
    searching: Boolean,
    onQueryChange: (String) -> Unit,
    onSearchingChange: (Boolean) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onAbout: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    var focusOnOpen by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val field = remember { MutableTransitionState(searching) }
    field.targetState = searching

    fun closeSearch() {
        focusOnOpen = false
        keyboard?.hide()
        focusManager.clearFocus()
        onSearchingChange(false)
    }

    BackHandler(enabled = searching, onBack = ::closeSearch)
    LaunchedEffect(searching, field.isIdle) {
        if (field.isIdle) {
            if (searching && focusOnOpen) {
                focusOnOpen = false
                focusRequester.requestFocus()
                keyboard?.show()
            } else if (!searching) {
                onQueryChange("")
            }
        }
    }

    TopAppBar(
        title = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                AnimatedVisibility(
                    visible = !searching,
                    enter = fadeIn(tween(100, delayMillis = 130)),
                    exit = fadeOut(tween(100)),
                ) {
                    Text(title, fontWeight = FontWeight.Bold)
                }
                AnimatedVisibility(
                    visibleState = field,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    enter = expandHorizontally(tween(240), expandFrom = Alignment.End) +
                        fadeIn(tween(120, delayMillis = 55)),
                    exit = shrinkHorizontally(tween(240), shrinkTowards = Alignment.End) +
                        fadeOut(tween(120, delayMillis = 35)),
                ) {
                    TextField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = { Text("Search $title") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = {
                if (searching) {
                    closeSearch()
                } else {
                    focusOnOpen = true
                    onSearchingChange(true)
                }
            }) {
                Icon(
                    imageVector = if (searching) Icons.Default.Close else Icons.Default.Search,
                    contentDescription = if (searching) "Close search" else "Search $title",
                )
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    MenuItem("Backup", onBackup) { showMenu = false }
                    MenuItem("Restore", onRestore) { showMenu = false }
                    MenuItem("About", onAbout) { showMenu = false }
                }
            }
        },
    )
}

@Composable
private fun MenuItem(label: String, action: () -> Unit, dismiss: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, fontWeight = FontWeight.Normal) },
        onClick = {
            dismiss()
            action()
        },
    )
}

@Composable
internal fun LibraryItemTile(
    name: String,
    imagePath: String?,
    placeholder: String,
    actionDescription: String,
    deleteConfirmation: String,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    imageModifier: Modifier = Modifier,
) {
    var showMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column {
            ImageOrPlaceholder(imagePath, placeholder, 150, modifier = imageModifier)
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = actionDescription)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        MenuItem("Edit", onEdit) { showMenu = false }
                        MenuItem("Delete", { confirmDelete = true }) { showMenu = false }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(deleteConfirmation, fontWeight = FontWeight.Normal) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete", fontWeight = FontWeight.Normal) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", fontWeight = FontWeight.Normal)
                }
            },
        )
    }
}

@Composable
internal fun <T> SearchResults(
    entries: List<T>,
    emptyMessage: String,
    modifier: Modifier,
    key: (T) -> Any,
    name: (T) -> String,
    imagePath: (T) -> String?,
    placeholder: (T) -> String,
    onClick: (T) -> Unit,
    imageModifier: @Composable (T) -> Modifier = { Modifier },
) {
    if (entries.isEmpty()) {
        EmptyState(emptyMessage, modifier)
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(entries, key = key) { entry ->
            SearchResultRow(
                name = name(entry),
                imagePath = imagePath(entry),
                placeholder = placeholder(entry),
                onClick = { onClick(entry) },
                imageModifier = imageModifier(entry),
            )
        }
    }
}

@Composable
private fun SearchResultRow(
    name: String,
    imagePath: String?,
    placeholder: String,
    onClick: () -> Unit,
    imageModifier: Modifier,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchThumbnail(imagePath, placeholder, imageModifier)
            Text(
                text = name,
                modifier = Modifier.weight(1f).padding(16.dp),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SearchThumbnail(imagePath: String?, placeholder: String, imageModifier: Modifier) {
    val modifier = Modifier.size(76.dp).then(imageModifier).clip(RoundedCornerShape(8.dp))
    if (imagePath.isNullOrBlank()) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(placeholder, style = MaterialTheme.typography.labelSmall)
        }
    } else {
        AsyncImage(
            model = File(imagePath),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
internal fun RestoreConfirmationDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (!visible) return

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore backup?") },
        text = { Text("This replaces all current cards, decks, and their images with the selected backup.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Choose Backup") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun EmptyState(message: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(message)
    }
}

@Composable
internal fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
    }
}

@Composable
internal fun ImageOrPlaceholder(
    imagePath: String?,
    placeholder: String,
    height: Int,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier,
) {
    val imageModifier = Modifier.fillMaxWidth().height(height.dp).then(modifier)
    if (imagePath.isNullOrBlank()) {
        Box(
            modifier = imageModifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(placeholder, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        AsyncImage(
            model = File(imagePath),
            contentDescription = null,
            modifier = imageModifier.clip(RoundedCornerShape(2.dp)),
            contentScale = contentScale,
        )
    }
}
