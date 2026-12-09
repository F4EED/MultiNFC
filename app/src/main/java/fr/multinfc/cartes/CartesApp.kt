package fr.multinfc.cartes

import android.app.Application
import fr.multinfc.cartes.data.ActiveCardStore
import fr.multinfc.cartes.data.AppDatabase
import fr.multinfc.cartes.data.CardRepository

class CartesApp : Application() {
    lateinit var repository: CardRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.create(this)
        repository = CardRepository(database.cardDao(), ActiveCardStore(this))
    }
}
