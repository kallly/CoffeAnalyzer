package io.github.kallly.coffeeanalyzer.core

import kotlinx.serialization.Serializable

/** Échanges avec le serveur d'analyse optionnel. Mêmes noms que dans `server/coffee_server/main.py`. */

/** Cafés retenus par les filtres de l'écran : téléphone et serveur analysent les mêmes. */
@Serializable data class Scope(val machine: String, val ids: List<String>)
@Serializable data class PerfectAsk(val machine: String, val ids: List<String>, val target: Map<String, Double>, val aromas: List<String>, val bean: String? = null)
@Serializable data class VariationAsk(val machine: String, val ids: List<String>, val changes: Int, val bean: String? = null, val cups: Double? = null, val tolerances: Map<String, Double> = emptyMap())

@Serializable data class CurvePoint(val raw: String, val y: Double, val low: Double, val high: Double)
@Serializable data class Curve(val factor: String, val choice: Boolean = false, val grinderId: String? = null, val weight: Double = 0.0, val points: List<CurvePoint>)
/** [valid] : le modèle fait nettement mieux que la moyenne du paquet. */
@Serializable data class TasteInsight(val taste: String, val valid: Boolean, val error: Double, val plainError: Double, val count: Int, val curves: List<Curve> = emptyList())
/** [r] de -1 à 1, à paquet égal. [sure] : tient après correction pour toutes les comparaisons. */
@Serializable data class Link(val factor: String, val option: String? = null, val taste: String, val r: Double, val count: Int, val sure: Boolean)
@Serializable data class Insights(val count: Int, val tastes: List<TasteInsight>, val links: List<Link>, val odd: List<String> = emptyList())

@Serializable data class TasteForecast(val taste: String, val mean: Double, val low: Double, val high: Double, val solid: Boolean)
@Serializable data class PerfectRecipe(val base: String, val beanId: String? = null, val changes: Map<String, String>, val tastes: List<TasteForecast>, val gap: Double, val near: Int, val confidence: Int)
@Serializable data class Perfect(val recipes: List<PerfectRecipe>, val missing: List<String> = emptyList(), val count: Int = 0)

@Serializable data class RemoteIdea(val changes: Map<String, String>, val tries: Map<String, Int> = emptyMap(), val apart: List<String>? = null, val expect: Map<String, Double> = emptyMap())
@Serializable data class RemoteIdeas(val base: String? = null, val ideas: List<RemoteIdea> = emptyList())

/** Adresse saisie à la main : on accepte un lien collé, on refuse ce qui ne peut pas marcher. */
data class ServerAddress(val host: String, val port: Int, val https: Boolean) {
    val url get() = "${if (https) "https" else "http"}://${if (':' in host) "[$host]" else host}:$port"

    /** Réseau de la maison ou réseau privé virtuel : pas de passage par Internet. */
    val local: Boolean get() {
        val n = host.split('.').mapNotNull(String::toIntOrNull)
        return when {
            n.size == 4 -> n[0] == 10 || n[0] == 127 || n[0] == 192 && n[1] == 168 || n[0] == 172 && n[1] in 16..31 || n[0] == 100 && n[1] in 64..127
            ':' in host -> host == "::1" || host.lowercase().let { it.startsWith("fd") || it.startsWith("fc") || it.startsWith("fe80") }
            else -> '.' !in host || listOf(".local", ".lan", ".home", ".internal", ".home.arpa").any { host.endsWith(it, true) }
        }
    }

    companion object {
        const val PORT = 8420

        /** Null si l'adresse ou le port sont inutilisables. Un lien complet l'emporte sur les autres champs. */
        fun parse(text: String, port: String, https: Boolean): ServerAddress? {
            val t = text.trim()
            val scheme = t.substringBefore("://", "").lowercase()
            if (scheme.isNotEmpty() && scheme != "http" && scheme != "https") return null
            val secure = if (scheme.isEmpty()) https else scheme == "https"
            val rest = t.substringAfter("://").substringBefore('/').substringBefore('?')
            val v6 = rest.startsWith("[") || rest.count { it == ':' } > 1
            val host = if (rest.startsWith("[")) rest.drop(1).substringBefore(']') else if (v6) rest else rest.substringBefore(':')
            val inline = if (rest.startsWith("[")) rest.substringAfter("]:", "") else if (v6) "" else rest.substringAfter(':', "")
            val n = (inline.ifEmpty { port.trim() }.ifEmpty { if (scheme == "https") "443" else "$PORT" }).toIntOrNull() ?: return null
            val ok = if (v6) host.matches(Regex("[0-9A-Fa-f:.]+")) else host.matches(Regex("[A-Za-z0-9]([A-Za-z0-9._-]*[A-Za-z0-9])?"))
            return if (ok && n in 1..65535) ServerAddress(host, n, secure) else null
        }
    }
}
