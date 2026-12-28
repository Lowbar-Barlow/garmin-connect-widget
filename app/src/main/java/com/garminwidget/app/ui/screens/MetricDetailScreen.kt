package com.garminwidget.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garminwidget.app.model.GarminSnapshot
import com.garminwidget.app.model.MetricFormatter
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.WidgetConfig
import com.garminwidget.app.ui.components.BodyBatteryCurveChart
import com.garminwidget.app.ui.components.ComposeMetricRing
import com.garminwidget.app.ui.components.HrvBaselineAndSparkline
import com.garminwidget.app.ui.components.StackedDistributionBar
import com.garminwidget.app.ui.theme.GarminPalette
import com.garminwidget.app.widget.RingGeometry
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetricDetailScreen(
    metric: MetricType,
    snapshot: GarminSnapshot,
    config: WidgetConfig,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val spec = RingGeometry.buildSpec(metric, snapshot, config)

    Scaffold(
        containerColor = GarminPalette.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GarminPalette.Background,
                    titleContentColor = GarminPalette.TextPrimary
                ),
                title = {
                    Text(
                        text = metric.displayName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(GarminPalette.OuterCard)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ComposeMetricRing(spec = spec, size = 112.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = MetricFormatter.formatWidgetValue(metric, snapshot),
                        color = GarminPalette.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${snapshot.calendarDate} · ${metric.unitLabel}",
                        color = GarminPalette.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }

            item {
                when (metric) {
                    MetricType.SLEEP_SCORE -> SleepDetailSection(snapshot)
                    MetricType.BODY_BATTERY -> BodyBatteryDetailSection(snapshot)
                    MetricType.STEPS -> StepsDetailSection(snapshot, config)
                    MetricType.HRV_STATUS, MetricType.HRV_MS -> HrvDetailSection(snapshot)
                    MetricType.STRESS -> StressDetailSection(snapshot)
                    MetricType.RESTING_HR -> HeartRateDetailSection(snapshot)
                    MetricType.ACTIVE_CALORIES -> CaloriesDetailSection(snapshot, config)
                    MetricType.INTENSITY_MINUTES -> IntensityDetailSection(snapshot, config)
                    MetricType.RESPIRATION -> RespirationDetailSection(snapshot)
                    MetricType.SPO2 -> SpO2DetailSection(snapshot)
                }
            }

            item {
                Button(
                    onClick = {
                        val launchIntent = context.packageManager
                            .getLaunchIntentForPackage("com.garmin.android.apps.connect")
                        if (launchIntent != null) {
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(launchIntent)
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar("Garmin Connect app is not installed on this device.")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GarminPalette.InnerTile,
                        contentColor = GarminPalette.TextPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = GarminPalette.AccentBlue
                    )
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text(text = "Open Garmin Connect")
                }
            }
        }
    }
}

@Composable
private fun DetailCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(GarminPalette.OuterCard)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            color = GarminPalette.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        content()
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = GarminPalette.TextSecondary, fontSize = 14.sp)
        Text(text = value, color = GarminPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SleepDetailSection(snapshot: GarminSnapshot) {
    val sleep = snapshot.sleep
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DetailCard("Sleep Stages") {
            StackedDistributionBar(
                segments = listOf(
                    Triple("Deep", (sleep?.deepSeconds ?: 0).toLong(), Color(0xFF4A8CFF)),
                    Triple("Light", (sleep?.lightSeconds ?: 0).toLong(), Color(0xFF64B5F6)),
                    Triple("REM", (sleep?.remSeconds ?: 0).toLong(), Color(0xFFC04BFF)),
                    Triple("Awake", (sleep?.awakeSeconds ?: 0).toLong(), Color(0xFFFFA726))
                ),
                valueFormatter = { MetricFormatter.formatDurationSeconds(it.toInt()) }
            )
        }
        DetailCard("Overnight Summary") {
            StatRow("Total Sleep", sleep?.durationSeconds?.let(MetricFormatter::formatDurationSeconds) ?: "—")
            StatRow("Naps", sleep?.napSeconds?.takeIf { it > 0 }?.let(MetricFormatter::formatDurationSeconds) ?: "None")
            StatRow("Bedtime", MetricFormatter.formatTimeOfDay(sleep?.startTimestampGmtMs))
            StatRow("Wake Time", MetricFormatter.formatTimeOfDay(sleep?.endTimestampGmtMs))
            StatRow("Avg Heart Rate", sleep?.avgHeartRate?.let { "$it bpm" } ?: "—")
            StatRow("Avg Sleep Stress", sleep?.avgSleepStress?.let { "${it.toInt()}" } ?: "—")
            StatRow("Avg Respiration", sleep?.avgRespiration?.let { String.format(Locale.US, "%.1f brpm", it) } ?: "—")
            StatRow("Avg SpO2", sleep?.avgSpO2?.let { "${it.toInt()}%" } ?: "—")
        }
    }
}

@Composable
private fun BodyBatteryDetailSection(snapshot: GarminSnapshot) {
    val s = snapshot.dailySummary
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DetailCard("Today's Energy Curve") {
            BodyBatteryCurveChart(points = snapshot.bodyBatteryCurve)
        }
        DetailCard("Charge & Drain") {
            StatRow("Current", s?.bodyBatteryLatest?.toString() ?: "—")
            StatRow("Daily High", s?.bodyBatteryMax?.toString() ?: "—")
            StatRow("Daily Low", s?.bodyBatteryMin?.toString() ?: "—")
            StatRow("Charged", s?.bodyBatteryCharged?.let { "+$it" } ?: "—")
            StatRow("Drained", s?.bodyBatteryDrained?.let { "-$it" } ?: "—")
        }
    }
}

@Composable
private fun StepsDetailSection(snapshot: GarminSnapshot, config: WidgetConfig) {
    val s = snapshot.dailySummary
    val goal = s?.stepGoal ?: MetricFormatter.DEFAULT_STEP_GOAL
    DetailCard("Movement Summary") {
        StatRow("Steps", s?.steps?.let(MetricFormatter::formatStepsCompact) ?: "—")
        StatRow("Daily Goal", MetricFormatter.formatStepsCompact(goal))
        StatRow("Distance", s?.distanceMeters?.let { MetricFormatter.formatDistance(it, config.unitSystem) } ?: "—")
        StatRow("Active Calories", s?.caloriesActive?.let { "$it kcal" } ?: "—")
        StatRow("Total Calories", s?.caloriesTotal?.let { "$it kcal" } ?: "—")
        StatRow("Intensity Minutes", MetricFormatter.weightedIntensityMinutes(s)?.let { "$it min" } ?: "—")
    }
}

@Composable
private fun HrvDetailSection(snapshot: GarminSnapshot) {
    val hrv = snapshot.hrv
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DetailCard("HRV Summary") {
            StatRow("Status", MetricFormatter.hrvStatusCaption(hrv?.status ?: com.garminwidget.app.model.HrvStatus.NONE))
            StatRow("7-Day Weekly Avg", hrv?.weeklyAvg?.let { "$it ms" } ?: "—")
            StatRow("Last Night Avg", hrv?.lastNightAvg?.let { "$it ms" } ?: "—")
            val range = if (hrv?.baselineBalancedLow != null && hrv.baselineBalancedUpper != null) {
                "${hrv.baselineBalancedLow}–${hrv.baselineBalancedUpper} ms"
            } else {
                "—"
            }
            StatRow("Balanced Baseline", range)
        }
        if (hrv != null) {
            DetailCard("Baseline & Overnight Trend") {
                HrvBaselineAndSparkline(hrv = hrv)
            }
        }
    }
}

@Composable
private fun StressDetailSection(snapshot: GarminSnapshot) {
    val s = snapshot.dailySummary
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DetailCard("Stress Levels") {
            StatRow("Average Stress", s?.stressAvg?.toString() ?: "—")
            StatRow("Max Stress", s?.stressMax?.toString() ?: "—")
        }
        DetailCard("Daily Distribution") {
            StackedDistributionBar(
                segments = listOf(
                    Triple("Rest", (s?.stressRestMillis ?: 0L) / 1000L, GarminPalette.AccentBlue),
                    Triple("Low", (s?.stressLowMillis ?: 0L) / 1000L, Color(0xFFFFCC80)),
                    Triple("Medium", (s?.stressMediumMillis ?: 0L) / 1000L, GarminPalette.Orange),
                    Triple("High", (s?.stressHighMillis ?: 0L) / 1000L, GarminPalette.Red)
                ),
                valueFormatter = { MetricFormatter.formatDurationSeconds(it.toInt()) }
            )
        }
    }
}

@Composable
private fun HeartRateDetailSection(snapshot: GarminSnapshot) {
    val s = snapshot.dailySummary
    DetailCard("Heart Rate Summary") {
        StatRow("Resting Heart Rate", s?.restingHeartRate?.let { "$it bpm" } ?: "—")
        StatRow("Daily Min", s?.minHeartRate?.let { "$it bpm" } ?: "—")
        StatRow("Daily Max", s?.maxHeartRate?.let { "$it bpm" } ?: "—")
    }
}

@Composable
private fun CaloriesDetailSection(snapshot: GarminSnapshot, config: WidgetConfig) {
    val s = snapshot.dailySummary
    DetailCard("Calories Burned") {
        StatRow("Active", s?.caloriesActive?.let { "$it kcal" } ?: "—")
        StatRow("Active Goal", "${config.activeCaloriesGoal} kcal")
        StatRow("Resting (BMR)", s?.caloriesResting?.let { "$it kcal" } ?: "—")
        StatRow("Total", s?.caloriesTotal?.let { "$it kcal" } ?: "—")
    }
}

@Composable
private fun IntensityDetailSection(snapshot: GarminSnapshot, config: WidgetConfig) {
    val s = snapshot.dailySummary
    DetailCard("Intensity Minutes") {
        StatRow("Weighted Total", MetricFormatter.weightedIntensityMinutes(s)?.let { "$it min" } ?: "—")
        StatRow("Daily Target", "${config.intensityMinutesGoal} min")
        StatRow("Moderate (1×)", s?.moderateMinutes?.let { "$it min" } ?: "—")
        StatRow("Vigorous (2×)", s?.vigorousMinutes?.let { "$it min" } ?: "—")
    }
}

@Composable
private fun RespirationDetailSection(snapshot: GarminSnapshot) {
    val s = snapshot.dailySummary
    DetailCard("Respiration Rate") {
        StatRow("Latest", s?.respirationLatest?.let { String.format(Locale.US, "%.1f brpm", it) } ?: "—")
        StatRow("Daily Average", s?.respirationAvg?.let { String.format(Locale.US, "%.1f brpm", it) } ?: "—")
        StatRow("Min / Max", if (s?.respirationMin != null && s.respirationMax != null) "${s.respirationMin.toInt()} / ${s.respirationMax.toInt()} brpm" else "—")
    }
}

@Composable
private fun SpO2DetailSection(snapshot: GarminSnapshot) {
    val s = snapshot.dailySummary
    DetailCard("Pulse Ox (SpO2)") {
        StatRow("Effective Reading", MetricFormatter.effectiveSpO2(snapshot)?.let { "$it%" } ?: "—")
        StatRow("Daily Average", s?.pulseOxAvg?.let { "${it.toInt()}%" } ?: "—")
        StatRow("Sleep Average", snapshot.sleep?.avgSpO2?.let { "${it.toInt()}%" } ?: "—")
    }
}
