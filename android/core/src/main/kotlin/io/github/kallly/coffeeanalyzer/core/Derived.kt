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
