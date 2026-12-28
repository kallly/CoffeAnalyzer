package io.github.kallly.coffeeanalyzer.core

/**
 * Codage texte des arômes et défauts.
 * Arômes : « fruity,fruity.citrus ». Défauts : « burnt:1,sour:2 » (1 léger, 2 marqué).
 * [NONE] = réponse explicite « aucun », différente d'une case vide.
 */
object Selection {
    const val NONE = "none"

    fun parse(raw: String?): Set<String> = raw?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    private fun Set<String>.encode(): String? = takeIf { it.isNotEmpty() }?.sorted()?.joinToString(",")

    fun toggleNone(raw: String?): String? = if (raw == NONE) null else NONE

    fun toggleFamily(raw: String?, family: String): String? {
        val now = parse(raw) - NONE
        return (if (family in now) now.filterNot { it == family || it.startsWith("$family.") }.toSet() else now + family).encode()
    }

    fun toggleDetail(raw: String?, family: String, detail: String): String? {
        val now = parse(raw) - NONE
        val key = "$family.$detail"
        return (if (key in now) now - key else now + key + family).encode()
    }

    fun defectLevel(raw: String?, defect: String): Int =
        parse(raw).firstOrNull { it.substringBefore(':') == defect }?.substringAfter(':', "1")?.toIntOrNull() ?: 0

    /** Un appui : léger, puis marqué, puis retiré. */
    fun cycleDefect(raw: String?, defect: String): String? {
        val next = (defectLevel(raw, defect) + 1) % 3
        val others = (parse(raw) - NONE).filterNot { it.substringBefore(':') == defect }.toSet()
        return (if (next == 0) others else others + "$defect:$next").encode()
    }

    fun families(raw: String?): Set<String> = (parse(raw) - NONE).map { it.substringBefore('.').substringBefore(':') }.toSet()
}
