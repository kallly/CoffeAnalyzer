package io.github.kallly.coffeeanalyzer.core

enum class QuestionPart(val label: String) { PREP("Préparation"), DURING("Pendant"), CUP("En tasse"), TASTE("Goût") }

/** Ce qu'on masque d'un geste : une case, ou plusieurs qui vont ensemble (ex. toute la préinfusion). */
data class Question(val part: QuestionPart, val key: String, val label: String, val ids: Set<String>)

/** Questions que la personne choisit de voir ou non. L'état vit dans [Machine.hidden], cafetière par cafetière. */
class Questions(private val catalog: Catalog) {
    private val form = BrewForm(catalog)

    private fun key(c: Criterion) = c.group ?: c.label
    private fun part(s: Stage) = when (s) { Stage.PREP -> QuestionPart.PREP; Stage.DURING -> QuestionPart.DURING; Stage.CUP -> QuestionPart.CUP }

    private data class Item(val part: QuestionPart, val key: String, val label: String, val id: String)

    private val taste = catalog.tasteCriteria.map { Item(QuestionPart.TASTE, key(it), it.label.removeSuffix(" ?"), it.id) }

    private fun items(m: Machine): List<Item> {
        val all = m.copy(hidden = emptySet())
        return Stage.entries.flatMap { s -> form.available(all, s).map { Item(part(s), key(it.criterion), it.criterion.group ?: it.label, it.id) } } + taste
    }

    fun list(machines: List<Machine>): List<Question> =
        machines.flatMap(::items).groupBy { it.part to it.key }.map { (k, l) -> Question(k.first, k.second, l.map { it.label }.distinct().singleOrNull() ?: k.second, l.map { it.id }.toSet()) }
            .sortedBy { it.part }

    /** null = cette cafetière n'a pas cette question. */
    fun shown(m: Machine, q: Question): Boolean? =
        items(m).filter { it.id in q.ids }.takeIf { it.isNotEmpty() }?.any { it.id !in m.hidden }

    fun show(m: Machine, q: Question, on: Boolean): Machine =
        m.copy(hidden = if (on) m.hidden - q.ids else m.hidden + items(m).map { it.id }.filter { it in q.ids })

    /** Nombre de questions masquées sur au moins une cafetière. */
    fun hiddenCount(machines: List<Machine>): Int = list(machines).count { q -> machines.any { shown(it, q) == false } }

    /** Une cafetière ajoutée plus tard masque ce qui est déjà masqué partout ailleurs. */
    fun inherit(new: Machine, others: List<Machine>): Machine {
        val off = list(others).filter { q -> others.mapNotNull { shown(it, q) }.none { it } }.map { it.part to it.key }.toSet()
        val type = catalog.type(new.typeId)
        val all = Stage.entries.flatMap { s -> type.fields(s).map { f -> catalog.criterion(f.criterionId).let { (part(s) to key(it)) to it.id } } } + taste.map { (it.part to it.key) to it.id }
        return new.copy(hidden = new.hidden + all.filter { it.first in off }.map { it.second })
    }
}
