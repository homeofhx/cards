package hx.cards.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import hx.cards.model.Card

@Composable
fun CardsScreen(
    cards: List<Card>,
    onAddCard: () -> Unit,
    onCardClick: (Card) -> Unit,
    onEdit: (Card) -> Unit,
    onDelete: (Card) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onAbout: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    val results = remember(cards, query) {
        cards.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            SearchableTopBar(
                title = "Cards",
                query = query,
                searching = searching,
                onQueryChange = { query = it },
                onSearchingChange = { enabled ->
                    searching = enabled
                    if (!enabled) query = ""
                },
                onBackup = onBackup,
                onRestore = { confirmRestore = true },
                onAbout = onAbout,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddCard) {
                Icon(Icons.Default.Add, contentDescription = "Add Card")
            }
        },
    ) { padding ->
        when {
            query.isNotBlank() -> SearchResults(
                entries = results,
                emptyMessage = "No cards found",
                modifier = Modifier.padding(padding),
                key = Card::id,
                name = Card::name,
                imagePath = Card::imagePath,
                placeholder = { "NO PHOTO" },
                onClick = onCardClick,
            )

            cards.isEmpty() -> EmptyState("No Cards", Modifier.padding(padding))
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                modifier = Modifier.fillMaxSize().padding(padding).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(cards, key = Card::id) { card ->
                    LibraryItemTile(
                        name = card.name,
                        imagePath = card.imagePath,
                        placeholder = "NO PHOTO",
                        actionDescription = "Card actions",
                        onClick = { onCardClick(card) },
                        onEdit = { onEdit(card) },
                        onDelete = { onDelete(card) },
                    )
                }
            }
        }
    }

    RestoreConfirmationDialog(
        visible = confirmRestore,
        onDismiss = { confirmRestore = false },
        onConfirm = {
            confirmRestore = false
            onRestore()
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailScreen(card: Card, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(card.name) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()),
        ) {
            ImageOrPlaceholder(card.imagePath, "NO PHOTO", 300, ContentScale.Fit)
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "About this card",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                Text(card.note.ifBlank { "No description" }, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCardScreen(
    cardToEdit: Card?,
    pickedImagePath: String?,
    onPickImage: (Boolean) -> Unit,
    onBack: () -> Unit,
    onSave: (Card) -> Unit,
) {
    var name by remember(cardToEdit?.id) { mutableStateOf(cardToEdit?.name.orEmpty()) }
    var note by remember(cardToEdit?.id) { mutableStateOf(cardToEdit?.note.orEmpty()) }
    var currentImagePath by remember(cardToEdit?.id) { mutableStateOf(cardToEdit?.imagePath) }

    LaunchedEffect(pickedImagePath) {
        if (pickedImagePath != null) currentImagePath = pickedImagePath
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (cardToEdit == null) "Add Card" else "Edit Card") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ImageOrPlaceholder(currentImagePath, "NO PHOTO", 200, ContentScale.Fit)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onPickImage(true) }) { Text("Take Picture") }
                Button(onClick = { onPickImage(false) }) { Text("Open Gallery") }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Card Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Card Description") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )
            Button(
                onClick = {
                    onSave(
                        Card(
                            id = cardToEdit?.id ?: 0,
                            name = name.trim(),
                            note = note.trim(),
                            imagePath = currentImagePath,
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = name.isNotBlank(),
            ) {
                Text(if (cardToEdit == null) "Save Card" else "Update Card")
            }
        }
    }
}
