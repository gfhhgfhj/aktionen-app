package at.aktionen.app.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import at.aktionen.app.R
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * A plain step-line chart: highest and lowest price on the left, first date
 * and "Today" underneath. Prices only change on the days with a point.
 */
@Composable
fun PriceChart(series: PriceSeries, modifier: Modifier = Modifier) {
    val locale = displayLocale()
    val datePattern = stringResource(R.string.date_pattern_short)
    val dateFormat = DateTimeFormatter.ofPattern(datePattern, locale)
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val min = series.min
    val max = series.max
    val flat = max - min < 0.005
    val now = series.points.last().price
    val description = stringResource(
        R.string.detail_chart_description,
        dateFormat.format(series.from),
        Formats.price(min, locale),
        Formats.price(max, locale),
        Formats.price(now, locale),
    )

    Row(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
            // Price labels: highest at the top, lowest at the bottom.
            Column(
                Modifier.height(CHART_HEIGHT).padding(end = 8.dp),
                verticalArrangement = if (flat) Arrangement.Center else Arrangement.SpaceBetween,
            ) {
                if (!flat) Text(Formats.price(max, locale), style = MaterialTheme.typography.bodyMedium)
                Text(Formats.price(min, locale), style = MaterialTheme.typography.bodyMedium)
            }
          Column(Modifier.weight(1f)) {
            Canvas(Modifier.fillMaxWidth().height(CHART_HEIGHT)) {
                val inset = 12.dp.toPx()
                val top = inset
                val bottom = size.height - inset
                val totalDays = ChronoUnit.DAYS.between(series.from, series.to).coerceAtLeast(1).toFloat()
                fun x(date: LocalDate) = size.width * (ChronoUnit.DAYS.between(series.from, date) / totalDays)
                fun y(price: Double) = if (flat) size.height / 2 else (bottom - (bottom - top) * ((price - min) / (max - min))).toFloat()

                // Grid: lines at the highest and lowest price.
                val dash = Stroke(width = 1.dp.toPx())
                listOf(y(max), y(min)).distinct().forEach { gy ->
                    drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = dash.width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                }

                val pts = series.points.map { LocalDate.parse(it.date) to it.price }
                val path = Path()
                pts.forEachIndexed { i, (date, price) ->
                    val px = x(date)
                    val py = y(price)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    val nextX = if (i < pts.lastIndex) x(pts[i + 1].first) else size.width
                    path.lineTo(nextX, py)
                }
                // Soft fill under the line.
                val area = Path().apply {
                    addPath(path)
                    lineTo(size.width, size.height)
                    lineTo(x(LocalDate.parse(series.points.first().date)), size.height)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0f))))
                drawPath(path, lineColor, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                pts.forEach { (date, price) -> drawCircle(lineColor, radius = 5.dp.toPx(), center = Offset(x(date), y(price))) }
            }
            Row(Modifier.fillMaxWidth()) {
                Text(
                    dateFormat.format(series.from),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.detail_today),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
          }
    }
}

private val CHART_HEIGHT = 180.dp
