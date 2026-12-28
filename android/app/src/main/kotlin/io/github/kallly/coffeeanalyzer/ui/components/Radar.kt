package io.github.kallly.coffeeanalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class SeriesStyle { SOLID, DASHED, DOTTED }

/** `null` = goût non noté : la ligne s'interrompt, elle ne tombe jamais à zéro. */
data class RadarSeries(val label: String, val values: List<Double?>, val color: Color, val style: SeriesStyle = SeriesStyle.SOLID, val fill: Boolean = false)

/** Zone entre le minimum et le maximum de plusieurs cafés. */
data class RadarBand(val label: String, val low: List<Double?>, val high: List<Double?>, val color: Color)

object RadarGeometry {
    fun point(center: Offset, radius: Float, i: Int, n: Int, fraction: Float): Offset {
        val a = -PI / 2 + 2 * PI * i / n
        return Offset(center.x + (cos(a) * radius * fraction).toFloat(), center.y + (sin(a) * radius * fraction).toFloat())
    }
}

@Composable
fun Radar(axes: List<String>, series: List<RadarSeries>, modifier: Modifier = Modifier, band: RadarBand? = null, max: Double = 5.0, overlay: DrawScope.(Offset, Float) -> Unit = { _, _ -> }) {
    val p = LocalPalette.current
    val measurer = rememberTextMeasurer()
    // Étiquettes agrandies de 25 % au plus : au-delà, elles écrasent le graphique.
    val scale = (1.25f / LocalDensity.current.fontScale).coerceAtMost(1f)
    val label = MaterialTheme.typography.labelMedium.let { it.copy(fontSize = it.fontSize * scale, lineHeight = it.lineHeight * scale) }
    val description = "Radar des goûts. " + series.joinToString(". ") { s ->
        s.label + " : " + axes.indices.joinToString(", ") { "${axes[it]} ${s.values[it]?.let(Format::number) ?: "non noté"}" }
    }
    Canvas(modifier.fillMaxWidth().aspectRatio(1.28f).semantics { contentDescription = description }) {
        val center = Offset(size.width / 2, size.height / 2)
        val n = axes.size
        val labels = axes.map { measurer.measure(it, label) }
        // La place des étiquettes d'abord : rien n'est coupé en grande police.
        val radius = min((size.width / 2 - labels.maxOf { it.size.width }) / .87f - 14.dp.toPx(), size.height / 2 - labels.maxOf { it.size.height } - 12.dp.toPx())
            .coerceAtLeast(size.width * .15f).coerceAtMost(size.width * .32f)
        fun pt(i: Int, v: Double) = RadarGeometry.point(center, radius, i, n, (v / max).toFloat())
        for (ring in 1..max.toInt()) drawPath(polygon(List(n) { pt(it, ring.toDouble()) }), p.line, style = Stroke(1.dp.toPx()))
        repeat(n) { drawLine(p.line, center, pt(it, max), 1.dp.toPx()) }
        labels.forEachIndexed { i, t ->
            val o = RadarGeometry.point(center, radius + 12.dp.toPx(), i, n, 1f)
            val dx = o.x - center.x
            val x = when { dx > radius * .1f -> o.x; dx < -radius * .1f -> o.x - t.size.width; else -> o.x - t.size.width / 2f }
            val y = if (i == 0) o.y - t.size.height else if (n % 2 == 0 && i == n / 2) o.y else o.y - t.size.height / 2f
            drawText(t, p.ink, Offset(x, y))
        }
        band?.let { b ->
            if (b.low.none { it == null } && b.high.none { it == null }) drawPath(
                Path().apply {
                    fillType = PathFillType.EvenOdd
                    addPath(polygon(b.high.mapIndexed { i, v -> pt(i, v!!) })); addPath(polygon(b.low.mapIndexed { i, v -> pt(i, v!!) }))
                },
                b.color.copy(alpha = .32f),
            ) else b.low.indices.forEach { i ->
                val lo = b.low[i]; val hi = b.high[i]
                if (lo != null && hi != null) drawLine(b.color.copy(alpha = .4f), pt(i, lo), pt(i, hi), 8.dp.toPx())
            }
        }
        series.forEach { s ->
            val points = s.values.mapIndexed { i, v -> v?.let { pt(i, it) } }
            if (s.fill && points.none { it == null }) drawPath(polygon(points.map { it!! }), s.color.copy(alpha = .18f))
            val effect = when (s.style) {
                SeriesStyle.SOLID -> null
                SeriesStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))
                SeriesStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 4.dp.toPx()))
            }
            points.indices.forEach { i ->
                val a = points[i]; val b = points[(i + 1) % n]
                if (a != null && b != null) drawLine(s.color, a, b, 2.5.dp.toPx(), pathEffect = effect)
            }
            points.filterNotNull().forEach { drawCircle(p.card, 5.5.dp.toPx(), it); drawCircle(s.color, 4.dp.toPx(), it) }
        }
        overlay(center, radius)
    }
}

private fun polygon(points: List<Offset>) = Path().apply { points.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadarLegend(series: List<RadarSeries>, band: RadarBand? = null) = FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    series.forEach { s ->
        LegendItem(s.label) {
            val e = when (s.style) { SeriesStyle.SOLID -> null; SeriesStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())); SeriesStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 3.dp.toPx())) }
            drawLine(s.color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3.dp.toPx(), pathEffect = e)
        }
    }
    band?.let { b -> LegendItem(b.label) { drawRect(b.color.copy(alpha = .4f), size = Size(size.width, size.height)) } }
}

@Composable
private fun LegendItem(text: String, draw: DrawScope.() -> Unit) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
    Canvas(Modifier.size(24.dp, 12.dp), draw)
    Text(text, style = MaterialTheme.typography.bodySmall)
}
