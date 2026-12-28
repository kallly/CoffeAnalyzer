package io.github.kallly.coffeeanalyzer.core

import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Tout ce qu'il faut pour décrire des cafés hors de l'appli. */
class Library(
    val catalog: Catalog,
    val machines: List<Machine>,
    val grinders: List<Grinder>,
    val beans: List<Bean>,
    val format: Format,
) {
    fun machineName(b: Brew) = machines.firstOrNull { it.id == b.machineId }?.name ?: catalog.type(b.typeId).label
    /** Questions que la personne ne veut plus voir pour cette cafetière. */
    fun hidden(b: Brew) = machines.firstOrNull { it.id == b.machineId }?.hidden.orEmpty()
    fun bean(b: Brew) = beans.firstOrNull { it.id == b.beanId }
    fun grinder(b: Brew) = grinders.firstOrNull { it.id == b.grinderId }
    fun value(c: Criterion, b: Brew) = b.values[c.id]?.let { format.value(c, it.value, grinder(b)) }
}

/** Texte rédigé, lisible par une personne comme par un assistant. */
class TextExport(private val lib: Library) {
    private val catalog = lib.catalog
    private val form = BrewForm(catalog)
    private val day = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy 'à' H 'h' mm", Locale.FRENCH)

    fun brews(list: List<Brew>): String = buildString {
        if (list.size > 1) {
            appendLine("${list.size} cafés notés avec CoffeeAnalyzer.").appendLine()
        }
        list.sortedBy { it.startedAt }.forEachIndexed { i, b ->
            if (i > 0) appendLine().appendLine("---").appendLine()
            append(brew(b, if (list.size > 1) "Café ${i + 1}. " else ""))
        }
        appendLine()
        append("Repères : intensités de 0 (absent) à 5 (très fort), note globale sur 10. « Non renseigné » veut dire inconnu, et non absent.")
    }

    fun brew(b: Brew, prefix: String = ""): String = buildString {
        val type = catalog.type(b.typeId)
        val machine = lib.machines.firstOrNull { it.id == b.machineId } ?: Machine(b.machineId, b.typeId, type.label)
        val name = lib.machineName(b) + if (lib.machineName(b).equals(type.label, true)) "" else " (${type.label.lowercase(Locale.FRENCH)})"
        val bean = lib.bean(b)
        val date = b.localTime.format(day).replaceFirstChar { it.uppercase(Locale.FRENCH) }
        appendLine("$prefix$date. Cafetière : $name.")
        appendLine()
        if (bean == null) appendLine("Paquet : non renseigné.") else {
            val fields = catalog.bean.fields.mapNotNull { c -> bean.values[c.id]?.let { "${low(c.label)} : ${low(lib.format.value(c, it), c)}" } }
            val fresh = listOfNotNull(
                Derived.daysSince(bean.values["roast_date"], b.startedAt)?.let { "torréfié $it jours avant" },
                Derived.daysSince(bean.values["open_date"], b.startedAt)?.let { "ouvert $it jours avant" },
            )
            appendLine("Paquet : " + (listOf(bean.fullName) + fields + fresh).joinToString(" ; ", postfix = "."))
        }
        val calc = Derived.ratio(type, b.values)?.let { "ratio calculé : 1 g de café pour ${Format.number((it * 10).roundToInt() / 10.0)} g ${if (type.ratioWater == "yield") "en tasse" else "d'eau"}" }
        section("Préparation", form.available(machine, Stage.PREP), b, listOfNotNull(calc))
        section("Pendant", form.available(machine, Stage.DURING), b)
        section("Aspect en tasse", form.available(machine, Stage.CUP), b)

        val taste = (listOf("rating") + catalog.taste.radar + listOf("aromas", "defects", "redo")).map(catalog::criterion)
        line("Dégustation", taste.mapNotNull { c -> lib.value(c, b)?.let { c.label.removeSuffix(" ?") to low(it, c) } })
        if (b.note.isNotBlank()) appendLine("Notes : ${b.note.trim()}")
        val missing = form.missing(machine, b.values).map { it.label } + taste.filter { it.id !in b.values && it.id !in machine.hidden }.map { it.label.removeSuffix(" ?") }
        if (missing.isNotEmpty()) appendLine("Non renseigné : ${missing.joinToString(" ; ") { low(it) }}.")
        if (b.photos.isNotEmpty()) appendLine(if (b.photos.size == 1) "1 photo jointe." else "${b.photos.size} photos jointes.")
    }

    private fun StringBuilder.section(title: String, fields: List<FormField>, b: Brew, extra: List<String> = emptyList()) {
        // Un critère masqué depuis, mais noté à l'époque, est quand même exporté.
        val type = catalog.type(b.typeId)
        val stage = when (title) { "Préparation" -> Stage.PREP; "Pendant" -> Stage.DURING; else -> Stage.CUP }
        val shown = fields.map { it.id }.toSet()
        val all = fields + type.fields(stage).filter { it.criterionId !in shown && it.criterionId in b.values }.map { FormField(catalog.criterion(it.criterionId), it) }
        line(title, all.mapNotNull { f -> lib.value(f.criterion, b)?.let { f.label to low(it, f.criterion) } }, extra)
    }

    private fun StringBuilder.line(title: String, items: List<Pair<String, String>>, extra: List<String> = emptyList()) {
        if (items.isNotEmpty() || extra.isNotEmpty()) appendLine("$title : ${(items.map { (k, v) -> "${low(k)} $v" } + extra).joinToString(" ; ")}.")
    }

    private fun low(s: String, c: Criterion? = null) = when {
        c?.type == ValueType.TEXT || c?.type == ValueType.NUMBER -> s
        c?.id == "aromas" || c?.id == "defects" -> s.lowercase(Locale.FRENCH)
        else -> s.replaceFirstChar { it.lowercase(Locale.FRENCH) }
    }
}

/** Une ligne par café, une colonne par critère. Case vide = non renseigné. */
class CsvExport(private val lib: Library) {
    enum class Style(val separator: Char, val decimal: Char) { FRENCH(';', ','), INTERNATIONAL(',', '.') }

    fun export(brews: List<Brew>, style: Style = Style.FRENCH): String {
        val catalog = lib.catalog
        val used = catalog.machineTypes.flatMap { t -> t.allFields.map(Field::criterionId) }.distinct().map(catalog::criterion)
        val taste = (listOf("rating") + catalog.taste.radar + listOf("aromas", "defects", "redo")).map(catalog::criterion)
        val criteria = used + taste
        val duplicated = criteria.groupingBy { it.label }.eachCount().filterValues { it > 1 }.keys
        fun num(n: Double?) = n?.let { Format.raw(it).replace('.', style.decimal) }.orEmpty()

        fun title(c: Criterion): String {
            val unit = when (c.type) { ValueType.DURATION -> "s"; ValueType.SCALE -> "0 à 5".takeIf { c.role == Role.TASTE }; ValueType.RATING -> "sur 10"; else -> c.unit }
            return c.label + (if (c.label in duplicated) " [${c.id}]" else "") + (unit?.let { " ($it)" } ?: "")
        }
        fun cell(c: Criterion, raw: String?, b: Brew): String = when {
            raw == null -> ""
            c.type.isNumeric -> num(raw.toDoubleOrNull())
            c.type == ValueType.DATE -> raw
            else -> text(lib.format.value(c, raw, lib.grinder(b)))
        }

        val columns: List<Pair<String, (Brew) -> String>> = listOf<Pair<String, (Brew) -> String>>(
            "Identifiant" to { it.id },
            "Date" to { it.localTime.toLocalDate().toString() },
            "Heure" to { it.localTime.format(HOUR) },
            "Jour" to { it.localTime.format(WEEKDAY) },
            "Cafetière" to { text(lib.machineName(it)) },
            "Type de cafetière" to { catalog.type(it.typeId).label },
            "Paquet" to { text(lib.bean(it)?.name.orEmpty()) },
            "Torréfacteur" to { text(lib.bean(it)?.roaster.orEmpty()) },
        ) + catalog.bean.fields.map { c -> "Paquet, ${title(c).replaceFirstChar { it.lowercase(Locale.FRENCH) }}" to { b: Brew -> cell(c, lib.bean(b)?.values?.get(c.id), b) } } +
            listOf<Pair<String, (Brew) -> String>>(
                "Jours depuis torréfaction" to { b -> Derived.daysSince(lib.bean(b)?.values?.get("roast_date"), b.startedAt)?.toString().orEmpty() },
                "Jours depuis ouverture" to { b -> Derived.daysSince(lib.bean(b)?.values?.get("open_date"), b.startedAt)?.toString().orEmpty() },
                "Moulin" to { text(lib.grinder(it)?.name.orEmpty()) },
                "Mouture, terme" to { b -> b.number("grind")?.let { n -> lib.format.grindTerm((lib.grinder(b) ?: Grinder.TERMS).zone(n)) }.orEmpty() },
                "Mouture, position (0 fin à 1 grossier)" to { b -> num(b.number("grind")?.let { n -> (lib.grinder(b) ?: Grinder.TERMS).position(n) }) },
                "Ratio calculé" to { num(Derived.ratio(catalog.type(it.typeId), it.values)) },
            ) + criteria.map { c -> title(c) to { b: Brew -> cell(c, b.values[c.id]?.value, b) } } +
            listOf<Pair<String, (Brew) -> String>>(
                "Notes" to { text(it.note) },
                "Photos" to { it.photos.size.toString() },
                "Réglages repris sans modification" to { b -> b.values.filterValues { it.origin == Origin.CARRIED }.keys.mapNotNull { catalog.criteria[it]?.label }.joinToString(", ") },
            )
        val rows = brews.sortedBy { it.startedAt }.map { b -> columns.map { it.second(b) } }
        // BOM : sans lui, Excel lit mal les accents.
        return "\uFEFF" + (listOf(columns.map { it.first }) + rows).joinToString("\r\n", postfix = "\r\n") { row -> row.joinToString(style.separator.toString()) { quote(it, style.separator) } }
    }

    /** Un texte libre commençant par = + - @ serait exécuté comme une formule par un tableur. */
    private fun text(s: String) = if (s.firstOrNull()?.let { it in "=+-@\t\r" } == true) "'$s" else s

    private fun quote(s: String, sep: Char) = if (s.any { it == sep || it == '"' || it == '\n' || it == '\r' }) "\"${s.replace("\"", "\"\"")}\"" else s

    private companion object {
        val HOUR: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val WEEKDAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.FRENCH)
    }
}
