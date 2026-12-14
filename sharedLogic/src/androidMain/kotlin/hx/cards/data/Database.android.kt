package hx.cards.data

import android.content.Context
import androidx.room.Room

fun createCardsDatabase(context: Context): CardsDatabase {
    val appContext = context.applicationContext
    val databaseFile = appContext.getDatabasePath(DATABASE_NAME)
    return buildCardsDatabase(
        Room.databaseBuilder<CardsDatabase>(
            context = appContext,
            name = databaseFile.absolutePath,
        ),
    )
}
