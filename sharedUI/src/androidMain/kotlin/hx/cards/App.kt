package hx.cards

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import hx.cards.data.CardsRepository
import hx.cards.model.Card
import hx.cards.model.Deck
import hx.cards.ui.AddCardScreen
import hx.cards.ui.AddDeckScreen
import hx.cards.ui.AboutScreen
import hx.cards.ui.CardDetailScreen
import hx.cards.ui.CardsScreen
import hx.cards.ui.CardsViewModel
import hx.cards.ui.DeckDetailScreen
import hx.cards.ui.DecksScreen
import hx.cards.ui.DecksViewModel

private object Routes {
    const val Cards = "cards"
    const val Decks = "decks"
    const val CardDetail = "card_detail"
    const val AddCard = "add_card"
    const val DeckDetail = "deck_detail"
    const val AddDeck = "add_deck"
    const val About = "about"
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
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val cardsViewModel = viewModel { CardsViewModel(repository) }
        val decksViewModel = viewModel { DecksViewModel(repository) }
        val cards by cardsViewModel.cards.collectAsStateWithLifecycle()
        val decks by decksViewModel.decks.collectAsStateWithLifecycle()
        var selectedCard by remember { mutableStateOf<Card?>(null) }
        var selectedDeck by remember { mutableStateOf<Deck?>(null) }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.statusBars),
            bottomBar = {
                if (currentRoute == Routes.Cards || currentRoute == Routes.Decks) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentRoute == Routes.Cards,
                            onClick = { navController.navigateRoot(Routes.Cards) },
                            icon = { Icon(Icons.Default.Style, contentDescription = "Cards") },
                            label = { Text("Cards") },
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.Decks,
                            onClick = { navController.navigateRoot(Routes.Decks) },
                            icon = { Icon(Icons.Default.Layers, contentDescription = "Decks") },
                            label = { Text("Decks") },
                        )
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.Cards,
                modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
            ) {
                composable(Routes.Cards) {
                    CardsScreen(
                        cards = cards,
                        onAddCard = {
                            selectedCard = null
                            onClearPickedImage()
                            navController.navigate(Routes.AddCard)
                        },
                        onCardClick = {
                            selectedCard = it
                            navController.navigate(Routes.CardDetail)
                        },
                        onEdit = {
                            selectedCard = it
                            onClearPickedImage()
                            navController.navigate(Routes.AddCard)
                        },
                        onDelete = cardsViewModel::delete,
                        onBackup = onBackup,
                        onRestore = onRestore,
                        onAbout = { navController.navigate(Routes.About) },
                    )
                }
                composable(Routes.Decks) {
                    DecksScreen(
                        decks = decks,
                        onAddDeck = {
                            selectedDeck = null
                            navController.navigate(Routes.AddDeck)
                        },
                        onDeckClick = {
                            selectedDeck = it
                            navController.navigate(Routes.DeckDetail)
                        },
                        onEdit = {
                            selectedDeck = it
                            navController.navigate(Routes.AddDeck)
                        },
                        onDelete = decksViewModel::delete,
                        onBackup = onBackup,
                        onRestore = onRestore,
                        onAbout = { navController.navigate(Routes.About) },
                    )
                }
                composable(Routes.CardDetail) {
                    selectedCard?.let { card ->
                        CardDetailScreen(card = card, onBack = navController::popBackStack)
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
                composable(Routes.DeckDetail) {
                    selectedDeck?.let { deck ->
                        DeckDetailScreen(
                            deck = deck,
                            onBack = navController::popBackStack,
                            onCardClick = {
                                selectedCard = it
                                navController.navigate(Routes.CardDetail)
                            },
                        )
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
