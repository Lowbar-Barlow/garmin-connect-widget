package com.garminwidget.app.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garminwidget.app.data.store.WidgetConfigMutator
import com.garminwidget.app.model.AuthStatus
import com.garminwidget.app.model.GarminSnapshot
import com.garminwidget.app.model.Layout4x3Mode
import com.garminwidget.app.model.MetricType
import com.garminwidget.app.model.WidgetConfig
import com.garminwidget.app.ui.components.WidgetPreviewCard
import com.garminwidget.app.ui.theme.GarminPalette
import com.garminwidget.app.widget.GarminWidgetReceiver
import com.garminwidget.app.widget.MetricIconMapper
import com.garminwidget.app.widget.WidgetLayoutBucket
import kotlinx.coroutines.launch

private enum class PreviewSizeOption(val label: String) {
    SIZE_2X2("2×2"),
    SIZE_4X2("4×2"),
    SIZE_4X3("4×3"),
    SIZE_4X4("4×4")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomizeWidgetScreen(
    snapshot: GarminSnapshot,
    config: WidgetConfig,
    authStatus: AuthStatus,
    onUpdateSlots: (List<MetricType>) -> Unit,
    onUpdateLayout4x3Mode: (Layout4x3Mode) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var previewSize by remember { mutableStateOf(PreviewSizeOption.SIZE_4X2) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }

    val activeBucket = when (previewSize) {
        PreviewSizeOption.SIZE_2X2 -> WidgetLayoutBucket.COMPACT_2X2
        PreviewSizeOption.SIZE_4X2 -> WidgetLayoutBucket.STANDARD_4X2
        PreviewSizeOption.SIZE_4X3 -> when (config.layout4x3Mode) {
            Layout4x3Mode.METRICS_AND_ACTIVITY -> WidgetLayoutBucket.EXPANDED_4X3_ACTIVITY
            Layout4x3Mode.EIGHT_METRICS -> WidgetLayoutBucket.EXPANDED_4X3_GRID
        }
        PreviewSizeOption.SIZE_4X4 -> WidgetLayoutBucket.LARGE_4X4
    }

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
                        text = "Customize Widget",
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PreviewSizeOption.entries.forEach { option ->
                        FilterChip(
                            selected = previewSize == option,
                            onClick = { previewSize = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GarminPalette.AccentBlue,
                                selectedLabelColor = Color(0xFF0A101B),
                                containerColor = GarminPalette.OuterCard,
                                labelColor = GarminPalette.TextSecondary
                            )
                        )
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    WidgetPreviewCard(
                        snapshot = snapshot,
                        config = config,
                        bucket = activeBucket,
                        authStatus = authStatus,
                        onMetricClick = {},
                        onRefreshClick = {}
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        val manager = AppWidgetManager.getInstance(context)
                        val provider = ComponentName(context, GarminWidgetReceiver::class.java)
                        if (manager.isRequestPinAppWidgetSupported) {
                            val requested = manager.requestPinAppWidget(provider, null, null)
                            if (!requested) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Long-press your home screen → Widgets → Garmin Daily Metrics to place it.")
                                }
                            }
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar("Your launcher doesn't support pinning. Add via Home Screen → Widgets → Garmin Daily Metrics.")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GarminPalette.AccentBlue,
                        contentColor = Color(0xFF0A101B)
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.AddToHomeScreen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pin Widget to Home Screen", fontWeight = FontWeight.SemiBold)
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(GarminPalette.OuterCard)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "4×3 Expanded Layout Mode",
                        color = GarminPalette.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Layout4x3Mode.entries.forEach { mode ->
                            FilterChip(
                                selected = config.layout4x3Mode == mode,
                                onClick = { onUpdateLayout4x3Mode(mode) },
                                label = { Text(mode.displayName, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GarminPalette.AccentBlue,
                                    selectedLabelColor = Color(0xFF0A101B),
                                    containerColor = GarminPalette.InnerTile,
                                    labelColor = GarminPalette.TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            item {
                Column {
                    Text(
                        text = "Widget Metric Slots",
                        color = GarminPalette.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Slots 1–4 appear in 2×2 and 4×2. Slots 5–8 appear in 4×3 Grid and 4×4.",
                        color = GarminPalette.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            itemsIndexed(config.slots) { index, metric ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GarminPalette.OuterCard)
                        .clickable { editingSlotIndex = index }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${index + 1}",
                        color = if (index < 4) GarminPalette.AccentBlue else GarminPalette.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(22.dp)
                    )
                    Image(
                        painter = painterResource(MetricIconMapper.iconRes(metric)),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = metric.displayName,
                            color = GarminPalette.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (index < 4) "Primary row" else "Expanded row",
                            color = GarminPalette.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(
                        onClick = {
                            onUpdateSlots(WidgetConfigMutator.moveSlot(config.slots, index, index - 1))
                        },
                        enabled = index > 0
                    ) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = "Move up",
                            tint = if (index > 0) GarminPalette.TextPrimary else GarminPalette.Track
                        )
                    }
                    IconButton(
                        onClick = {
                            onUpdateSlots(WidgetConfigMutator.moveSlot(config.slots, index, index + 1))
                        },
                        enabled = index < config.slots.lastIndex
                    ) {
                        Icon(
                            Icons.Rounded.ArrowDownward,
                            contentDescription = "Move down",
                            tint = if (index < config.slots.lastIndex) GarminPalette.TextPrimary else GarminPalette.Track
                        )
                    }
                    Icon(
                        Icons.Rounded.SwapHoriz,
                        contentDescription = "Swap metric",
                        tint = GarminPalette.AccentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            item {
                TextButton(
                    onClick = { onUpdateSlots(WidgetConfig.DEFAULT_SLOTS) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reset to Default 4-Tile Layout", color = GarminPalette.TextSecondary)
                }
            }
        }
    }

    val slotIdx = editingSlotIndex
    if (slotIdx != null) {
        AlertDialog(
            onDismissRequest = { editingSlotIndex = null },
            containerColor = GarminPalette.OuterCard,
            titleContentColor = GarminPalette.TextPrimary,
            title = { Text("Choose Metric for Slot ${slotIdx + 1}") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(MetricType.entries) { _, candidate ->
                        val currentSlot = config.slots.indexOf(candidate)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (currentSlot == slotIdx) GarminPalette.AccentBlue.copy(alpha = 0.2f)
                                    else GarminPalette.InnerTile
                                )
                                .clickable {
                                    onUpdateSlots(WidgetConfigMutator.setSlotMetric(config.slots, slotIdx, candidate))
                                    editingSlotIndex = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(MetricIconMapper.iconRes(candidate)),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = candidate.displayName,
                                color = GarminPalette.TextPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (currentSlot >= 0) {
                                Text(
                                    text = "Slot ${currentSlot + 1}",
                                    color = GarminPalette.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingSlotIndex = null }) {
                    Text("Cancel", color = GarminPalette.AccentBlue)
                }
            }
        )
    }
}
