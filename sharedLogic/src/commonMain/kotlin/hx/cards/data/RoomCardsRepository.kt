package hx.cards.data

import hx.cards.model.Card
import hx.cards.model.Deck
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomCardsRepository(private val database: CardsDatabase) : CardsRepository {
    private val cardDao = database.cardDao()
    private val deckDao = database.deckDao()
    private val backupDao = database.backupDao()

    override val cards: Flow<List<Card>> = cardDao.getAllCards().map { entities ->
        entities.map(CardEntity::toDomain)
    }

    override val decks: Flow<List<Deck>> = deckDao.getAllDecksWithCards().map { relations ->
        relations.map { relation ->
            val cardsById = relation.cards.associateBy { it.id }
            val orderedIds = deckDao.orderedCardIds(relation.deck.id)
            Deck(
                id = relation.deck.id,
                name = relation.deck.name,
                description = relation.deck.description,
                cards = orderedIds.mapNotNull(cardsById::get).map(CardEntity::toDomain),
            )
        }
    }

    override suspend fun saveCard(card: Card): Long = cardDao.upsertCard(card.toEntity())

    override suspend fun deleteCard(card: Card) {
        cardDao.deleteCard(card.toEntity())
    }

    override suspend fun saveDeck(deck: Deck): Long {
        val rowId = deckDao.upsertDeck(deck.toEntity())
        val deckId = if (deck.id == 0L) rowId else deck.id
        deckDao.removeAllCardsFromDeck(deckId)
        val entries = deck.cards.mapIndexed { index, card ->
            DeckCardEntity(deckId = deckId, cardId = card.id, position = index)
        }
        if (entries.isNotEmpty()) deckDao.insertDeckCards(entries)
        return deckId
    }

    override suspend fun deleteDeck(deck: Deck) {
        deckDao.deleteDeck(deck.toEntity())
    }

    override suspend fun replaceAll(cards: List<Card>, decks: List<Deck>) {
        val entries = decks.flatMap { deck ->
            deck.cards.mapIndexed { position, card ->
                DeckCardEntity(deckId = deck.id, cardId = card.id, position = position)
            }
        }
        backupDao.replaceAll(
            cards = cards.map { it.toEntity() },
            decks = decks.map { it.toEntity() },
            entries = entries,
        )
    }
}

private fun CardEntity.toDomain() = Card(id, name, note, imagePath)
private fun Card.toEntity() = CardEntity(id, name, note, imagePath)
private fun Deck.toEntity() = DeckEntity(id, name, description)
