package com.garminwidget.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garminwidget.app.model.BodyBatteryPoint
import com.garminwidget.app.model.HrvData
import com.garminwidget.app.model.MetricFormatter
import com.garminwidget.app.ui.theme.GarminPalette

@Composable
fun StackedDistributionBar(
    segments: List<Triple<String, Long, Color>>,
    valueFormatter: (Long) -> String,
    modifier: Modifier = Modifier
) {
    val positive = segments.filter { it.second > 0L }
    val total = positive.sumOf { it.second }.coerceAtLeast(1L)

    Column(modifier = modifier.fillMaxWidth()) {
        if (positive.isEmpty()) {
            Text(
                text = "No breakdown data available yet",
                color = GarminPalette.TextSecondary,
                fontSize = 13.sp
            )
            return
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(GarminPalette.Track)
        ) {
            positive.forEach { (_, value, color) ->
                val weight = (value.toFloat() / total.toFloat()).coerceAtLeast(0.02f)
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .height(14.dp)
                        .background(color)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            segments.forEach { (label, value, color) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = label,
                        color = GarminPalette.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = valueFormatter(value),
                        color = GarminPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun BodyBatteryCurveChart(
    points: List<BodyBatteryPoint>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (points.size < 2) {
            Text(
                text = "Tap Refresh to load today's intraday Body Battery timeline.",
                color = GarminPalette.TextSecondary,
                fontSize = 13.sp
            )
            return
        }

        val minTs = points.first().timestampMs
        val maxTs = points.last().timestampMs.coerceAtLeast(minTs + 1L)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(GarminPalette.InnerTile)
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            val w = size.width
            val h = size.height

            // Subtle reference gridlines at 25 / 50 / 75
            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                val y = h * (1f - frac)
                drawLine(
                    color = GarminPalette.Divider,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val linePath = Path()
            val fillPath = Path()
            points.forEachIndexed { idx, pt ->
                val x = ((pt.timestampMs - minTs).toFloat() / (maxTs - minTs).toFloat()) * w
                val y = h * (1f - (pt.level.coerceIn(0, 100) / 100f))
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(GarminPalette.AccentBlue.copy(alpha = 0.35f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = GarminPalette.AccentBlue,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = MetricFormatter.formatTimeOfDay(points.first().timestampMs),
                color = GarminPalette.TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = MetricFormatter.formatTimeOfDay(points.last().timestampMs),
                color = GarminPalette.TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun HrvBaselineAndSparkline(
    hrv: HrvData,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val balLow = hrv.baselineBalancedLow
        val balHigh = hrv.baselineBalancedUpper
        val lowUpper = hrv.baselineLowUpper
        val current = hrv.weeklyAvg ?: hrv.lastNightAvg

        if (balLow != null && balHigh != null) {
            val scaleMin = ((lowUpper ?: (balLow - 12)) - 10).coerceAtLeast(10).toFloat()
            val scaleMax = (balHigh + 15).toFloat().coerceAtLeast(scaleMin + 20f)
            val greenStart = ((balLow - scaleMin) / (scaleMax - scaleMin)).coerceIn(0f, 1f)
            val greenEnd = ((balHigh - scaleMin) / (scaleMax - scaleMin)).coerceIn(greenStart, 1f)

            Column {
                Text(
                    text = "Baseline Range ($balLow–$balHigh ms)",
                    color = GarminPalette.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                ) {
                    val cy = size.height / 2f
                    val barH = 8.dp.toPx()
                    drawLine(
                        color = GarminPalette.Track,
                        start = Offset(0f, cy),
                        end = Offset(size.width, cy),
                        strokeWidth = barH,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = GarminPalette.AccentBlue.copy(alpha = 0.65f),
                        start = Offset(size.width * greenStart, cy),
                        end = Offset(size.width * greenEnd, cy),
                        strokeWidth = barH,
                        cap = StrokeCap.Round
                    )
                    if (current != null) {
                        val pos = ((current - scaleMin) / (scaleMax - scaleMin)).coerceIn(0f, 1f)
                        drawCircle(
                            color = GarminPalette.TextPrimary,
                            radius = 7.dp.toPx(),
                            center = Offset(size.width * pos, cy)
                        )
                    }
                }
            }
        }

        if (hrv.readings.size >= 2) {
            val minVal = (hrv.readings.minOf { it.value } - 5).coerceAtLeast(0).toFloat()
            val maxVal = (hrv.readings.maxOf { it.value } + 5).toFloat().coerceAtLeast(minVal + 10f)
            Column {
                Text(
                    text = "Overnight Readings",
                    color = GarminPalette.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(GarminPalette.InnerTile)
                        .padding(12.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val path = Path()
                    hrv.readings.forEachIndexed { idx, pt ->
                        val x = (idx.toFloat() / (hrv.readings.size - 1).coerceAtLeast(1)) * w
                        val y = h * (1f - ((pt.value - minVal) / (maxVal - minVal)).coerceIn(0f, 1f))
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = GarminPalette.AccentBlue,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}
