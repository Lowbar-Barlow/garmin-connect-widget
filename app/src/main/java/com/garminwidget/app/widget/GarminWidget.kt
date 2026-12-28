package com.garminwidget.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.garminwidget.app.GarminWidgetApp
import com.garminwidget.app.MainActivity
import com.garminwidget.app.R
import com.garminwidget.app.model.ActivityData
import com.garminwidget.app.model.AuthStatus
import com.garminwidget.app.model.GarminSnapshot
import com.garminwidget.app.model.MetricFormatter
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.UnitSystem
import com.garminwidget.app.model.WidgetConfig
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

class GarminWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, STANDARD_SIZE, EXPANDED_SIZE, LARGE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as GarminWidgetApp).container
        val config = container.configStore.configFlow.first()
        val snapshot = container.repository.snapshotFlow.first()
        val authStatus = container.credentialStore.authStatus.first()
        val specsByMetric = config.slots.distinct().associateWith { metric ->
            RingGeometry.buildSpec(metric, snapshot, config)
        }
        val bitmapsByMetric = specsByMetric.mapValues { (_, spec) ->
            RingBitmapRenderer.render(spec, sizePx = 128)
        }

        provideContent {
            GarminWidgetContent(
                snapshot = snapshot,
                config = config,
                authStatus = authStatus,
                specsByMetric = specsByMetric,
                bitmapsByMetric = bitmapsByMetric
            )
        }
    }

    @Composable
    private fun GarminWidgetContent(
        snapshot: GarminSnapshot,
        config: WidgetConfig,
        authStatus: AuthStatus,
        specsByMetric: Map<MetricType, RingRenderSpec>,
        bitmapsByMetric: Map<MetricType, android.graphics.Bitmap>
    ) {
        val size = LocalSize.current
        val bucket = WidgetLayoutSelector.resolve(
            widthDp = size.width.value,
            heightDp = size.height.value,
            mode4x3 = config.layout4x3Mode
        )
        val slots = WidgetLayoutSelector.visibleSlots(bucket, config.slots)
        val displayDate = formatHeaderDate(snapshot.calendarDate, compact = bucket == WidgetLayoutBucket.COMPACT_2X2)
        val showAuthWarning = !config.demoModeEnabled && authStatus == AuthStatus.EXPIRED_OR_INVALID

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(R.drawable.widget_outer_bg))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            WidgetHeader(
                dateText = displayDate,
                showAuthWarning = showAuthWarning
            )
            Spacer(modifier = GlanceModifier.height(8.dp))

            when (bucket) {
                WidgetLayoutBucket.COMPACT_2X2 -> {
                    val topRow = slots.take(2)
                    val bottomRow = slots.drop(2).take(2)
                    MetricTileRow(
                        metrics = topRow,
                        specsByMetric = specsByMetric,
                        bitmapsByMetric = bitmapsByMetric,
                        ringSizeDp = 42.dp,
                        iconSizeDp = 15.dp,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    MetricTileRow(
                        metrics = bottomRow,
                        specsByMetric = specsByMetric,
                        bitmapsByMetric = bitmapsByMetric,
                        ringSizeDp = 42.dp,
                        iconSizeDp = 15.dp,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                    )
                }

                WidgetLayoutBucket.STANDARD_4X2 -> {
                    MetricTileRow(
                        metrics = slots.take(4),
                        specsByMetric = specsByMetric,
                        bitmapsByMetric = bitmapsByMetric,
                        ringSizeDp = 56.dp,
                        iconSizeDp = 18.dp,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                    )
                }

                WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY -> {
                    MetricTileRow(
                        metrics = slots.take(4),
                        specsByMetric = specsByMetric,
                        bitmapsByMetric = bitmapsByMetric,
                        ringSizeDp = 54.dp,
                        iconSizeDp = 17.dp,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.height(8.dp))
                    LatestActivityStrip(
                        activity = snapshot.recentActivities.firstOrNull(),
                        unitSystem = config.unitSystem
                    )
                }

                WidgetLayoutBucket.EXPANDED_4X3_GRID -> {
                    MetricTileRow(
                        metrics = slots.take(4),
                        specsByMetric = specsByMetric,
                        bitmapsByMetric = bitmapsByMetric,
                        ringSizeDp = 46.dp,
                        iconSizeDp = 15.dp,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    MetricTileRow(
                        metrics = slots.drop(4).take(4),
                        specsByMetric = specsByMetric,
                        bitmapsByMetric = bitmapsByMetric,
                        ringSizeDp = 46.dp,
                        iconSizeDp = 15.dp,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                    )
                }

                WidgetLayoutBucket.LARGE_4X4 -> {
                    MetricTileRow(
                        metrics = slots.take(4),
                        specsByMetric = specsByMetric,
                        bitmapsByMetric = bitmapsByMetric,
                        ringSizeDp = 46.dp,
                        iconSizeDp = 15.dp,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    MetricTileRow(
                        metrics = slots.drop(4).take(4),
                        specsByMetric = specsByMetric,
                        bitmapsByMetric = bitmapsByMetric,
                        ringSizeDp = 46.dp,
                        iconSizeDp = 15.dp,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                    )
                    Spacer(modifier = GlanceModifier.height(8.dp))
                    LatestActivityStrip(
                        activity = snapshot.recentActivities.firstOrNull(),
                        unitSystem = config.unitSystem
                    )
                }
            }
        }
    }

    @Composable
    private fun WidgetHeader(
        dateText: String,
        showAuthWarning: Boolean
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateText,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFEAECEF)),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(
                        actionStartActivity<MainActivity>(
                            actionParametersOf(
                                KEY_DESTINATION to MainActivity.DEST_DASHBOARD
                            )
                        )
                    )
            )

            if (showAuthWarning) {
                Box(
                    modifier = GlanceModifier
                        .size(28.dp)
                        .clickable(
                            actionStartActivity<MainActivity>(
                                actionParametersOf(
                                    KEY_DESTINATION to MainActivity.DEST_SETTINGS
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_warning),
                        contentDescription = "API Key Expired",
                        modifier = GlanceModifier.size(18.dp)
                    )
                }
                Spacer(modifier = GlanceModifier.width(4.dp))
            }

            Box(
                modifier = GlanceModifier
                    .size(32.dp)
                    .clickable(actionRunCallback<RefreshWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_refresh),
                    contentDescription = "Refresh Garmin metrics",
                    modifier = GlanceModifier.size(19.dp)
                )
            }
        }
    }

    @Composable
    private fun MetricTileRow(
        metrics: List<MetricType>,
        specsByMetric: Map<MetricType, RingRenderSpec>,
        bitmapsByMetric: Map<MetricType, android.graphics.Bitmap>,
        ringSizeDp: Dp,
        iconSizeDp: Dp,
        modifier: GlanceModifier
    ) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            metrics.forEachIndexed { idx, metric ->
                if (idx > 0) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                }
                val spec = specsByMetric[metric] ?: return@forEachIndexed
                val bitmap = bitmapsByMetric[metric] ?: return@forEachIndexed
                MetricTile(
                    metric = metric,
                    spec = spec,
                    bitmap = bitmap,
                    ringSizeDp = ringSizeDp,
                    iconSizeDp = iconSizeDp,
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                )
            }
        }
    }

    @Composable
    private fun MetricTile(
        metric: MetricType,
        spec: RingRenderSpec,
        bitmap: android.graphics.Bitmap,
        ringSizeDp: Dp,
        iconSizeDp: Dp,
        modifier: GlanceModifier
    ) {
        Column(
            modifier = modifier
                .background(ImageProvider(R.drawable.widget_tile_bg))
                .padding(horizontal = 4.dp, vertical = 8.dp)
                .clickable(
                    actionStartActivity<MainActivity>(
                        actionParametersOf(
                            KEY_DESTINATION to MainActivity.DEST_DETAIL,
                            KEY_METRIC_TYPE to metric.name
                        )
                    )
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(MetricIconMapper.iconRes(metric)),
                contentDescription = metric.displayName,
                modifier = GlanceModifier.size(iconSizeDp)
            )
            Spacer(modifier = GlanceModifier.height(6.dp))

            if (spec.style == RingStyle.STATUS_BADGE) {
                val badgeDp = (ringSizeDp.value * 0.78f).dp
                Image(
                    provider = ImageProvider(bitmap),
                    contentDescription = spec.captionText ?: metric.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.size(badgeDp)
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = spec.captionText ?: MetricFormatter.MISSING_VALUE,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF9AA0A6)),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal
                    )
                )
            } else {
                Image(
                    provider = ImageProvider(bitmap),
                    contentDescription = "${metric.displayName}: ${spec.centerText}",
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.size(ringSizeDp)
                )
            }
        }
    }

    @Composable
    private fun LatestActivityStrip(
        activity: ActivityData?,
        unitSystem: UnitSystem
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ImageProvider(R.drawable.widget_tile_bg))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clickable(
                    actionStartActivity<MainActivity>(
                        actionParametersOf(
                            KEY_DESTINATION to MainActivity.DEST_DASHBOARD
                        )
                    )
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activity == null) {
                Text(
                    text = "No recent activities",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF9AA0A6)),
                        fontSize = 12.sp
                    )
                )
            } else {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = activity.name,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFF1F3F4)),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    val details = buildList {
                        add(MetricFormatter.formatDurationSeconds(activity.durationSeconds.toInt()))
                        if (activity.distanceMeters > 0.0) {
                            add(MetricFormatter.formatDistance(activity.distanceMeters, unitSystem))
                        }
                        activity.calories?.toInt()?.let { add("$it kcal") }
                    }.joinToString(" · ")
                    Text(
                        text = details,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF9AA0A6)),
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }
    }

    private fun formatHeaderDate(calendarDate: String, compact: Boolean): String {
        val parsed = runCatching { LocalDate.parse(calendarDate) }.getOrElse { LocalDate.now() }
        val pattern = if (compact) "MMM d" else "EEE, MMM d"
        return parsed.format(DateTimeFormatter.ofPattern(pattern, Locale.US))
    }

    companion object {
        val COMPACT_SIZE = DpSize(110.dp, 110.dp)
        val STANDARD_SIZE = DpSize(220.dp, 110.dp)
        val EXPANDED_SIZE = DpSize(220.dp, 200.dp)
        val LARGE_SIZE = DpSize(220.dp, 300.dp)

        val KEY_DESTINATION = ActionParameters.Key<String>(MainActivity.EXTRA_DESTINATION)
        val KEY_METRIC_TYPE = ActionParameters.Key<String>(MainActivity.EXTRA_METRIC_TYPE)
    }
}
