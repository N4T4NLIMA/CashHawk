package com.fabio.cashcontrol.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.ui.theme.NumberFont
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/* Gráficos desenhados à mão, sem biblioteca extra. */

/** Rosca com o total no meio e a porcentagem em cada fatia grande. */
@Composable
fun DonutChart(slices: List<Pair<Long, Color>>, center: String, modifier: Modifier = Modifier) {
    val total = slices.sumOf { it.first }.coerceAtLeast(1)
    val size = 220f
    val ring = 48f
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
            val empty = MaterialTheme.colorScheme.background
            Canvas(Modifier.fillMaxSize()) {
                val width = ring.dp.toPx()
                val arc = Size(this.size.width - width, this.size.height - width)
                val corner = Offset(width / 2, width / 2)
                if (slices.isEmpty()) drawArc(empty, 0f, 360f, false, corner, arc, style = Stroke(width))
                var start = -90f
                slices.forEach { (value, color) ->
                    val sweep = value * 360f / total
                    val gap = if (slices.size > 1) 1.5f else 0f
                    drawArc(color, start, (sweep - gap).coerceAtLeast(0.5f), false, corner, arc, style = Stroke(width))
                    start += sweep
                }
            }
            var angle = -90.0
            slices.forEach { (value, color) ->
                val sweep = value * 360.0 / total
                val middle = Math.toRadians(angle + sweep / 2)
                angle += sweep
                if (sweep >= 30) {
                    val radius = (size - ring) / 2
                    Text(
                        "${(value * 100f / total).roundToInt()}%",
                        color = inkFor(color),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.offset((radius * cos(middle)).dp, (radius * sin(middle)).dp)
                    )
                }
            }
            Text(center, fontFamily = NumberFont, fontWeight = FontWeight.Bold)
        }
    }
}

/** Medidor de economia: arco que enche conforme a porcentagem poupada. */
@Composable
fun Gauge(percent: Int, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.background
    val colors = listOf(Color(0xFFFF4060), Color(0xFFFF8A3D), Color(0xFFFFC400), Color(0xFF9CCC65), Color(0xFF14CC9E))
    Box(modifier.size(130.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = 12.dp.toPx()
            val arc = Size(size.width - width, size.height - width)
            val corner = Offset(width / 2, width / 2)
            val style = Stroke(width, cap = StrokeCap.Round)
            val step = 270f / colors.size
            colors.forEachIndexed { i, color ->
                val start = 135f + i * step
                drawArc(track, start + 6, step - 12, false, corner, arc, style = style)
                // Quanto deste pedaço está preenchido (0 a 1)
                val fill = ((percent.coerceIn(0, 100) / 100f) * colors.size - i).coerceIn(0f, 1f)
                if (fill > 0) drawArc(color, start + 6, (step - 12) * fill, false, corner, arc, style = style)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", style = MaterialTheme.typography.headlineMedium, fontFamily = NumberFont, fontWeight = FontWeight.Bold)
            Text("de economia", style = MaterialTheme.typography.bodySmall)
        }
    }
}
