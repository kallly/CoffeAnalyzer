package io.github.kallly.coffeeanalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.geometry.Offset

private class Art(val fill: String, val stroke: String)

/** Dessins au trait, sur une grille de 100 × 110. `fill` = le café ou la matière. */
private val arts = mapOf(
    "chemex" to Art(
        "M32 84h36l5 9q2 9-7 9H34q-9 0-7-9z M40 44h20l1 9-1 9H40l-1-9z",
        "M24 10l20 36q1 4 0 8L27 93q-2 9 7 9h32q9 0 7-9L56 54q-1-4 0-8L76 10 M24 10h52 M30 21h40 M40 44h20l1 9-1 9H40l-1-9z M50 49v8",
    ),
    "moka" to Art(
        "M29 66h42l5 36H24z",
        "M30 24h36l3 32H31z M28 24l-6-5 M66 24H30l4-7h28z M48 17v-5h4v5 M31 56h38v10H31z M31 66l-7 36h52l-7-36 M69 30h12q5 0 5 5v19 M43 66l-3 36 M57 66l3 36",
    ),
    "french_press" to Art(
        "M28 62h42v36H28z",
        "M28 26h42v72H28z M22 98h54v5H22z M28 34h42 M49 26V8 M43 8h12 M30 62h38 M49 34v28 M70 40h8q8 0 8 8v24q0 8-8 8h-8 M28 26l-6 4",
    ),
    "espresso" to Art(
        "M39 76h22v9q0 7-7 7h-8q-7 0-7-7z",
        "M14 12h72v26H14z M14 38v64h72V38 M24 25h.1 M34 25h.1 M66 25a5 5 0 1 0 10 0a5 5 0 1 0-10 0 M37 38v8h26v-8 M42 46v8h16v-8 M58 50h22 M46 54v7 M54 54v7 M39 76h22v9q0 7-7 7h-8q-7 0-7-7z M61 79h4q3 0 3 3t-3 3h-4 M26 98h48",
    ),
)

@Composable
fun MachineArt(id: String, ink: Color, fill: Color, modifier: Modifier = Modifier) {
    val art = arts[id] ?: arts.getValue("chemex")
    val fillPath = remember(id) { PathParser().parsePathString(art.fill).toPath() }
    val strokePath = remember(id) { PathParser().parsePathString(art.stroke).toPath() }
    Canvas(modifier.aspectRatio(100f / 110f)) {
        scale(size.width / 100f, pivot = Offset.Zero) {
            drawPath(fillPath, fill)
            drawPath(strokePath, ink, style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
