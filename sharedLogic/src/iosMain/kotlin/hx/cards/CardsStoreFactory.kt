package hx.cards

import hx.cards.backup.BackupManager
import hx.cards.backup.IosBackupMediaStore
import hx.cards.data.RoomCardsRepository
import hx.cards.data.createCardsDatabase

class CardsStoreFactory {
    fun create(): CardsStore {
        val repository = RoomCardsRepository(createCardsDatabase())
        return CardsStore(repository, BackupManager(repository, IosBackupMediaStore()))
    }
}
