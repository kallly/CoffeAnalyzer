package io.github.kallly.coffeeanalyzer.ui.brew

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.kallly.coffeeanalyzer.AppContainer
import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.BrewForm
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.FormField
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Grinder
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.core.MachineType
import io.github.kallly.coffeeanalyzer.core.Origin
import io.github.kallly.coffeeanalyzer.core.Role
import io.github.kallly.coffeeanalyzer.core.Stage
import io.github.kallly.coffeeanalyzer.data.AppSettings
import io.github.kallly.coffeeanalyzer.data.Repository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Tout ce que l'écran de saisie affiche. */
data class BrewUi(
    val brew: Brew,
    val machine: Machine,
    val beans: List<Bean>,
    val grinders: List<Grinder>,
    val previous: Brew?,
    val settings: AppSettings,
    val catalog: Catalog = Catalog.default,
) {
    private val form = BrewForm(catalog)
    val type: MachineType = catalog.type(machine.typeId)
    val bean: Bean? = beans.firstOrNull { it.id == brew.beanId }
    val grinder: Grinder = grinders.firstOrNull { it.id == brew.grinderId } ?: Grinder.TERMS
    val format = Format(catalog, settings.grindTerms.ifEmpty { catalog.grindTerms })
    val tips: String = machine.tips ?: catalog.tips.getValue(type.id)
    fun fields(stage: Stage): List<FormField> = form.visible(machine, stage, brew.values)
    /** La personne veut-elle voir cette question ? */
    fun asks(id: String) = id !in machine.hidden
    val missing: List<FormField> = form.missing(machine, brew.values)
    val missingTaste = catalog.tasteCriteria.filter { it.id !in brew.values && asks(it.id) }
    /** Durées où le chronomètre peut écrire. */
    val timerTargets: List<FormField> = fields(Stage.DURING).filter { it.criterion.timer } + fields(Stage.PREP).filter { it.id == "bloom_time" }
    val hasCarried = brew.values.values.any { it.origin == Origin.CARRIED }
}

class BrewViewModel(private val c: AppContainer, private val brewId: String) : ViewModel() {
    private val brew = MutableStateFlow<Brew?>(null)
    private val previous = MutableStateFlow<Brew?>(null)
    private val saving = Mutex()
    private var closed = false

    val ui: StateFlow<BrewUi?> = combine(
        combine(brew.filterNotNull(), previous, ::Pair), c.repository.machines, c.repository.beans, c.repository.grinders, c.settings.flow,
    ) { (b, prev), machines, beans, grinders, settings ->
        // Matériel supprimé entre-temps : on garde le café consultable.
        val machine = machines.firstOrNull { it.id == b.machineId } ?: Machine(b.machineId, b.typeId, c.catalog.type(b.typeId).label)
        BrewUi(b, machine, beans, grinders, prev, settings, c.catalog)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            val b = c.repository.brew(brewId) ?: return@launch
            previous.value = b.carriedFrom?.let { c.repository.brew(it) }
            val machine = c.repository.machines.first().firstOrNull { it.id == b.machineId }
            brew.value = if (b.isDraft && machine != null) b.copy(values = c.form.dropHidden(machine, b.values)) else b
        }
    }

    /** Chaque changement est écrit aussitôt : quitter l'appli ne perd rien. */
    private fun change(f: (Brew) -> Brew) {
        if (closed) return
        brew.update { it?.let(f) }
        c.scope.launch { saving.withLock { if (!closed) brew.value?.let { c.repository.save(it) } } }
    }

    fun set(id: String, value: String?) = change {
        val firstTaste = it.tastedAt == null && value != null && c.catalog.criterion(id).role == Role.TASTE
        it.copy(values = c.form.set(it.values, id, value), tastedAt = if (firstTaste) System.currentTimeMillis() else it.tastedAt)
    }
    fun step(step: Int) = change { it.copy(step = step) }
    fun note(text: String) = change { it.copy(note = text) }
    fun bean(id: String?) = change { it.copy(beanId = id, beanOrigin = Origin.ENTERED) }
    fun grinder(id: String?) = change { it.copy(grinderId = id, values = it.values - "grind") }

    fun addPhoto(uri: Uri) = c.scope.launch {
        c.photos.import(uri)?.let { name -> change { it.copy(photos = it.photos + name) } }
    }

    fun removePhoto(name: String) {
        change { it.copy(photos = it.photos - name) }
        c.photos.delete(name)
    }

    /** Crée un paquet avec son seul nom ; la fiche se complète plus tard. */
    fun quickBean(name: String) = c.scope.launch {
        val bean = Bean(Repository.newId(), name.trim())
        c.repository.save(bean)
        bean(bean.id)
    }

    fun finish(onDone: () -> Unit) = c.scope.launch {
        saving.withLock {
            val b = brew.value ?: return@withLock
            closed = true
            c.repository.finish(b)
        }
        onDone()
    }

}
