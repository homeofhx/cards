package hx.cards.backup

import hx.cards.data.CardsRepository
import hx.cards.model.Card
import hx.cards.model.Deck
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val BACKUP_EXTENSION = "cardsdata"
const val BACKUP_MIME_TYPE = "application/vnd.hx.cards.cardsdata"

interface BackupMediaStore {
    fun readBytes(path: String): ByteArray?
    fun writeImage(originalFileName: String, bytes: ByteArray): String
}

@Serializable
private data class CardsArchive(
    val format: String = "hx.cards.cardsdata",
    val version: Int = 1,
    val cards: List<ArchivedCard>,
    val decks: List<ArchivedDeck>,
)

@Serializable
private data class ArchivedCard(
    val id: Long,
    val name: String,
    val note: String,
    val imageFileName: String? = null,
    val imageBase64: String? = null,
)

@Serializable
private data class ArchivedDeck(
    val id: Long,
    val name: String,
    val description: String,
    val cardIds: List<Long>,
)

@OptIn(ExperimentalEncodingApi::class)
class BackupManager(
    private val repository: CardsRepository,
    private val mediaStore: BackupMediaStore,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun createBackup(): String {
        val cards = repository.cards.first()
        val decks = repository.decks.first()
        val archive = CardsArchive(
            cards = cards.map { card ->
                val path = card.imagePath
                val bytes = path?.let(mediaStore::readBytes)
                require(path == null || bytes != null) {
                    "Unable to read the image for ${card.name}."
                }
                ArchivedCard(
                    id = card.id,
                    name = card.name,
                    note = card.note,
                    imageFileName = path?.substringAfterLast('/'),
                    imageBase64 = bytes?.let(Base64::encode),
                )
            },
            decks = decks.map { deck ->
                ArchivedDeck(
                    id = deck.id,
                    name = deck.name,
                    description = deck.description,
                    cardIds = deck.cards.map(Card::id),
                )
            },
        )
        return json.encodeToString(archive)
    }

    suspend fun restoreBackup(contents: String) {
        val archive = json.decodeFromString<CardsArchive>(contents)
        require(archive.format == "hx.cards.cardsdata") { "This is not a Cards backup file." }
        require(archive.version == 1) { "This backup version is not supported." }
        require(archive.cards.map(ArchivedCard::id).distinct().size == archive.cards.size) {
            "The backup contains duplicate card IDs."
        }
        require(archive.decks.map(ArchivedDeck::id).distinct().size == archive.decks.size) {
            "The backup contains duplicate deck IDs."
        }

        val archivedCardIds = archive.cards.map(ArchivedCard::id).toSet()
        archive.decks.forEach { deck ->
            require(deck.cardIds.all(archivedCardIds::contains)) {
                "Deck ${deck.name} refers to a card that is missing from the backup."
            }
        }
        val decodedImages = archive.cards.map { card ->
            require((card.imageFileName == null) == (card.imageBase64 == null)) {
                "The image data for ${card.name} is incomplete."
            }
            card.imageBase64?.let(Base64::decode)
        }

        val restoredCards = archive.cards.zip(decodedImages).map { (card, imageBytes) ->
            val imagePath = imageBytes?.let { bytes ->
                mediaStore.writeImage(
                    originalFileName = requireNotNull(card.imageFileName),
                    bytes = bytes,
                )
            }
            Card(card.id, card.name, card.note, imagePath)
        }
        val cardsById = restoredCards.associateBy(Card::id)
        val restoredDecks = archive.decks.map { deck ->
            Deck(
                id = deck.id,
                name = deck.name,
                description = deck.description,
                cards = deck.cardIds.map { cardId ->
                    requireNotNull(cardsById[cardId]) {
                        "Deck ${deck.name} refers to a card that is missing from the backup."
                    }
                },
            )
        }
        repository.replaceAll(restoredCards, restoredDecks)
    }
}
