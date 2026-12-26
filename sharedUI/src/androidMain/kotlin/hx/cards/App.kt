package hx.cards

import android.content.Context
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.DefaultNavTransitions
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import hx.cards.data.CardsRepository
import hx.cards.model.Card
import hx.cards.model.Deck
import hx.cards.ui.AddCardScreen
import hx.cards.ui.AddDeckScreen
import hx.cards.ui.AddEditorIris
import hx.cards.ui.AppBarHeight
import hx.cards.ui.CardDetailScreen
import hx.cards.ui.CardImageViewer
import hx.cards.ui.CardsScreen
import hx.cards.ui.CardsTheme
import hx.cards.ui.CardsViewModel
import hx.cards.ui.DeckDetailScreen
import hx.cards.ui.DecksScreen
import hx.cards.ui.DecksViewModel
import hx.cards.ui.LibraryAddMotion
import hx.cards.ui.LibraryImageTransitions
import hx.cards.ui.LibrarySettings
import hx.cards.ui.SettingsScreen

private object Routes {
    const val Cards = "cards"
    const val Decks = "decks"
    const val CardId = "cardId"
    const val DeckId = "deckId"
    const val CardDetail = "card_detail/{cardId}"
    const val CardImage = "card_image/{cardId}"
    const val AddCard = "add_card"
    const val DeckDetail = "deck_detail/{deckId}"
    const val AddDeck = "add_deck"
    const val Settings = "settings"

    fun cardDetail(id: Long) = "card_detail/$id"
    fun cardImage(id: Long) = "card_image/$id"
    fun deckDetail(id: Long) = "deck_detail/$id"
}

@Composable
fun App(
    repository: CardsRepository,
    pickedImagePath: String?,
    onPickImage: (isCamera: Boolean) -> Unit,
    onClearPickedImage: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    overlay: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var settings by remember(preferences) { mutableStateOf(LibrarySettings.load(preferences)) }
    CardsTheme(settings) {
        val navController = rememberNavController()
        val cardsViewModel = viewModel { CardsViewModel(repository) }
        val decksViewModel = viewModel { DecksViewModel(repository) }
        val cards by cardsViewModel.cards.collectAsStateWithLifecycle()
        val decks by decksViewModel.decks.collectAsStateWithLifecycle()
        var selectedCard by remember { mutableStateOf<Card?>(null) }
        var selectedDeck by remember { mutableStateOf<Deck?>(null) }

        val cardAdd = remember { LibraryAddMotion() }
        val deckAdd = remember { LibraryAddMotion() }
        fun addMotion(route: String?) = when (route) {
            Routes.AddCard if selectedCard == null -> cardAdd
            Routes.AddDeck if selectedDeck == null -> deckAdd
            else -> null
        }

        val editCard: (Card) -> Unit = {
            selectedCard = it
            onClearPickedImage()
            navController.navigate(Routes.AddCard)
        }
        val editDeck: (Deck) -> Unit = {
            selectedDeck = it
            navController.navigate(Routes.AddDeck)
        }

        val cardArgument = navArgument(Routes.CardId) { type = NavType.LongType }
        val deckArgument = navArgument(Routes.DeckId) { type = NavType.LongType }
        val openCard: (Card) -> Unit = { card ->
            navController.navigate(Routes.cardDetail(card.id)) { launchSingleTop = true }
        }

        SharedTransitionLayout(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val shared = this
            val artworkPopEnter = fadeIn(tween(180, delayMillis = 75))
            val artworkPopExit = fadeOut(tween(155))
            NavHost(
                navController = navController,
                startDestination = Routes.Cards,
                enterTransition = {
                    if (addMotion(targetState.destination.route) != null) EnterTransition.None
                    else if (targetState.destination.route.hasArtworkTransition()) fadeIn(tween(150, delayMillis = 145))
                    else DefaultNavTransitions.enterTransition(this)
                },
                exitTransition = {
                    if (addMotion(targetState.destination.route) != null) ExitTransition.KeepUntilTransitionsFinished
                    else if (targetState.destination.route.hasArtworkTransition()) fadeOut(tween(185))
                    else DefaultNavTransitions.exitTransition(this)
                },
                popEnterTransition = {
                    val add = addMotion(initialState.destination.route)
                    if (add != null && add.addedId == null) EnterTransition.None
                    else if (add != null) fadeIn(tween(110, delayMillis = 75))
                    else if (initialState.destination.route.hasArtworkTransition()) artworkPopEnter
                    else DefaultNavTransitions.enterTransition(this)
                },
                popExitTransition = {
                    val add = addMotion(initialState.destination.route)
                    if (add != null && add.addedId == null) ExitTransition.KeepUntilTransitionsFinished
                    else if (add != null) fadeOut(tween(160))
                    else if (initialState.destination.route.hasArtworkTransition()) artworkPopExit
                    else DefaultNavTransitions.exitTransition(this)
                },
                predictivePopEnterTransition = { edge ->
                    if (addMotion(initialState.destination.route) != null) EnterTransition.None
                    else if (initialState.destination.route.hasArtworkTransition()) artworkPopEnter
                    else DefaultNavTransitions.predictivePopEnterTransition(this, edge)
                },
                predictivePopExitTransition = { edge ->
                    if (addMotion(initialState.destination.route) != null) ExitTransition.KeepUntilTransitionsFinished
                    else if (initialState.destination.route.hasArtworkTransition()) artworkPopExit
                    else DefaultNavTransitions.predictivePopExitTransition(this, edge)
                },
            ) {
                composable(Routes.Cards) {
                    LibraryImageTransitions(shared, this) {
                        CardsScreen(
                            cards = cards,
                            addMotion = cardAdd,
                            onAddCard = {
                                selectedCard = null
                                onClearPickedImage()
                                navController.navigate(Routes.AddCard)
                            },
                            onCardClick = { card ->
                                if (settings.fullscreenFirst && !card.imagePath.isNullOrBlank()) {
                                    navController.navigate(Routes.cardImage(card.id)) { launchSingleTop = true }
                                } else {
                                    openCard(card)
                                }
                            },
                            onEdit = editCard,
                            onDelete = cardsViewModel::delete,
                            onBackup = onBackup,
                            onRestore = onRestore,
                            onSettings = { navController.navigate(Routes.Settings) },
                            bottomBar = { LibraryNavigation(Routes.Cards, navController::navigateRoot) },
                        )
                    }
                }
                composable(Routes.Decks) {
                    LibraryImageTransitions(shared, this) {
                        DecksScreen(
                            decks = decks,
                            addMotion = deckAdd,
                            onAddDeck = {
                                selectedDeck = null
                                navController.navigate(Routes.AddDeck)
                            },
                            onDeckClick = {
                                navController.navigate(Routes.deckDetail(it.id)) { launchSingleTop = true }
                            },
                            onEdit = editDeck,
                            onDelete = decksViewModel::delete,
                            onBackup = onBackup,
                            onRestore = onRestore,
                            onSettings = { navController.navigate(Routes.Settings) },
                            bottomBar = { LibraryNavigation(Routes.Decks, navController::navigateRoot) },
                        )
                    }
                }
                composable(Routes.CardDetail, arguments = listOf(cardArgument)) { entry ->
                    val card = cards.find { it.id == entry.arguments?.getLong(Routes.CardId) }
                    if (card != null) {
                        LibraryImageTransitions(shared, this) {
                            CardDetailScreen(
                                card = card,
                                onEdit = { editCard(card) },
                                onBack = navController::popBackStack,
                                onOpenImage = {
                                    navController.navigate(Routes.cardImage(card.id)) { launchSingleTop = true }
                                },
                            )
                        }
                    }
                }
                composable(Routes.CardImage, arguments = listOf(cardArgument)) { entry ->
                    val card = cards.find { it.id == entry.arguments?.getLong(Routes.CardId) }
                    val path = card?.imagePath
                    if (card != null && !path.isNullOrBlank()) {
                        LibraryImageTransitions(shared, this) {
                            val fromCards = remember(entry) {
                                navController.previousBackStackEntry?.destination?.route == Routes.Cards
                            }
                            val showDetails: () -> Unit = {
                                navController.navigate(Routes.cardDetail(card.id)) {
                                    popUpTo(Routes.CardImage) { inclusive = true }
                                }
                            }
                            CardImageViewer(
                                card.id, card.name, path,
                                onClose = navController::popBackStack,
                                onShowDetails = showDetails.takeIf { fromCards },
                            )
                        }
                    }
                }
                composable(Routes.AddCard) {
                    AddEditorIris(addMotion(Routes.AddCard)) {
                        AddCardScreen(
                            cardToEdit = selectedCard,
                            pickedImagePath = pickedImagePath,
                            onPickImage = onPickImage,
                            onBack = navController::popBackStack,
                            onSave = { card ->
                                cardsViewModel.save(card) { savedId ->
                                    if (card.id == 0L) cardAdd.addedId = savedId
                                    onClearPickedImage()
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                }
                composable(Routes.DeckDetail, arguments = listOf(deckArgument)) { entry ->
                    val deck = decks.find { it.id == entry.arguments?.getLong(Routes.DeckId) }
                    if (deck != null) {
                        LibraryImageTransitions(shared, this) {
                            DeckDetailScreen(
                                deck = deck,
                                onEdit = { editDeck(deck) },
                                onBack = navController::popBackStack,
                                onCardClick = { card ->
                                    if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) openCard(card)
                                },
                            )
                        }
                    }
                }
                composable(Routes.AddDeck) {
                    AddEditorIris(addMotion(Routes.AddDeck)) {
                        AddDeckScreen(
                            deckToEdit = selectedDeck,
                            allCards = cards,
                            onBack = navController::popBackStack,
                            onSave = { deck ->
                                decksViewModel.save(deck) { savedId ->
                                    if (deck.id == 0L) deckAdd.addedId = savedId
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                }
                composable(Routes.Settings) {
                    SettingsScreen(onBack = navController::popBackStack) { updated ->
                        settings = updated
                        updated.save(preferences)
                    }
                }
            }
        }
        overlay()
    }
}

private fun String?.hasArtworkTransition() =
    this == Routes.CardDetail || this == Routes.CardImage || this == Routes.DeckDetail

@Composable
private fun LibraryNavigation(route: String, onNavigate: (String) -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(ShortNavigationBarDefaults.windowInsets)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val extraWidth = 80.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
        ShortNavigationBar(
            modifier = Modifier.widthIn(max = 240.dp + extraWidth).height(AppBarHeight)
                .shadow(6.dp, CircleShape),
            windowInsets = WindowInsets(),
        ) {
            ShortNavigationBarItem(
                selected = route == Routes.Cards,
                iconPosition = NavigationItemIconPosition.Start,
                onClick = { onNavigate(Routes.Cards) },
                icon = { Icon(Icons.Default.Style, contentDescription = "Cards") },
                label = { Text("Cards") },
            )
            ShortNavigationBarItem(
                selected = route == Routes.Decks,
                iconPosition = NavigationItemIconPosition.Start,
                onClick = { onNavigate(Routes.Decks) },
                icon = { Icon(Icons.Default.Layers, contentDescription = "Decks") },
                label = { Text("Decks") },
            )
        }
    }
}

private fun androidx.navigation.NavHostController.navigateRoot(route: String) {
    navigate(route) {
        popUpTo(Routes.Cards) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
