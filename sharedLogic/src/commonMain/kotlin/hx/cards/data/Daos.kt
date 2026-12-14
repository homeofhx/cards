package hx.cards.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY name COLLATE NOCASE")
    fun getAllCards(): Flow<List<CardEntity>>

    @Upsert
    suspend fun upsertCard(card: CardEntity): Long

    @Delete
    suspend fun deleteCard(card: CardEntity)
}

@Dao
interface DeckDao {
    @Transaction
    @Query("SELECT * FROM decks ORDER BY name COLLATE NOCASE")
    fun getAllDecksWithCards(): Flow<List<DeckWithCards>>

    @Upsert
    suspend fun upsertDeck(deck: DeckEntity): Long

    @Delete
    suspend fun deleteDeck(deck: DeckEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeckCards(entries: List<DeckCardEntity>)

    @Query("DELETE FROM deck_cards WHERE deckId = :deckId")
    suspend fun removeAllCardsFromDeck(deckId: Long)

    @Query("SELECT cardId FROM deck_cards WHERE deckId = :deckId ORDER BY position")
    suspend fun orderedCardIds(deckId: Long): List<Long>
}

@Dao
interface BackupDao {
    @Query("DELETE FROM deck_cards")
    suspend fun deleteAllDeckCards()

    @Query("DELETE FROM decks")
    suspend fun deleteAllDecks()

    @Query("DELETE FROM cards")
    suspend fun deleteAllCards()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<CardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDecks(decks: List<DeckEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeckCards(entries: List<DeckCardEntity>)

    @Transaction
    suspend fun replaceAll(
        cards: List<CardEntity>,
        decks: List<DeckEntity>,
        entries: List<DeckCardEntity>,
    ) {
        deleteAllDeckCards()
        deleteAllDecks()
        deleteAllCards()
        if (cards.isNotEmpty()) insertCards(cards)
        if (decks.isNotEmpty()) insertDecks(decks)
        if (entries.isNotEmpty()) insertDeckCards(entries)
    }
}
