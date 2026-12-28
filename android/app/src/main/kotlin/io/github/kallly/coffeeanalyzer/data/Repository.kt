package io.github.kallly.coffeeanalyzer.data

import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.BrewForm
import io.github.kallly.coffeeanalyzer.core.Entry
import io.github.kallly.coffeeanalyzer.core.Grinder
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.core.Origin
import io.github.kallly.coffeeanalyzer.core.BrewPlan
import io.github.kallly.coffeeanalyzer.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.time.ZoneId
import java.util.UUID

/** Un élément envoyé au serveur ; sans contenu s'il a été supprimé. */
@Serializable data class SyncItem(val kind: String, val id: String, val updatedAt: Long, val deleted: Boolean, val data: JsonObject?)

class Repository(
    private val dao: CoffeeDao,
    private val form: BrewForm,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val machines: Flow<List<Machine>> = docs(MACHINE, Machine.serializer()).map { l -> l.sortedBy { it.name.lowercase() } }
    val grinders: Flow<List<Grinder>> = docs(GRINDER, Grinder.serializer()).map { l -> l.sortedBy { it.name.lowercase() } }
    val beans: Flow<List<Bean>> = docs(BEAN, Bean.serializer()).map { l -> l.sortedByDescending { it.createdAt } }
    val brews: Flow<List<Brew>> = dao.brews().map { l -> l.map(BrewWithValues::toBrew) }

    private fun <T> docs(kind: String, s: KSerializer<T>): Flow<List<T>> =
        dao.docs(kind).map { rows -> rows.map { json.decodeFromString(s, it.json) } }

    suspend fun save(machine: Machine) = put(MACHINE, machine.id, Machine.serializer(), machine)
    suspend fun save(grinder: Grinder) = put(GRINDER, grinder.id, Grinder.serializer(), grinder)
    suspend fun save(bean: Bean) {
        val t = now()
        put(BEAN, bean.id, Bean.serializer(), bean.copy(createdAt = if (bean.createdAt == 0L) t else bean.createdAt, updatedAt = t))
    }

    private suspend fun <T> put(kind: String, id: String, s: KSerializer<T>, value: T) =
        dao.saveDoc(DocRow(kind, id, json.encodeToString(s, value), now()))

    suspend fun brew(id: String): Brew? = dao.brew(id)?.toBrew()

    /** Crée un brouillon pré-rempli depuis [from], sinon le dernier café de cette machine (à défaut, du même type). */
    suspend fun startBrew(machine: Machine, from: Brew? = null, plan: BrewPlan? = null): Brew {
        val previous = from ?: dao.previous(machine.id, machine.typeId)?.toBrew()
        val bean = (plan?.beanId ?: previous?.beanId)?.let { id -> beans.first().firstOrNull { it.id == id && !it.archived } }
        val activeGrinders = grinders.first().filterNot { it.archived }
        val grinder = activeGrinders.firstOrNull { from != null && it.id == from.grinderId }
            ?: activeGrinders.firstOrNull { it.id == machine.grinderId }
            ?: activeGrinders.firstOrNull { it.id == previous?.grinderId }
            ?: activeGrinders.firstOrNull()
        val carried = form.carry(machine, previous)
            // Un chiffre de mouture n'a de sens que sur le même moulin.
            .let { if (previous?.grinderId == grinder?.id) it else it - "grind" }
        val brew = Brew(
            id = newId(),
            machineId = machine.id,
            typeId = machine.typeId,
            beanId = bean?.id,
            beanOrigin = Origin.CARRIED,
            grinderId = grinder?.id,
            values = if (plan == null) carried else form.prune(carried + plan.changes.mapValues { Entry(it.value, Origin.EXPERIMENT) }),
            baseBrewId = plan?.base?.id,
            variedCriteria = plan?.changes?.keys.orEmpty().toList(),
            startedAt = now(),
            carriedFrom = previous?.id,
            zone = ZoneId.systemDefault().id,
            appVersion = BuildConfig.VERSION_NAME,
        )
        save(brew)
        return brew
    }

    suspend fun save(brew: Brew) = write(brew.copy(updatedAt = now()))

    suspend fun finish(brew: Brew) = save(brew.copy(finishedAt = brew.finishedAt ?: now()))

    /** Voir [Exporter.restore]. Le café garde sa date de modification d'origine. */
    suspend fun merge(b: Backup): Int {
        val m = machines.first().map { it.id }.toSet()
        val g = grinders.first().map { it.id }.toSet()
        val known = beans.first().associateBy { it.id }
        b.machines.filter { it.id !in m }.forEach { save(it) }
        b.grinders.filter { it.id !in g }.forEach { save(it) }
        b.beans.filter { (known[it.id]?.updatedAt ?: -1) < it.updatedAt }.forEach { put(BEAN, it.id, Bean.serializer(), it) }
        val newer = b.brews.filter { (dao.brew(it.id)?.brew?.updatedAt ?: -1) < it.updatedAt }
        newer.forEach { write(it) }
        return newer.size
    }

    private suspend fun write(b: Brew) = dao.saveBrew(b.toRow(), b.values.map { (c, e) -> ValueRow(b.id, c, e.value, e.origin.name) })

    /** Émet à chaque changement de données. */
    val changes: Flow<Unit> = combine(machines, grinders, beans, brews) { _, _, _, _ -> }

    /** Ce que le serveur n'a pas encore, d'après la liste [known] qu'il donne. Ni brouillons, ni notes libres, ni photos. */
    suspend fun outgoing(known: Map<String, Long>): List<SyncItem> {
        fun missing(kind: String, id: String, at: Long) = (known["$kind/$id"] ?: -1) < at
        val docs = dao.allDocs().filter { missing(it.kind, it.id, it.updatedAt) }.map { d ->
            val data = json.parseToJsonElement(d.json).jsonObject - setOf("tips", "photo")
            SyncItem(d.kind, d.id, d.updatedAt, d.deleted, if (d.deleted) null else JsonObject(data))
        }
        val brews = dao.allBrews().filter { missing(BREW, it.brew.id, it.brew.updatedAt) && if (it.brew.deleted) "$BREW/${it.brew.id}" in known else it.brew.finishedAt != null }.map { b ->
            val data = if (b.brew.deleted) null else json.encodeToJsonElement(Brew.serializer(), b.toBrew().copy(note = "", photos = emptyList())).jsonObject
            SyncItem(BREW, b.brew.id, b.brew.updatedAt, b.brew.deleted, data)
        }
        return docs + brews
    }

    suspend fun deleteBrew(id: String) = dao.deleteBrew(id, now())

    companion object {
        private const val MACHINE = "machine"
        private const val GRINDER = "grinder"
        private const val BEAN = "bean"
        private const val BREW = "brew"
        fun newId(): String = UUID.randomUUID().toString()
    }
}

private fun BrewWithValues.toBrew() = Brew(
    id = brew.id,
    machineId = brew.machineId,
    typeId = brew.typeId,
    beanId = brew.beanId,
    beanOrigin = Origin.valueOf(brew.beanOrigin),
    grinderId = brew.grinderId,
    values = values.associate { it.criterion to Entry(it.value, Origin.valueOf(it.origin)) },
    note = brew.note,
    photos = brew.photos.lines().filter(String::isNotEmpty),
    startedAt = brew.startedAt,
    finishedAt = brew.finishedAt,
    updatedAt = brew.updatedAt,
    step = brew.step,
    carriedFrom = brew.carriedFrom,
    baseBrewId = brew.baseBrewId,
    variedCriteria = brew.variedCriteria.split(',').filter(String::isNotEmpty),
    zone = brew.zone,
    tastedAt = brew.tastedAt,
    appVersion = brew.appVersion,
)

private fun Brew.toRow() = BrewRow(
    id, machineId, typeId, beanId, beanOrigin.name, grinderId, note, photos.joinToString("\n"),
    startedAt, finishedAt, updatedAt, step, carriedFrom, baseBrewId, variedCriteria.joinToString(","),
    zone = zone, tastedAt = tastedAt, appVersion = appVersion,
)
