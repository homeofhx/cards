package hx.cards.data

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

const val DATABASE_NAME = "cards_database.db"

@Database(
    entities = [CardEntity::class, DeckEntity::class, DeckCardEntity::class],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(CardsDatabaseConstructor::class)
abstract class CardsDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
    abstract fun deckDao(): DeckDao
    abstract fun backupDao(): BackupDao
}

@Suppress("KotlinNoActualForExpect")
expect object CardsDatabaseConstructor : RoomDatabaseConstructor<CardsDatabase> {
    override fun initialize(): CardsDatabase
}

fun buildCardsDatabase(builder: RoomDatabase.Builder<CardsDatabase>): CardsDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        // Native's IO dispatcher is currently internal; Default still keeps all
        // bundled-SQLite work off the UI thread on every supported platform.
        .setQueryCoroutineContext(Dispatchers.Default)
        .build()
