package hx.cards

import hx.cards.data.CardsRepository
import hx.cards.backup.BackupManager
import hx.cards.model.Card
import hx.cards.model.Deck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Observation internal constructor(private val job: Job) {
    fun cancel() = job.cancel()
}

/** Callback-oriented facade that is straightforward to consume from SwiftUI. */
class CardsStore(
    private val repository: CardsRepository,
    private val backupManager: BackupManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun observeCards(onChange: (List<Card>) -> Unit): Observation =
        Observation(scope.launch { repository.cards.collectLatest(onChange) })

    fun observeDecks(onChange: (List<Deck>) -> Unit): Observation =
        Observation(scope.launch { repository.decks.collectLatest(onChange) })

    fun saveCard(
        id: Long,
        name: String,
        note: String,
        imagePath: String?,
        onComplete: (Long, String?) -> Unit,
    ) = save(id, onComplete) { repository.saveCard(Card(id, name, note, imagePath)) }

    fun deleteCard(card: Card, onComplete: (String?) -> Unit) =
        launch(onComplete) { repository.deleteCard(card) }

    fun saveDeck(
        id: Long,
        name: String,
        description: String,
        cards: List<Card>,
        onComplete: (Long, String?) -> Unit,
    ) = save(id, onComplete) { repository.saveDeck(Deck(id, name, description, cards)) }

    fun deleteDeck(deck: Deck, onComplete: (String?) -> Unit) =
        launch(onComplete) { repository.deleteDeck(deck) }

    fun createBackup(onComplete: (String?, String?) -> Unit) {
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.Default) { backupManager.createBackup() }
            }
            onComplete(result.getOrNull(), result.exceptionOrNull()?.message)
        }
    }

    fun restoreBackup(contents: String, onComplete: (String?) -> Unit) =
        launch(onComplete) {
            withContext(Dispatchers.Default) { backupManager.restoreBackup(contents) }
        }

    fun close() = scope.cancel()

    private fun save(id: Long, onComplete: (Long, String?) -> Unit, block: suspend () -> Long) {
        scope.launch {
            runCatching { block() }.fold(
                onSuccess = { savedId -> onComplete(if (id == 0L) savedId else id, null) },
                onFailure = { onComplete(0L, it.message ?: "Save failed") },
            )
        }
    }

    private fun launch(onComplete: (String?) -> Unit, block: suspend () -> Unit) {
        scope.launch {
            val error = runCatching { block() }.exceptionOrNull()?.message
            onComplete(error)
        }
    }
}
