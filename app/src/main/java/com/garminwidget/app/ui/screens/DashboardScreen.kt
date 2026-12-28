package com.garminwidget.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garminwidget.app.model.ActivityData
import com.garminwidget.app.model.AuthStatus
import com.garminwidget.app.model.GarminSnapshot
import com.garminwidget.app.model.MetricFormatter
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.UnitSystem
import com.garminwidget.app.model.WidgetConfig
import com.garminwidget.app.ui.components.ComposeMetricRing
import com.garminwidget.app.ui.components.WidgetPreviewCard
import com.garminwidget.app.ui.theme.GarminPalette
import com.garminwidget.app.widget.MetricIconMapper
import com.garminwidget.app.widget.RingGeometry
import com.garminwidget.app.widget.WidgetLayoutBucket

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    snapshot: GarminSnapshot,
    config: WidgetConfig,
    authStatus: AuthStatus,
    isSyncing: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onMetricClick: (MetricType) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Scaffold(
        containerColor = GarminPalette.Background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GarminPalette.Background,
                    titleContentColor = GarminPalette.TextPrimary
                ),
                title = {
                    Column {
                        Text(
                            text = "Garmin Daily",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (config.demoModeEnabled) {
                                "Demo preview"
                            } else {
                                MetricFormatter.formatRelativeSync(snapshot.syncedAtEpochMs)
                            },
                            color = GarminPalette.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                },
                actions = {
                    if (isSyncing) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = GarminPalette.AccentBlue
                            )
                        }
                    } else {
                        IconButton(onClick = onRefresh) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Sync now",
                                tint = GarminPalette.TextPrimary
                            )
                        }
                    }
                    IconButton(onClick = onOpenCustomize) {
                        Icon(
                            imageVector = Icons.Rounded.DashboardCustomize,
                            contentDescription = "Customize widget",
                            tint = GarminPalette.TextPrimary
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = GarminPalette.TextPrimary
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (config.demoModeEnabled) {
                item {
                    StatusBanner(
                        title = "Demo Mode Active",
                        subtitle = "Connect your Garmin Personal API Key in Settings to load live data.",
                        accent = GarminPalette.AccentBlue,
                        onClick = onOpenSettings
                    )
                }
            } else if (authStatus == AuthStatus.EXPIRED_OR_INVALID) {
                item {
                    StatusBanner(
                        title = "Personal API Key Expired",
                        subtitle = "Showing your last cached metrics. Tap to update your key in Settings.",
                        accent = GarminPalette.Amber,
                        onClick = onOpenSettings
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    StatusBanner(
                        title = "Sync Notice",
                        subtitle = errorMessage,
                        accent = GarminPalette.Red,
                        onClick = onRefresh
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Home Screen Widget (4×2)",
                            color = GarminPalette.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Customize ›",
                            color = GarminPalette.AccentBlue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable(onClick = onOpenCustomize)
                        )
                    }
                    WidgetPreviewCard(
                        snapshot = snapshot,
                        config = config,
                        bucket = WidgetLayoutBucket.STANDARD_4X2,
                        authStatus = authStatus,
                        onMetricClick = onMetricClick,
                        onRefreshClick = onRefresh,
                        onWarningClick = onOpenSettings
                    )
                }
            }

            item {
                Text(
                    text = "All Today's Metrics",
                    color = GarminPalette.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            val rows = MetricType.entries.chunked(2)
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { metric ->
                        DashboardMetricCard(
                            metric = metric,
                            snapshot = snapshot,
                            config = config,
                            onClick = { onMetricClick(metric) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            item {
                Text(
                    text = "Recent Activities",
                    color = GarminPalette.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (snapshot.recentActivities.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GarminPalette.OuterCard)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "No recent activities synced yet.",
                            color = GarminPalette.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(snapshot.recentActivities) { activity ->
                    ActivityRowCard(activity = activity, unitSystem = config.unitSystem)
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StatusBanner(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = GarminPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = GarminPalette.TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun DashboardMetricCard(
    metric: MetricType,
    snapshot: GarminSnapshot,
    config: WidgetConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = RingGeometry.buildSpec(metric, snapshot, config)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(GarminPalette.OuterCard)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ComposeMetricRing(spec = spec, size = 48.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(MetricIconMapper.iconRes(metric)),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = metric.shortName,
                    color = GarminPalette.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = MetricFormatter.formatWidgetValue(metric, snapshot),
                color = GarminPalette.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActivityRowCard(
    activity: ActivityData,
    unitSystem: UnitSystem
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GarminPalette.OuterCard)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activity.name,
                color = GarminPalette.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            activity.bodyBatteryDelta?.let { delta ->
                val text = if (delta > 0) "+$delta BB" else "$delta BB"
                Text(
                    text = text,
                    color = if (delta >= 0) GarminPalette.Green else GarminPalette.AccentBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        val line = buildList {
            add(MetricFormatter.formatDurationSeconds(activity.durationSeconds.toInt()))
            if (activity.distanceMeters > 0.0) {
                add(MetricFormatter.formatDistance(activity.distanceMeters, unitSystem))
                add(MetricFormatter.formatPace(activity.averageSpeedMps, unitSystem))
            }
            activity.calories?.toInt()?.let { add("$it kcal") }
            activity.averageHr?.toInt()?.let { add("$it bpm") }
        }.joinToString(" · ")

        Text(
            text = line,
            color = GarminPalette.TextSecondary,
            fontSize = 12.sp
        )
        activity.startTimeLocal?.let {
            Text(
                text = it.take(16),
                color = GarminPalette.TextSecondary.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
        }
    }
}
