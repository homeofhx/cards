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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import java.io.File

internal val AppBarHeight = 48.dp

@Composable
internal fun BackTopBar(
    title: String,
    onBack: () -> Unit,
    onEdit: (() -> Unit)? = null,
    editLabel: String = "Edit",
    boldTitle: Boolean = onEdit != null,
) {
    TopAppBar(
        expandedHeight = AppBarHeight,
        title = {
            Text(
                title,
                fontWeight = if (boldTitle) FontWeight.Bold else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        actions = {
            if (onEdit != null) {
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = editLabel) }
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
    )
}

@Composable
internal fun SearchableTopBar(
    title: String,
    searchField: TextFieldState,
    searching: Boolean,
    onSearchingChange: (Boolean) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onSettings: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    if (showAbout) AboutDialog(onBack = { showAbout = false })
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
                searchField.clearText()
            }
        }
    }

    TopAppBar(
        expandedHeight = AppBarHeight,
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
                        state = searchField,
                        placeholder = { Text("Search $title") },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        onKeyboardAction = { focusManager.clearFocus() },
                        modifier = Modifier.fillMaxWidth().height(AppBarHeight).focusRequester(focusRequester),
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
                    MenuItem("Settings", onSettings) { showMenu = false }
                    MenuItem("About", { showAbout = true }) { showMenu = false }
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
internal fun <T> LibraryGrid(
    entries: List<T>,
    id: (T) -> Long,
    imagePath: (T) -> String?,
    imageOnly: Boolean,
    modifier: Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    addMotion: LibraryAddMotion? = null,
    tile: @Composable (T, MutableFloatState?) -> Unit,
) {
    val columns = LocalLibrarySettings.current.density.columns()
    val spacing = 8.dp
    val addedIndex = addMotion?.addedId?.let { added -> entries.indexOfFirst { id(it) == added } } ?: -1
    if (!imageOnly) {
        val state = rememberLazyGridState()
        LaunchedEffect(addedIndex) {
            if (addedIndex < 0) return@LaunchedEffect
            val layout = state.layoutInfo
            val item = layout.visibleItemsInfo.find { it.index == addedIndex }
            if (item == null || item.offset.y < 0 ||
                item.offset.y + item.size.height > layout.viewportEndOffset - layout.afterContentPadding
            ) state.scrollToItem(addedIndex)
        }
        LazyVerticalGrid(
            state = state,
            columns = columns,
            modifier = modifier,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            items(entries, key = id) { entry ->
                Box(Modifier.arrivingTile(id(entry), addMotion)) { tile(entry, null) }
            }
        }
        return
    }

    // Each photo gets width proportional to its aspect ratio, giving the row
    // one height without cropping. Keep unused columns free in the last row.
    BoxWithConstraints(modifier) {
        val pixels = with(LocalDensity.current) { spacing.roundToPx() }
        val count = with(columns) { LocalDensity.current.calculateCrossAxisCellSizes(constraints.maxWidth, pixels).size }
        val cellWidth = (maxWidth + spacing) / count
        val state = rememberLazyListState()
        val addedRow = if (addedIndex >= 0) addedIndex / count else -1
        LaunchedEffect(addedRow) {
            if (addedRow < 0) return@LaunchedEffect
            val layout = state.layoutInfo
            val item = layout.visibleItemsInfo.find { it.index == addedRow }
            if (item == null || item.offset < 0 ||
                item.offset + item.size > layout.viewportEndOffset - layout.afterContentPadding
            ) state.scrollToItem(addedRow)
        }
        LazyColumn(state = state, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(spacing)) {
            items((entries.size + count - 1) / count, key = { id(entries[it * count]) }) { row ->
                val start = row * count
                val end = minOf(start + count, entries.size)
                Row(
                    Modifier.width(cellWidth * (end - start) - spacing).zIndex(if (row == addedRow) 1f else 0f),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    for (index in start until end) {
                        val entry = entries[index]
                        key(id(entry)) {
                            // Save the dimensions for the shared transition back to this row.
                            val ratio = rememberSaveable(imagePath(entry)) { mutableFloatStateOf(0.72f) }
                            Box(Modifier.weight(ratio.floatValue).arrivingTile(id(entry), addMotion)) {
                                tile(entry, ratio)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun libraryTileColors() = if (LocalLibrarySettings.current.rgb == null) {
    CardDefaults.cardColors()
} else {
    CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
}

@Composable
internal fun LibraryItemTile(
    onMenuVisibilityChange: (Boolean) -> Unit,
    name: String,
    imageRatio: MutableFloatState?,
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
    val settings = LocalLibrarySettings.current
    val hideName = imageRatio != null
    if (showMenu) {
        DisposableEffect(Unit) {
            onMenuVisibilityChange(true)
            onDispose { onMenuVisibilityChange(false) }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).semantics {
            if (hideName) contentDescription = name
        },
        colors = libraryTileColors(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Box {
            Column {
                ImageOrPlaceholder(
                    imagePath, placeholder,
                    height = settings.density.imageHeight,
                    imageRatio = imageRatio,
                    modifier = imageModifier,
                )
                if (!hideName) {
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp, end = 48.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomEnd)) {
                IconButton(onClick = { showMenu = true }) {
                    val badge = if (hideName) {
                        Modifier.size(30.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(4.dp)
                    } else Modifier
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = actionDescription,
                        modifier = badge,
                        tint = if (hideName) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    MenuItem("Edit", onEdit) { showMenu = false }
                    MenuItem("Delete", { confirmDelete = true }) { showMenu = false }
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
    contentPadding: PaddingValues,
    key: (T) -> Any,
    name: (T) -> String,
    imagePath: (T) -> String?,
    placeholder: (T) -> String,
    onClick: (T) -> Unit,
    imageModifier: @Composable (T) -> Modifier = { Modifier },
) {
    if (entries.isEmpty()) {
        EmptyState(emptyMessage, Modifier)
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
        contentPadding = contentPadding,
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
internal fun ImageOrPlaceholder(
    imagePath: String?,
    placeholder: String,
    height: Int,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier,
    imageRatio: MutableFloatState? = null,
) {
    val size = if (imageRatio == null) Modifier.height(height.dp) else Modifier.aspectRatio(imageRatio.floatValue)
    val imageModifier = Modifier.fillMaxWidth().then(size).then(modifier)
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
            contentScale = if (imageRatio == null) contentScale else ContentScale.Fit,
            onSuccess = { result ->
                val image = result.result.image
                if (imageRatio != null && image.width > 0 && image.height > 0) {
                    imageRatio.floatValue = image.width.toFloat() / image.height
                }
            },
        )
    }
}
