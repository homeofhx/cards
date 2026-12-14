package hx.cards.data

import hx.cards.model.Card
import hx.cards.model.Deck
import kotlinx.coroutines.flow.Flow

interface CardsRepository {
    val cards: Flow<List<Card>>
    val decks: Flow<List<Deck>>

    suspend fun saveCard(card: Card): Long
    suspend fun deleteCard(card: Card)
    suspend fun saveDeck(deck: Deck): Long
    suspend fun deleteDeck(deck: Deck)
    suspend fun replaceAll(cards: List<Card>, decks: List<Deck>)
}
