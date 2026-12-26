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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hx.cards.model.Card

@Composable
internal fun CardsScreen(
    addMotion: LibraryAddMotion,
    cards: List<Card>,
    onAddCard: () -> Unit,
    onCardClick: (Card) -> Unit,
    onEdit: (Card) -> Unit,
    onDelete: (Card) -> Unit,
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
    val results = remember(cards, query) {
        cards.filter { it.name.contains(query.trim(), ignoreCase = true) }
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
                title = "Cards",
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
            LibraryAddButton(addMotion, "Add Card", onAddCard)
        },
    ) { listPadding, onMenuVisibilityChange ->
        when {
            query.isNotBlank() -> SearchResults(
                entries = results,
                emptyMessage = "No cards found",
                contentPadding = listPadding,
                key = Card::id,
                name = Card::name,
                imagePath = Card::imagePath,
                placeholder = { "NO PHOTO" },
                onClick = {
                    focusManager.clearFocus()
                    onCardClick(it)
                },
                imageModifier = { Modifier.cardImageTransition(it.id) },
            )

            cards.isEmpty() -> EmptyState("No Cards", Modifier)
            else -> LibraryGrid(
                addMotion = addMotion,
                entries = cards,
                id = Card::id,
                imagePath = Card::imagePath,
                imageOnly = settings.hideCardName,
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                contentPadding = listPadding,
            ) { card, ratio ->
                LibraryItemTile(
                    onMenuVisibilityChange = onMenuVisibilityChange,
                    name = card.name,
                    imageRatio = ratio,
                    imagePath = card.imagePath,
                    placeholder = "NO PHOTO",
                    actionDescription = "Card actions",
                    deleteConfirmation = "Do you really want to delete this card? You can't undo this operation!",
                    onClick = { onCardClick(card) },
                    onEdit = { onEdit(card) },
                    onDelete = { onDelete(card) },
                    imageModifier = Modifier.cardImageTransition(card.id),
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
fun CardDetailScreen(card: Card, onBack: () -> Unit, onEdit: () -> Unit, onOpenImage: () -> Unit) {
    Scaffold(
        modifier = Modifier.systemNavigationBarBackground(),
        topBar = { BackTopBar(card.name, onBack, onEdit, "Edit Card") },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()),
        ) {
            val imageAction = if (card.imagePath.isNullOrBlank()) {
                Modifier
            } else {
                Modifier
                    .semantics { contentDescription = "View full-screen image" }
                    .clickable(role = Role.Button, onClick = onOpenImage)
            }
            ImageOrPlaceholder(
                card.imagePath,
                "NO PHOTO",
                300,
                ContentScale.Fit,
                modifier = Modifier.cardImageTransition(card.id).then(imageAction),
            )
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
        modifier = Modifier.systemNavigationBarBackground(),
        topBar = { BackTopBar(if (cardToEdit == null) "Add Card" else "Edit Card", onBack) },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!currentImagePath.isNullOrBlank()) {
                ImageOrPlaceholder(currentImagePath, "NO PHOTO", 200, ContentScale.Fit)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onPickImage(true) }) { Text("Scan Card") }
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
