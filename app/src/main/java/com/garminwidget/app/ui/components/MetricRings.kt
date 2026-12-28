package com.garminwidget.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garminwidget.app.R
import com.garminwidget.app.model.AuthStatus
import com.garminwidget.app.model.GarminSnapshot
import com.garminwidget.app.model.MetricFormatter
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.WidgetConfig
import com.garminwidget.app.ui.theme.GarminPalette
import com.garminwidget.app.widget.BadgeGlyph
import com.garminwidget.app.widget.MetricIconMapper
import com.garminwidget.app.widget.RingGeometry
import com.garminwidget.app.widget.RingRenderSpec
import com.garminwidget.app.widget.RingStyle
import com.garminwidget.app.widget.WidgetLayoutBucket
import com.garminwidget.app.widget.WidgetLayoutSelector
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ComposeMetricRing(
    spec: RingRenderSpec,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (spec.style == RingStyle.STATUS_BADGE) {
            Canvas(modifier = Modifier.size(size * 0.76f)) {
                val r = this.size.minDimension / 2f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                drawCircle(color = Color(spec.primaryColorArgb), radius = r, center = Offset(cx, cy))
                val stroke = Stroke(width = r * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                when (spec.badgeGlyph ?: BadgeGlyph.DASH) {
                    BadgeGlyph.CHECK -> {
                        val path = Path().apply {
                            moveTo(cx - r * 0.42f, cy + r * 0.02f)
                            lineTo(cx - r * 0.10f, cy + r * 0.34f)
                            lineTo(cx + r * 0.44f, cy - r * 0.30f)
                        }
                        drawPath(path, color = GarminPalette.OuterCard, style = stroke)
                    }
                    BadgeGlyph.EXCLAMATION -> {
                        drawLine(GarminPalette.OuterCard, Offset(cx, cy - r * 0.38f), Offset(cx, cy + r * 0.08f), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
                        drawCircle(GarminPalette.OuterCard, radius = r * 0.12f, center = Offset(cx, cy + r * 0.36f))
                    }
                    BadgeGlyph.DOWN_ARROW -> {
                        drawLine(GarminPalette.OuterCard, Offset(cx, cy - r * 0.38f), Offset(cx, cy + r * 0.32f), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
                        val arrow = Path().apply {
                            moveTo(cx - r * 0.30f, cy + r * 0.06f)
                            lineTo(cx, cy + r * 0.36f)
                            lineTo(cx + r * 0.30f, cy + r * 0.06f)
                        }
                        drawPath(arrow, color = GarminPalette.OuterCard, style = stroke)
                    }
                    BadgeGlyph.ELLIPSIS -> {
                        val dr = r * 0.12f
                        drawCircle(GarminPalette.OuterCard, dr, Offset(cx - r * 0.36f, cy))
                        drawCircle(GarminPalette.OuterCard, dr, Offset(cx, cy))
                        drawCircle(GarminPalette.OuterCard, dr, Offset(cx + r * 0.36f, cy))
                    }
                    BadgeGlyph.DASH -> {
                        drawLine(GarminPalette.OuterCard, Offset(cx - r * 0.35f, cy), Offset(cx + r * 0.35f, cy), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
                    }
                }
            }
        } else {
            Canvas(modifier = Modifier.size(size)) {
                val strokeWidth = this.size.minDimension * 0.09f
                val inset = strokeWidth / 2f
                val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
                val topLeft = Offset(inset, inset)
                val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)

                drawArc(
                    color = GarminPalette.Track,
                    startAngle = spec.startAngleDeg,
                    sweepAngle = spec.maxSweepDeg,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke
                )

                if (spec.hasData && spec.progress > 0f) {
                    val sweep = (spec.maxSweepDeg * spec.progress.coerceIn(0f, 1f)).coerceAtLeast(3f)
                    if (spec.style == RingStyle.FULL_GRADIENT &&
                        spec.gradientStartArgb != null &&
                        spec.gradientEndArgb != null
                    ) {
                        val brush = Brush.sweepGradient(
                            0.0f to Color(spec.gradientEndArgb),
                            0.42f to Color(spec.gradientEndArgb),
                            0.72f to Color(spec.gradientStartArgb),
                            1.0f to Color(spec.gradientStartArgb),
                            center = Offset(this.size.width / 2f, this.size.height / 2f)
                        )
                        rotate(degrees = -90f, pivot = Offset(this.size.width / 2f, this.size.height / 2f)) {
                            drawArc(
                                brush = brush,
                                startAngle = 0f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke
                            )
                        }
                    } else {
                        drawArc(
                            color = Color(spec.primaryColorArgb),
                            startAngle = spec.startAngleDeg,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = stroke
                        )
                    }
                }
            }

            val textLen = spec.centerText.length
            val fontSize = when {
                size >= 88.dp -> 24.sp
                size <= 44.dp && textLen >= 4 -> 10.sp
                size <= 44.dp -> 12.sp
                textLen <= 2 -> 17.sp
                textLen == 3 -> 14.sp
                else -> 11.sp
            }
            Text(
                text = spec.centerText,
                color = if (spec.hasData) GarminPalette.TextPrimary else GarminPalette.TextSecondary,
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun WidgetPreviewCard(
    snapshot: GarminSnapshot,
    config: WidgetConfig,
    bucket: WidgetLayoutBucket,
    authStatus: AuthStatus,
    onMetricClick: (MetricType) -> Unit,
    onRefreshClick: () -> Unit,
    onWarningClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val slots = WidgetLayoutSelector.visibleSlots(bucket, config.slots)
    val parsedDate = runCatching { LocalDate.parse(snapshot.calendarDate) }.getOrElse { LocalDate.now() }
    val datePattern = if (bucket == WidgetLayoutBucket.COMPACT_2X2) "MMM d" else "EEE, MMM d"
    val dateText = parsedDate.format(DateTimeFormatter.ofPattern(datePattern, Locale.US))
    val showWarning = !config.demoModeEnabled && authStatus == AuthStatus.EXPIRED_OR_INVALID

    val cardModifier = if (bucket == WidgetLayoutBucket.COMPACT_2X2) {
        modifier.width(200.dp)
    } else {
        modifier.fillMaxWidth()
    }

    Column(
        modifier = cardModifier
            .clip(RoundedCornerShape(24.dp))
            .background(GarminPalette.OuterCard)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateText,
                color = Color(0xFFEAECEF),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (showWarning) {
                Image(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = "API Key Expired",
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onWarningClick)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Image(
                painter = painterResource(R.drawable.ic_refresh),
                contentDescription = "Refresh",
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onRefreshClick)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (bucket) {
            WidgetLayoutBucket.COMPACT_2X2 -> {
                PreviewTileRow(slots.take(2), snapshot, config, 44.dp, 15.dp, onMetricClick)
                Spacer(modifier = Modifier.height(6.dp))
                PreviewTileRow(slots.drop(2).take(2), snapshot, config, 44.dp, 15.dp, onMetricClick)
            }
            WidgetLayoutBucket.STANDARD_4X2 -> {
                PreviewTileRow(slots.take(4), snapshot, config, 56.dp, 18.dp, onMetricClick)
            }
            WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY -> {
                PreviewTileRow(slots.take(4), snapshot, config, 54.dp, 17.dp, onMetricClick)
                Spacer(modifier = Modifier.height(8.dp))
                PreviewActivityFooter(snapshot, config)
            }
            WidgetLayoutBucket.EXPANDED_4X3_GRID -> {
                PreviewTileRow(slots.take(4), snapshot, config, 48.dp, 16.dp, onMetricClick)
                Spacer(modifier = Modifier.height(6.dp))
                PreviewTileRow(slots.drop(4).take(4), snapshot, config, 48.dp, 16.dp, onMetricClick)
            }
            WidgetLayoutBucket.LARGE_4X4 -> {
                PreviewTileRow(slots.take(4), snapshot, config, 48.dp, 16.dp, onMetricClick)
                Spacer(modifier = Modifier.height(6.dp))
                PreviewTileRow(slots.drop(4).take(4), snapshot, config, 48.dp, 16.dp, onMetricClick)
                Spacer(modifier = Modifier.height(8.dp))
                PreviewActivityFooter(snapshot, config)
            }
        }
    }
}

@Composable
private fun PreviewTileRow(
    metrics: List<MetricType>,
    snapshot: GarminSnapshot,
    config: WidgetConfig,
    ringSize: Dp,
    iconSize: Dp,
    onMetricClick: (MetricType) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        metrics.forEach { metric ->
            val spec = RingGeometry.buildSpec(metric, snapshot, config)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(ringSize + 44.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(GarminPalette.InnerTile)
                    .clickable { onMetricClick(metric) }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Image(
                    painter = painterResource(MetricIconMapper.iconRes(metric)),
                    contentDescription = metric.displayName,
                    modifier = Modifier.size(iconSize)
                )
                if (spec.style == RingStyle.STATUS_BADGE) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ComposeMetricRing(spec = spec, size = ringSize * 0.80f)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = spec.captionText ?: MetricFormatter.MISSING_VALUE,
                            color = GarminPalette.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    ComposeMetricRing(spec = spec, size = ringSize)
                }
            }
        }
    }
}

@Composable
private fun PreviewActivityFooter(snapshot: GarminSnapshot, config: WidgetConfig) {
    val activity = snapshot.recentActivities.firstOrNull()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GarminPalette.InnerTile)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        if (activity == null) {
            Text(
                text = "No recent activities",
                color = GarminPalette.TextSecondary,
                fontSize = 12.sp
            )
        } else {
            Column {
                Text(
                    text = activity.name,
                    color = GarminPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    add(MetricFormatter.formatDurationSeconds(activity.durationSeconds.toInt()))
                    if (activity.distanceMeters > 0.0) {
                        add(MetricFormatter.formatDistance(activity.distanceMeters, config.unitSystem))
                    }
                    activity.calories?.toInt()?.let { add("$it kcal") }
                }.joinToString(" · ")
                Text(
                    text = meta,
                    color = GarminPalette.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
