package hx.cards.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import hx.cards.model.Card as CardModel
import hx.cards.model.Deck

private val Deck.coverPath: String?
    get() = cards.firstOrNull()?.imagePath

@Composable
private fun Deck.coverImageModifier(): Modifier =
    if (coverPath.isNullOrBlank()) Modifier else Modifier.deckCoverTransition(id)

@Composable
fun DecksScreen(
    decks: List<Deck>,
    onAddDeck: () -> Unit,
    onDeckClick: (Deck) -> Unit,
    onEdit: (Deck) -> Unit,
    onDelete: (Deck) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onAbout: () -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val results = remember(decks, query) {
        decks.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            SearchableTopBar(
                title = "Decks",
                query = query,
                searching = searching,
                onQueryChange = { query = it },
                onSearchingChange = { searching = it },
                onBackup = onBackup,
                onRestore = { confirmRestore = true },
                onAbout = onAbout,
            )
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            FloatingActionButton(onClick = onAddDeck) {
                Icon(Icons.Default.Add, contentDescription = "Add Deck")
            }
        },
    ) { padding ->
        when {
            query.isNotBlank() -> SearchResults(
                entries = results,
                emptyMessage = "No decks found",
                modifier = Modifier.padding(padding),
                key = Deck::id,
                name = Deck::name,
                imagePath = Deck::coverPath,
                placeholder = { if (it.cards.isEmpty()) "NO CARDS" else "NO PHOTO" },
                onClick = {
                    focusManager.clearFocus()
                    onDeckClick(it)
                },
                imageModifier = { it.coverImageModifier() },
            )

            decks.isEmpty() -> EmptyState("No Decks", Modifier.padding(padding))
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                modifier = Modifier.fillMaxSize().padding(padding).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(decks, key = Deck::id) { deck ->
                    LibraryItemTile(
                        name = deck.name,
                        imagePath = deck.coverPath,
                        placeholder = if (deck.cards.isEmpty()) "NO CARDS" else "NO PHOTO",
                        actionDescription = "Deck actions",
                        deleteConfirmation = "Do you really want to delete this deck? You can't undo this operation!",
                        onClick = { onDeckClick(deck) },
                        onEdit = { onEdit(deck) },
                        onDelete = { onDelete(deck) },
                        imageModifier = deck.coverImageModifier(),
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
fun DeckDetailScreen(
    deck: Deck,
    onBack: () -> Unit,
    onCardClick: (CardModel) -> Unit,
) {
    val coverId = deck.cards.firstOrNull()?.id
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(deck.name) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (deck.description.isNotBlank()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "About this deck",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(deck.description, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Text(
                text = if (deck.cards.isEmpty()) "No cards in this deck" else "Cards in this deck",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(120.dp),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(deck.cards, key = CardModel::id) { card ->
                    val coverTransition = if (card.id == coverId) deck.coverImageModifier() else Modifier
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onCardClick(card) },
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    ) {
                        Column {
                            ImageOrPlaceholder(
                                card.imagePath,
                                "NO PHOTO",
                                120,
                                modifier = coverTransition.cardImageTransition(card.id),
                            )
                            Text(
                                text = card.name,
                                modifier = Modifier.padding(8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDeckScreen(
    deckToEdit: Deck?,
    allCards: List<CardModel>,
    onBack: () -> Unit,
    onSave: (Deck) -> Unit,
) {
    var name by remember(deckToEdit?.id) { mutableStateOf(deckToEdit?.name.orEmpty()) }
    var description by remember(deckToEdit?.id) { mutableStateOf(deckToEdit?.description.orEmpty()) }
    val selectedIds = remember(deckToEdit?.id) {
        mutableStateListOf<Long>().apply {
            addAll(deckToEdit?.cards?.map(CardModel::id).orEmpty())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (deckToEdit == null) "Add Deck" else "Edit Deck") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Deck Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Deck Description") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )
            Text("Select Cards", style = MaterialTheme.typography.titleMedium)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(100.dp),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(allCards, key = CardModel::id) { card ->
                    val selected = card.id in selectedIds
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ),
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (selected) selectedIds.remove(card.id) else selectedIds.add(card.id)
                        },
                    ) {
                        Column {
                            ImageOrPlaceholder(card.imagePath, "NO PHOTO", 80)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = card.name,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (selected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Selected",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Button(
                onClick = {
                    onSave(
                        Deck(
                            id = deckToEdit?.id ?: 0,
                            name = name.trim(),
                            description = description.trim(),
                            cards = selectedIds.mapNotNull { id -> allCards.find { it.id == id } },
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = name.isNotBlank(),
            ) {
                Text(if (deckToEdit == null) "Save Deck" else "Update Deck")
            }
        }
    }
}
