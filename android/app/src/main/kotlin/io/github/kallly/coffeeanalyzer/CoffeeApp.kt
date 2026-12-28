package io.github.kallly.coffeeanalyzer

import android.app.Application
import android.content.Context
import androidx.room.Room
import io.github.kallly.coffeeanalyzer.core.BrewForm
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.data.CoffeeDatabase
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.data.Exporter
import io.github.kallly.coffeeanalyzer.data.PhotoStore
import io.github.kallly.coffeeanalyzer.data.KeystoreVault
import io.github.kallly.coffeeanalyzer.data.Repository
import io.github.kallly.coffeeanalyzer.data.ServerLink
import io.github.kallly.coffeeanalyzer.data.Vault
import io.github.kallly.coffeeanalyzer.data.SettingsStore
import io.github.kallly.coffeeanalyzer.data.TimerStore
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Dépendances de l'appli, créées une fois. */
class AppContainer(context: Context, db: CoffeeDatabase, vault: Vault = KeystoreVault()) {
    val catalog = Catalog.default
    val form = BrewForm(catalog)
    val repository = Repository(db.dao(), form)
    val settings = SettingsStore(context)
    val photos = PhotoStore(context)
    val exporter = Exporter(context, catalog, repository, settings, photos)
    val server = ServerLink(context.getSharedPreferences("secrets", Context.MODE_PRIVATE), vault, repository)
    /** Supprime des cafés et leurs photos. */
    fun delete(brews: List<Brew>) = scope.launch { brews.forEach { b -> repository.deleteBrew(b.id); b.photos.forEach(photos::delete) } }

    val timer = TimerStore(context.getSharedPreferences("timer", Context.MODE_PRIVATE))
    /** Pour les enregistrements qui doivent finir même si l'écran se ferme. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}

class CoffeeApp : Application() {
    val container by lazy {
        AppContainer(this, Room.databaseBuilder(this, CoffeeDatabase::class.java, "coffee.db").build()).also { it.server.start(it.scope) }
    }
}
