package hx.cards.model

data class Card(
    val id: Long = 0,
    val name: String,
    val note: String,
    val imagePath: String? = null,
)

data class Deck(
    val id: Long = 0,
    val name: String,
    val description: String,
    val cards: List<Card> = emptyList(),
)
