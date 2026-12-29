package io.github.kallly.coffeeanalyzer.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Le catalogue (dossier `catalog/`) décrit tous les critères ; aucun critère n'est codé en dur dans les écrans. */

@Serializable
enum class Role {
    /** Choisi avant ou pendant la préparation : pré-rempli depuis le café précédent. */
    @SerialName("setting") SETTING,
    /** Constaté ou mesuré : jamais pré-rempli. */
    @SerialName("observation") OBSERVATION,
    /** Ressenti : jamais pré-rempli. */
    @SerialName("taste") TASTE,
}

@Serializable
enum class ValueType {
    @SerialName("number") NUMBER,
    @SerialName("duration") DURATION,
    @SerialName("choice") CHOICE,
    @SerialName("bool") BOOL,
    @SerialName("scale") SCALE,
    @SerialName("rating") RATING,
    @SerialName("grind") GRIND,
    @SerialName("heat") HEAT,
    @SerialName("aromas") AROMAS,
    @SerialName("defects") DEFECTS,
    @SerialName("text") TEXT,
    @SerialName("date") DATE,
    ;

    val isNumeric get() = this in setOf(NUMBER, DURATION, SCALE, RATING, GRIND, HEAT)
}

@Serializable
data class Option(val id: String, val label: String)

@Serializable
data class Criterion(
    val id: String,
    val label: String,
    val role: Role,
    val type: ValueType,
    val short: String? = null,
    val help: String? = null,
    /** À quoi s'attendre si on le change : une hypothèse, pas une promesse. */
    val learn: String? = null,
    val unit: String? = null,
    val step: Double = 1.0,
    val min: Double = 0.0,
    val max: Double = 0.0,
    val start: Double = 0.0,
    /** Écart absolu sous lequel deux valeurs sont « identiques ». */
    val tol: Double? = null,
    /** Même chose, en pourcentage. */
    val tolPct: Double? = null,
    val options: List<Option> = emptyList(),
    /** Les options ont un ordre (faible → fort) : utilisable en analyse numérique. */
    val ordinal: Boolean = false,
    /** Le chronomètre peut y reporter un temps. */
    val timer: Boolean = false,
    /** Affiché seulement si ces critères ont une de ces valeurs. */
    @SerialName("when") val shownWhen: Map<String, List<String>> = emptyMap(),
    val wide: Boolean = false,
    val lowLabel: String? = null,
    val highLabel: String? = null,
    val section: String? = null,
    /** Effet général d'une hausse sur les goûts du radar, de -2 à 2. */
    val effects: Map<String, Int> = emptyMap(),
    /** Cases qui se masquent ensemble (ex. « Préinfusion »). */
    val group: String? = null,
) {
    val shortLabel get() = short ?: label

    /** Options affichables ; un booléen est un choix oui/non. */
    val choices: List<Option> get() = if (type == ValueType.BOOL) YES_NO else options

    companion object {
        val YES_NO = listOf(Option("yes", "Oui"), Option("no", "Non"))
    }
}

/** Un critère tel qu'il est utilisé par un type de machine. */
@Serializable
data class Field(
    @SerialName("c") val criterionId: String,
    val label: String? = null,
    val start: Double? = null,
    /** Présent seulement si une capacité de la machine l'active. */
    val cap: Boolean = false,
    /** Sous-ensemble d'options proposé pour cette machine. */
    val options: List<String> = emptyList(),
    /** Bornes prudentes des variations proposées. */
    val safe: List<Double> = emptyList(),
    val safeBy: Map<String, Map<String, List<Double>>> = emptyMap(),
    /** Réglage à corriger (-1 ou 1) selon l'option observée. */
    val fix: Map<String, Map<String, Int>> = emptyMap(),
    /** Taille d'une variation ; absent = jamais proposé en variation. */
    val delta: Double? = null,
    /** Options jamais proposées en variation. */
    val avoid: List<String> = emptyList(),
    /** Case secondaire, rangée dans « Détails ». */
    val more: Boolean = false,
)

@Serializable
data class CapabilityOption(val id: String, val label: String, val enables: List<String> = emptyList())

@Serializable
data class Capability(val id: String, val label: String, val options: List<CapabilityOption>)

@Serializable
data class MachineOption(
    val id: String,
    val label: String,
    val unit: String? = null,
    val min: Int,
    val max: Int,
    val start: Int,
)

/** Repère de ratio : [min] à [max] g d'eau par gramme de café. */
@Serializable
data class RatioZone(val label: String, val min: Double, val max: Double, val help: String) {
    /** Eau (ou boisson en tasse) à viser avec cette dose. */
    fun water(dose: Double): String = span(min * dose, max * dose)

    /** Café à moudre pour cette quantité d'eau (ou en tasse). */
    fun dose(water: Double): String = span(water / max, water / min)

    /** Au gramme près dès 30 g : plus précis n'aiderait pas à viser. */
    private fun span(a: Double, b: Double): String {
        val step = if (b < 30) 10.0 else 1.0
        return listOf(a, b).joinToString(" à ") { Format.number(Math.round(it * step) / step) } + " g"
    }
}

@Serializable
enum class Stage {
    @SerialName("prep") PREP,
    @SerialName("during") DURING,
    @SerialName("cup") CUP,
}

@Serializable
data class MachineType(
    val id: String,
    val label: String,
    val illustration: String,
    /** Critère d'eau servant au ratio (eau versée, ou poids en tasse pour l'expresso). */
    val ratioWater: String,
    /** Du plus concentré au plus dilué. */
    val ratios: List<RatioZone> = emptyList(),
    val options: List<MachineOption> = emptyList(),
    val capabilities: List<Capability> = emptyList(),
    val prep: List<Field>,
    val during: List<Field>,
    val cup: List<Field>,
) {
    fun fields(stage: Stage) = when (stage) {
        Stage.PREP -> prep
        Stage.DURING -> during
        Stage.CUP -> cup
    }

    val allFields get() = prep + during + cup
}

@Serializable
data class AromaFamily(val id: String, val label: String, val details: List<Option>)

@Serializable
data class Defect(val id: String, val label: String, val help: String)

@Serializable
data class TasteProfile(
    val id: String,
    val label: String,
    val target: Map<String, Double>,
    val aromas: List<String> = emptyList(),
)

@Serializable
data class Taste(
    val radar: List<String>,
    val aromas: List<AromaFamily>,
    val defects: List<Defect>,
    val profiles: List<TasteProfile>,
)

@Serializable
data class BeanSection(val id: String, val label: String)

@Serializable
data class BeanForm(val sections: List<BeanSection>, val fields: List<Criterion>)

class Catalog(
    val criteria: Map<String, Criterion>,
    val machineTypes: List<MachineType>,
    val taste: Taste,
    val bean: BeanForm,
    val grindTerms: List<String>,
    /** Conseils de préparation d'origine, par type de machine. */
    val tips: Map<String, String>,
) {
    private val typesById = machineTypes.associateBy { it.id }
    private val beanById = bean.fields.associateBy { it.id }

    fun type(id: String): MachineType = typesById.getValue(id)
    fun typeOrNull(id: String): MachineType? = typesById[id]
    fun criterion(id: String): Criterion = criteria.getValue(id)
    fun beanField(id: String): Criterion = beanById.getValue(id)

    /** Critères de goût essentiels, dans l'ordre du radar. */
    val radar: List<Criterion> get() = taste.radar.map(::criterion)

    /** Toute la dégustation, note en premier. */
    val tasteCriteria: List<Criterion> get() = (listOf("rating") + taste.radar + listOf("aromas", "defects", "redo")).map(::criterion)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        val default: Catalog by lazy {
            load { path ->
                requireNotNull(Catalog::class.java.getResourceAsStream("/catalog/$path")) { "Catalogue absent : $path" }
                    .use { it.readBytes().decodeToString() }
            }
        }

        fun load(read: (String) -> String): Catalog {
            val index = json.decodeFromString<Index>(read("index.json"))
            return Catalog(
                criteria = json.decodeFromString<CriteriaFile>(read("criteria.json")).criteria.associateBy { it.id },
                machineTypes = index.machines.map { json.decodeFromString<MachineType>(read("machines/$it.json")) },
                taste = json.decodeFromString<Taste>(read("taste.json")),
                bean = json.decodeFromString<BeanForm>(read("bean.json")),
                grindTerms = index.grindTerms,
                tips = index.machines.associateWith { read("tips/$it.md") },
            )
        }

        @Serializable
        private data class Index(val machines: List<String>, val grindTerms: List<String>)

        @Serializable
        private data class CriteriaFile(val criteria: List<Criterion>)
    }
}
