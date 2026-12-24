package hx.cards

import android.os.Build
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import hx.cards.ui.AboutScreen
import hx.cards.ui.CardDetailScreen
import hx.cards.ui.CardImageViewer
import hx.cards.ui.CardsScreen
import hx.cards.ui.CardsViewModel
import hx.cards.ui.DeckDetailScreen
import hx.cards.ui.DecksScreen
import hx.cards.ui.DecksViewModel
import hx.cards.ui.LibraryImageTransitions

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
    const val About = "about"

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
) {
    CardsTheme {
        val navController = rememberNavController()
        val cardsViewModel = viewModel { CardsViewModel(repository) }
        val decksViewModel = viewModel { DecksViewModel(repository) }
        val cards by cardsViewModel.cards.collectAsStateWithLifecycle()
        val decks by decksViewModel.decks.collectAsStateWithLifecycle()
        var selectedCard by remember { mutableStateOf<Card?>(null) }
        var selectedDeck by remember { mutableStateOf<Deck?>(null) }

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
                    if (targetState.destination.route.hasArtworkTransition()) fadeIn(tween(150, delayMillis = 145))
                    else DefaultNavTransitions.enterTransition(this)
                },
                exitTransition = {
                    if (targetState.destination.route.hasArtworkTransition()) fadeOut(tween(185))
                    else DefaultNavTransitions.exitTransition(this)
                },
                popEnterTransition = {
                    if (initialState.destination.route.hasArtworkTransition()) artworkPopEnter
                    else DefaultNavTransitions.enterTransition(this)
                },
                popExitTransition = {
                    if (initialState.destination.route.hasArtworkTransition()) artworkPopExit
                    else DefaultNavTransitions.exitTransition(this)
                },
                predictivePopEnterTransition = { edge ->
                    if (initialState.destination.route.hasArtworkTransition()) artworkPopEnter
                    else DefaultNavTransitions.predictivePopEnterTransition(this, edge)
                },
                predictivePopExitTransition = { edge ->
                    if (initialState.destination.route.hasArtworkTransition()) artworkPopExit
                    else DefaultNavTransitions.predictivePopExitTransition(this, edge)
                },
            ) {
                composable(Routes.Cards) {
                    LibraryImageTransitions(shared, this) {
                        CardsScreen(
                            cards = cards,
                            onAddCard = {
                                selectedCard = null
                                onClearPickedImage()
                                navController.navigate(Routes.AddCard)
                            },
                            onCardClick = openCard,
                            onEdit = {
                                selectedCard = it
                                onClearPickedImage()
                                navController.navigate(Routes.AddCard)
                            },
                            onDelete = cardsViewModel::delete,
                            onBackup = onBackup,
                            onRestore = onRestore,
                            onAbout = { navController.navigate(Routes.About) },
                            bottomBar = { LibraryNavigation(Routes.Cards, navController::navigateRoot) },
                        )
                    }
                }
                composable(Routes.Decks) {
                    LibraryImageTransitions(shared, this) {
                        DecksScreen(
                            decks = decks,
                            onAddDeck = {
                                selectedDeck = null
                                navController.navigate(Routes.AddDeck)
                            },
                            onDeckClick = {
                                navController.navigate(Routes.deckDetail(it.id)) { launchSingleTop = true }
                            },
                            onEdit = {
                                selectedDeck = it
                                navController.navigate(Routes.AddDeck)
                            },
                            onDelete = decksViewModel::delete,
                            onBackup = onBackup,
                            onRestore = onRestore,
                            onAbout = { navController.navigate(Routes.About) },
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
                            CardImageViewer(card.id, card.name, path, onClose = navController::popBackStack)
                        }
                    }
                }
                composable(Routes.AddCard) {
                    AddCardScreen(
                        cardToEdit = selectedCard,
                        pickedImagePath = pickedImagePath,
                        onPickImage = onPickImage,
                        onBack = navController::popBackStack,
                        onSave = { card ->
                            cardsViewModel.save(card) {
                                onClearPickedImage()
                                navController.popBackStack()
                            }
                        },
                    )
                }
                composable(Routes.DeckDetail, arguments = listOf(deckArgument)) { entry ->
                    val deck = decks.find { it.id == entry.arguments?.getLong(Routes.DeckId) }
                    if (deck != null) {
                        LibraryImageTransitions(shared, this) {
                            DeckDetailScreen(
                                deck = deck,
                                onBack = navController::popBackStack,
                                onCardClick = { card ->
                                    if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) openCard(card)
                                },
                            )
                        }
                    }
                }
                composable(Routes.AddDeck) {
                    AddDeckScreen(
                        deckToEdit = selectedDeck,
                        allCards = cards,
                        onBack = navController::popBackStack,
                        onSave = { deck ->
                            decksViewModel.save(deck) { navController.popBackStack() }
                        },
                    )
                }
                composable(Routes.About) {
                    AboutScreen(onBack = navController::popBackStack)
                }
            }
        }
    }
}

private fun String?.hasArtworkTransition() =
    this == Routes.CardDetail || this == Routes.CardImage || this == Routes.DeckDetail

@Composable
private fun LibraryNavigation(route: String, onNavigate: (String) -> Unit) {
    NavigationBar {
        NavigationBarItem(
            selected = route == Routes.Cards,
            onClick = { onNavigate(Routes.Cards) },
            icon = { Icon(Icons.Default.Style, contentDescription = "Cards") },
            label = { Text("Cards") },
        )
        NavigationBarItem(
            selected = route == Routes.Decks,
            onClick = { onNavigate(Routes.Decks) },
            icon = { Icon(Icons.Default.Layers, contentDescription = "Decks") },
            label = { Text("Decks") },
        )
    }
}

private fun androidx.navigation.NavHostController.navigateRoot(route: String) {
    navigate(route) {
        popUpTo(Routes.Cards) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun CardsTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}
