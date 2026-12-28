package io.github.kallly.coffeeanalyzer.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** D'où vient une valeur. Une case vide n'a pas d'entrée du tout : vide = inconnu, jamais 0 ni « non ». */
@Serializable
enum class Origin {
    /** Saisie ou modifiée par la personne. */
    @SerialName("entered") ENTERED,
    /** Reprise du café précédent et laissée telle quelle. */
    @SerialName("carried") CARRIED,
    /** Fixée par une variation proposée. */
    @SerialName("experiment") EXPERIMENT,
}

@Serializable
data class Entry(val value: String, val origin: Origin = Origin.ENTERED) {
    val number: Double? get() = value.toDoubleOrNull()
}

typealias Values = Map<String, Entry>

/** Machine déclarée par la personne : un type du catalogue + ce qu'elle sait faire. */
@Serializable
data class Machine(
    val id: String,
    val typeId: String,
    val name: String,
    /** capacité -> option choisie. */
    val capabilities: Map<String, String> = emptyMap(),
    /** Critères masqués à la main ; les anciennes valeurs restent en base. */
    val hidden: Set<String> = emptySet(),
    /** Ex. taille de la cafetière italienne. */
    val options: Map<String, Int> = emptyMap(),
    /** Niveau maximal de la plaque, pour les machines posées sur le feu. */
    val heatMax: Int = 9,
    val grinderId: String? = null,
    /** Conseils réécrits par la personne ; null = conseils d'origine du catalogue. */
    val tips: String? = null,
    val archived: Boolean = false,
)

/** Moulin : termes seuls, ou plage chiffrée découpée en zones correspondant aux termes. */
@Serializable
data class Grinder(
    val id: String,
    val name: String,
    /** false = on note un terme (« Fine »), true = on note le chiffre du moulin. */
    val numeric: Boolean = false,
    val min: Double = 0.0,
    val max: Double = 40.0,
    val step: Double = 1.0,
    /** true = le minimum est le plus fin. */
    val fineIsLow: Boolean = true,
    /** 6 limites entre les 7 termes, de la plus fine à la plus grossière ; vide = réparties également. */
    val bounds: List<Double> = emptyList(),
    val archived: Boolean = false,
) {
    /** Limites avec les extrémités, dans le sens fin → grossier (8 valeurs). */
    fun edges(): List<Double> {
        val fine = if (fineIsLow) min else max
        val coarse = if (fineIsLow) max else min
        val inner = bounds.takeIf { it.size == ZONES - 1 }
            ?: (1 until ZONES).map { fine + (coarse - fine) * it / ZONES }
        return listOf(fine) + inner + coarse
    }

    /**
     * Position 0 (le plus fin) → 1 (le plus grossier), comparable d'un moulin à l'autre :
     * elle passe par les termes, pas par le chiffre brut.
     */
    fun position(raw: Double): Double {
        if (!numeric) return ((raw + 0.5) / ZONES).coerceIn(0.0, 1.0)
        val zone = zone(raw)
        val e = edges()
        val span = e[zone + 1] - e[zone]
        val inside = if (span == 0.0) 0.5 else ((raw - e[zone]) / span).coerceIn(0.0, 1.0)
        return (zone + inside) / ZONES
    }

    /** Indice du terme (0 = extra-fine … 6 = extra-grossière). */
    fun zone(raw: Double): Int {
        if (!numeric) return raw.toInt().coerceIn(0, ZONES - 1)
        val sign = if (fineIsLow) 1 else -1
        return edges().drop(1).dropLast(1).count { raw * sign >= it * sign }
    }

    /** Valeur du moulin la plus proche d'une position 0..1. */
    fun fromPosition(position: Double): Double {
        val p = position.coerceIn(0.0, 1.0) * ZONES
        val zone = p.toInt().coerceAtMost(ZONES - 1)
        if (!numeric) return zone.toDouble()
        val e = edges()
        val raw = e[zone] + (e[zone + 1] - e[zone]) * (p - zone)
        return (min + Math.round((raw - min) / step) * step).coerceIn(min, max)
    }

    companion object {
        const val ZONES = 7
        /** Utilisé tant qu'aucun moulin n'est déclaré. */
        val TERMS = Grinder(id = "terms", name = "Termes de mouture")
    }
}

@Serializable
data class Bean(
    val id: String,
    val name: String,
    val roaster: String? = null,
    val values: Map<String, String> = emptyMap(),
    val photo: String? = null,
    val archived: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
) {
    val fullName get() = if (roaster.isNullOrBlank()) name else "$name, $roaster"
}

@Serializable
data class Brew(
    val id: String,
    val machineId: String,
    val typeId: String,
    val beanId: String? = null,
    val beanOrigin: Origin = Origin.ENTERED,
    val grinderId: String? = null,
    val values: Values = emptyMap(),
    val note: String = "",
    val photos: List<String> = emptyList(),
    val startedAt: Long,
    /** null = brouillon en cours. */
    val finishedAt: Long? = null,
    val updatedAt: Long = startedAt,
    /** Écran où reprendre le brouillon. */
    val step: Int = 0,
    /** Café d'où viennent les réglages repris. */
    val carriedFrom: String? = null,
    /** Café de départ si celui-ci teste une variation, et critères changés. */
    val baseBrewId: String? = null,
    val variedCriteria: List<String> = emptyList(),
    /** Fuseau du lieu où le café a été fait : garde la bonne heure locale en voyage. */
    val zone: String? = null,
    /** Premier goût noté : le temps écoulé change la perception. */
    val tastedAt: Long? = null,
    val appVersion: String? = null,
) {
    val localTime: ZonedDateTime
        get() = Instant.ofEpochMilli(startedAt).atZone(zone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault())
    val isDraft get() = finishedAt == null
    fun number(id: String): Double? = values[id]?.number
    fun text(id: String): String? = values[id]?.value
}
