package io.github.kallly.coffeeanalyzer.core

/** Markdown volontairement réduit : titres, listes, citation, **gras**. Le reste s'affiche tel quel. */
object Tips {
    enum class Kind { TITLE, BULLET, NOTE, TEXT }
    data class Span(val text: String, val bold: Boolean)
    data class Block(val kind: Kind, val spans: List<Span>)

    fun parse(md: String): List<Block> = md.lines().map(String::trim).filter(String::isNotEmpty).map { line ->
        when {
            line.startsWith("#") -> Block(Kind.TITLE, spans(line.trimStart('#').trim()))
            line.startsWith("- ") || line.startsWith("* ") -> Block(Kind.BULLET, spans(line.drop(2).trim()))
            line.startsWith(">") -> Block(Kind.NOTE, spans(line.drop(1).trim()))
            else -> Block(Kind.TEXT, spans(line))
        }
    }

    private fun spans(s: String): List<Span> {
        val parts = s.split("**")
        if (parts.size % 2 == 0) return listOf(Span(s, false)) // gras non refermé : texte brut
        return parts.mapIndexed { i, t -> Span(t, i % 2 == 1) }.filter { it.text.isNotEmpty() }
    }
}
