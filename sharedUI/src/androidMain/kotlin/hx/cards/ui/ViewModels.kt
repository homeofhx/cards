package hx.cards.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hx.cards.data.CardsRepository
import hx.cards.model.Card
import hx.cards.model.Deck
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CardsViewModel(private val repository: CardsRepository) : ViewModel() {
    val cards: StateFlow<List<Card>> = repository.cards.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    fun save(card: Card, onSaved: () -> Unit) = viewModelScope.launch {
        repository.saveCard(card)
        onSaved()
    }

    fun delete(card: Card) = viewModelScope.launch { repository.deleteCard(card) }
}

class DecksViewModel(private val repository: CardsRepository) : ViewModel() {
    val decks: StateFlow<List<Deck>> = repository.decks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    fun save(deck: Deck, onSaved: () -> Unit) = viewModelScope.launch {
        repository.saveDeck(deck)
        onSaved()
    }

    fun delete(deck: Deck) = viewModelScope.launch { repository.deleteDeck(deck) }
}
