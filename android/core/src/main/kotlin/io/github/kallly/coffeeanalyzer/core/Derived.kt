package io.github.kallly.coffeeanalyzer.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Valeurs calculées. Une donnée manquante donne null, jamais une estimation. */
object Derived {
    /** Grammes d'eau (ou de boisson pour l'expresso) par gramme de café. */
    fun ratio(type: MachineType, values: Values): Double? {
        val dose = values["dose"]?.number?.takeIf { it > 0 } ?: return null
        return values[type.ratioWater]?.number?.div(dose)
    }

    /** Un ratio placé parmi les repères de la cafetière. [zone] null = en dehors. [position] de 0 à 1, zones de même largeur. */
    data class RatioMark(val value: Double, val zone: Int?, val label: String, val position: Double)

    fun ratioMark(type: MachineType, values: Values): RatioMark? {
        // Arrondi comme à l'écran, pour que le nom corresponde toujours au chiffre affiché.
        val r = ratio(type, values)?.let { Math.round(it * 10) / 10.0 } ?: return null
        val z = type.ratios.ifEmpty { return RatioMark(r, null, "", .5) }
        if (r < z.first().min) return RatioMark(r, null, "Très concentré", 0.0)
        if (r > z.last().max) return RatioMark(r, null, "Très dilué", 1.0)
        val i = z.indexOfFirst { r < it.max }.let { if (it < 0) z.lastIndex else it }
        return RatioMark(r, i, z[i].label, (i + (r - z[i].min) / (z[i].max - z[i].min)) / z.size)
    }

    /** Débit moyen en tasse, en g/s. */
    fun flow(values: Values): Double? {
        val t = values["time_total"]?.number?.takeIf { it > 0 } ?: return null
        return values["yield"]?.number?.div(t)
    }

    fun daysSince(date: String?, at: Long, zone: ZoneId = ZoneId.systemDefault()): Int? {
        val d = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        return ChronoUnit.DAYS.between(d, Instant.ofEpochMilli(at).atZone(zone).toLocalDate()).toInt().takeIf { it >= 0 }
    }
}
