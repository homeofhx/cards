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

    fun save(card: Card, onSaved: (Long) -> Unit) = viewModelScope.launch {
        onSaved(repository.saveCard(card))
    }

    fun delete(card: Card) = viewModelScope.launch { repository.deleteCard(card) }
}

class DecksViewModel(private val repository: CardsRepository) : ViewModel() {
    val decks: StateFlow<List<Deck>> = repository.decks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    fun save(deck: Deck, onSaved: (Long) -> Unit) = viewModelScope.launch {
        onSaved(repository.saveDeck(deck))
    }

    fun delete(deck: Deck) = viewModelScope.launch { repository.deleteDeck(deck) }
}
