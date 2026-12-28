package io.github.kallly.coffeeanalyzer.core

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Mise en forme française des valeurs, commune aux écrans et aux exports. */
class Format(private val catalog: Catalog, private val grindTerms: List<String> = catalog.grindTerms) {

    fun value(c: Criterion, raw: String, grinder: Grinder? = null): String = when (c.type) {
        ValueType.NUMBER -> number(raw.toDoubleOrNull() ?: return raw) + (c.unit?.let { " $it" } ?: "")
        ValueType.DURATION -> duration(raw.toDoubleOrNull()?.roundToInt() ?: return raw)
        ValueType.CHOICE, ValueType.BOOL -> c.choices.firstOrNull { it.id == raw }?.label ?: raw
        ValueType.SCALE -> number(raw.toDoubleOrNull() ?: return raw) + "/" + number(c.max)
        ValueType.RATING -> number(raw.toDoubleOrNull() ?: return raw) + "/10"
        ValueType.HEAT -> number(raw.toDoubleOrNull() ?: return raw)
        ValueType.GRIND -> grind(raw, grinder)
        ValueType.AROMAS -> aromas(raw)
        ValueType.DEFECTS -> defects(raw)
        ValueType.DATE -> runCatching { LocalDate.parse(raw).format(DATE) }.getOrDefault(raw)
        ValueType.TEXT -> raw
    }

    fun grindTerm(zone: Int): String = grindTerms.getOrElse(zone) { catalog.grindTerms[zone] }

    private fun grind(raw: String, grinder: Grinder?): String {
        val g = grinder ?: Grinder.TERMS
        val n = raw.toDoubleOrNull() ?: return raw
        val term = grindTerm(g.zone(n))
        return if (g.numeric) "${number(n)} (${term.lowercase(Locale.FRENCH)})" else term
    }

    private fun aromas(raw: String): String {
        if (raw == Selection.NONE) return "Aucun arôme net"
        val sel = Selection.parse(raw)
        return catalog.taste.aromas.filter { it.id in sel }.joinToString(", ") { f ->
            val d = f.details.filter { "${f.id}.${it.id}" in sel }.joinToString(", ") { it.label.lowercase(Locale.FRENCH) }
            if (d.isEmpty()) f.label else "${f.label} ($d)"
        }
    }

    private fun defects(raw: String): String {
        if (raw == Selection.NONE) return "Aucun défaut"
        return catalog.taste.defects.mapNotNull { d ->
            when (Selection.defectLevel(raw, d.id)) {
                1 -> "${d.label} (léger)"
                2 -> "${d.label} (marqué)"
                else -> null
            }
        }.joinToString(", ")
    }

    companion object {
        private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)

        fun number(n: Double): String {
            val r = (n * 100).roundToInt() / 100.0
            return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString().replace('.', ',')
        }

        /** Forme stockée : point décimal, sans zéro inutile. */
        fun raw(n: Double): String = number(n).replace(',', '.')

        fun duration(s: Int): String = when {
            s < 60 -> "$s s"
            s < 3600 -> "${s / 60} min" + if (s % 60 == 0) "" else " " + (s % 60).toString().padStart(2, '0')
            else -> "${s / 3600} h " + (s % 3600 / 60).toString().padStart(2, '0')
        }
    }
}
