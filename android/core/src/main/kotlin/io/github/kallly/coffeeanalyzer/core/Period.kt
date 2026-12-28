package io.github.kallly.coffeeanalyzer.core

import java.time.LocalDate

/** Période retenue pour une liste ou une analyse. Bornes comprises, à la date locale du café. */
data class Period(val kind: Kind = Kind.ALL, val from: LocalDate? = null, val to: LocalDate? = null) {
    enum class Kind(val label: String) { ALL("Tous les cafés"), MONTH("Ce mois-ci"), DAYS_30("30 derniers jours"), MONTHS_3("3 derniers mois"), CUSTOM("Choisir les dates") }

    val isAll get() = kind == Kind.ALL

    fun accepts(b: Brew, today: LocalDate = LocalDate.now()): Boolean {
        val d = b.localTime.toLocalDate()
        return when (kind) {
            Kind.ALL -> true
            Kind.MONTH -> d >= today.withDayOfMonth(1)
            Kind.DAYS_30 -> d > today.minusDays(30)
            Kind.MONTHS_3 -> d > today.minusMonths(3)
            Kind.CUSTOM -> (from == null || d >= from) && (to == null || d <= to)
        }
    }

    fun encode() = "${kind.name}|${from ?: ""}|${to ?: ""}"

    companion object {
        fun decode(s: String): Period {
            val (k, a, b) = s.split('|')
            return Period(Kind.valueOf(k), a.ifEmpty { null }?.let(LocalDate::parse), b.ifEmpty { null }?.let(LocalDate::parse))
        }
    }
}
