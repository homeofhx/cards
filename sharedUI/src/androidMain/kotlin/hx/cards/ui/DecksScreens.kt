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
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
internal fun DecksScreen(
    addMotion: LibraryAddMotion,
    decks: List<Deck>,
    onAddDeck: () -> Unit,
    onDeckClick: (Deck) -> Unit,
    onEdit: (Deck) -> Unit,
    onDelete: (Deck) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onSettings: () -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    val settings = LocalLibrarySettings.current
    val searchField = rememberTextFieldState()
    val query = searchField.text.toString()
    var searching by rememberSaveable { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val results = remember(decks, query) {
        decks.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    LaunchedEffect(addMotion.addedId) {
        if (addMotion.addedId != null) {
            searchField.clearText()
            searching = false
        }
    }

    LibraryScaffold(
        itemCount = results.size,
        topBar = {
            SearchableTopBar(
                title = "Decks",
                searchField = searchField,
                searching = searching,
                onSearchingChange = { searching = it },
                onBackup = onBackup,
                onRestore = { confirmRestore = true },
                onSettings = onSettings,
            )
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            LibraryAddButton(addMotion, "Add Deck", onAddDeck)
        },
    ) { listPadding, onMenuVisibilityChange ->
        when {
            query.isNotBlank() -> SearchResults(
                entries = results,
                emptyMessage = "No decks found",
                contentPadding = listPadding,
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

            decks.isEmpty() -> EmptyState("No Decks", Modifier)
            else -> LibraryGrid(
                addMotion = addMotion,
                entries = decks,
                id = Deck::id,
                imagePath = Deck::coverPath,
                imageOnly = settings.hideDeckName,
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                contentPadding = listPadding,
            ) { deck, ratio ->
                LibraryItemTile(
                    onMenuVisibilityChange = onMenuVisibilityChange,
                    name = deck.name,
                    imageRatio = ratio,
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

    RestoreConfirmationDialog(
        visible = confirmRestore,
        onDismiss = { confirmRestore = false },
        onConfirm = {
            confirmRestore = false
            onRestore()
        },
    )
}

@Composable
fun DeckDetailScreen(
    deck: Deck,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onCardClick: (CardModel) -> Unit,
) {
    val settings = LocalLibrarySettings.current
    val coverId = deck.cards.firstOrNull()?.id
    Scaffold(
        modifier = Modifier.systemNavigationBarBackground(),
        topBar = { BackTopBar(deck.name, onBack, onEdit, "Edit Deck") },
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
                text = if (deck.cards.size == 1) "1 card in this deck" else "${deck.cards.size} cards in this deck",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            LibraryGrid(
                entries = deck.cards,
                id = CardModel::id,
                imagePath = CardModel::imagePath,
                imageOnly = settings.hideCardName,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            ) { card, ratio ->
                val coverTransition = if (card.id == coverId) deck.coverImageModifier() else Modifier
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onCardClick(card) }.semantics {
                        if (settings.hideCardName) contentDescription = card.name
                    },
                    colors = libraryTileColors(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column {
                        ImageOrPlaceholder(
                            card.imagePath,
                            "NO PHOTO",
                            height = if (settings.density == GridDensity.Normal) 120 else settings.density.imageHeight,
                            imageRatio = ratio,
                            modifier = coverTransition.cardImageTransition(card.id),
                        )
                        if (!settings.hideCardName) {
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
        modifier = Modifier.systemNavigationBarBackground(),
        topBar = { BackTopBar(if (deckToEdit == null) "Add Deck" else "Edit Deck", onBack) },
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
