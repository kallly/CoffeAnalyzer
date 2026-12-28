package io.github.kallly.coffeeanalyzer.core

/** Case prête à afficher pour une machine donnée. */
data class FormField(val criterion: Criterion, val spec: Field) {
    val id get() = criterion.id
    val label get() = spec.label ?: criterion.label
    val choices: List<Option>
        get() = if (spec.options.isEmpty()) criterion.choices else criterion.choices.filter { it.id in spec.options }
}

/** Règles du formulaire : quelles cases montrer, quoi reprendre, quoi vider. */
class BrewForm(private val catalog: Catalog) {

    private fun enabled(type: MachineType, machine: Machine): Set<String> =
        type.capabilities.flatMap { cap ->
            val chosen = machine.capabilities[cap.id]
            (cap.options.firstOrNull { it.id == chosen } ?: cap.options.first()).enables
        }.toSet()

    /** Critères que cette machine utilise, avant prise en compte des dépendances entre cases. */
    fun available(machine: Machine, stage: Stage): List<FormField> {
        val type = catalog.type(machine.typeId)
        val enabled = enabled(type, machine)
        return type.fields(stage)
            .filter { (!it.cap || it.criterionId in enabled) && it.criterionId !in machine.hidden }
            .map { FormField(catalog.criterion(it.criterionId), it) }
    }

    fun visible(machine: Machine, stage: Stage, values: Values): List<FormField> =
        available(machine, stage).filter { isShown(it.criterion, values) }

    private fun isShown(c: Criterion, values: Values) =
        c.shownWhen.all { (parent, accepted) -> values[parent]?.value in accepted }

    /** Retire les valeurs dont la case parente ne s'applique plus (ex. durée d'une préinfusion mise à « Non »). */
    fun prune(values: Values): Values =
        values.filterKeys { id -> catalog.criteria[id]?.let { isShown(it, values) } ?: true }

    /**
     * Valeurs de départ : uniquement les réglages, uniquement ceux que la machine utilise.
     * Une mesure ou un goût n'est jamais repris.
     */
    fun carry(machine: Machine, previous: Brew?): Values {
        if (previous == null || previous.typeId != machine.typeId) return emptyMap()
        val carried = available(machine, Stage.PREP)
            .filter { it.criterion.role == Role.SETTING }
            .mapNotNull { f ->
                previous.values[f.id]
                    ?.takeIf { e -> f.choices.isEmpty() || f.choices.any { it.id == e.value } }
                    ?.let { f.id to Entry(it.value, Origin.CARRIED) }
            }.toMap()
        return prune(carried)
    }

    /** Brouillon commencé avant de masquer une case : un réglage repris qu'on ne voit plus redevient inconnu. */
    fun dropHidden(machine: Machine, values: Values): Values =
        prune(values.filterNot { (id, e) -> id in machine.hidden && e.origin == Origin.CARRIED })

    fun set(values: Values, id: String, value: String?): Values =
        prune(if (value.isNullOrBlank()) values - id else values + (id to Entry(value)))

    /** Cases visibles restées vides, pour le récapitulatif. */
    fun missing(machine: Machine, values: Values): List<FormField> =
        Stage.entries.flatMap { visible(machine, it, values) }.filter { it.id !in values }
}
