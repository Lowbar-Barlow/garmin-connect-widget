package com.garminwidget.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garminwidget.app.model.AuthStatus
import com.garminwidget.app.model.GarminRegion
import com.garminwidget.app.model.RefreshInterval
import com.garminwidget.app.model.UnitSystem
import com.garminwidget.app.model.WidgetConfig
import com.garminwidget.app.ui.theme.GarminPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    config: WidgetConfig,
    authStatus: AuthStatus,
    onTestAndSaveKey: suspend (String, GarminRegion) -> Result<Unit>,
    onUpdateRegion: (GarminRegion) -> Unit,
    onUpdateRefreshInterval: (RefreshInterval) -> Unit,
    onUpdateUnitSystem: (UnitSystem) -> Unit,
    onUpdateGoals: (Int, Int) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onClearCredentials: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var apiKeyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var selectedRegion by remember(config.region) { mutableStateOf(config.region) }
    var isTesting by remember { mutableStateOf(false) }
    var caloriesGoalInput by remember(config.activeCaloriesGoal) { mutableStateOf(config.activeCaloriesGoal.toString()) }
    var intensityGoalInput by remember(config.intensityMinutesGoal) { mutableStateOf(config.intensityMinutesGoal.toString()) }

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
                    Text("Settings & API Setup", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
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
                SettingsSectionCard("Garmin Connect Personal API Key") {
                    val statusText = when (authStatus) {
                        AuthStatus.VALID -> "Status: Connected (key encrypted in Android Keystore)"
                        AuthStatus.EXPIRED_OR_INVALID -> "Status: Key expired or invalid — please generate a new key"
                        AuthStatus.NOT_CONFIGURED -> "Status: Not configured (Demo Mode active)"
                    }
                    Text(
                        text = statusText,
                        color = when (authStatus) {
                            AuthStatus.VALID -> GarminPalette.Green
                            AuthStatus.EXPIRED_OR_INVALID -> GarminPalette.Amber
                            AuthStatus.NOT_CONFIGURED -> GarminPalette.TextSecondary
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = "1. Open Garmin Connect Personal API Key settings in your browser.\n" +
                            "2. Tap Create Key, choose an expiration (up to 1 year), and copy it.\n" +
                            "3. Paste it below and tap Test & Save.",
                        color = GarminPalette.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    OutlinedButton(
                        onClick = {
                            val url = if (selectedRegion == GarminRegion.CHINA) {
                                "https://connect.garmin.cn/app/settings/personalApiToken"
                            } else {
                                "https://connect.garmin.com/app/settings/personalApiToken"
                            }
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Garmin Connect Key Page")
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GarminRegion.entries.forEach { region ->
                            FilterChip(
                                selected = selectedRegion == region,
                                onClick = {
                                    selectedRegion = region
                                    onUpdateRegion(region)
                                },
                                label = { Text(region.displayName, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GarminPalette.AccentBlue,
                                    selectedLabelColor = Color(0xFF0A101B),
                                    containerColor = GarminPalette.InnerTile,
                                    labelColor = GarminPalette.TextSecondary
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Personal API Key") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GarminPalette.AccentBlue,
                            unfocusedBorderColor = GarminPalette.Divider,
                            focusedTextColor = GarminPalette.TextPrimary,
                            unfocusedTextColor = GarminPalette.TextPrimary
                        ),
                        trailingIcon = {
                            Row {
                                IconButton(onClick = {
                                    val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                    if (pasted.isNotEmpty()) apiKeyInput = pasted
                                }) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = GarminPalette.TextSecondary)
                                }
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle visibility",
                                        tint = GarminPalette.TextSecondary
                                    )
                                }
                            }
                        }
                    )

                    Button(
                        onClick = {
                            scope.launch {
                                isTesting = true
                                val result = onTestAndSaveKey(apiKeyInput, selectedRegion)
                                isTesting = false
                                result.fold(
                                    onSuccess = {
                                        apiKeyInput = ""
                                        snackbarHostState.showSnackbar("Connected! Live Garmin metrics synced.")
                                    },
                                    onFailure = { err ->
                                        snackbarHostState.showSnackbar(err.message ?: "Failed to verify API key.")
                                    }
                                )
                            }
                        },
                        enabled = !isTesting && apiKeyInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GarminPalette.AccentBlue,
                            contentColor = Color(0xFF0A101B)
                        )
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF0A101B))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verifying Key...")
                        } else {
                            Text("Test & Save Key", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (authStatus != AuthStatus.NOT_CONFIGURED) {
                        TextButton(
                            onClick = {
                                onClearCredentials()
                                scope.launch { snackbarHostState.showSnackbar("Saved API key removed.") }
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Clear Saved Credentials", color = GarminPalette.Red)
                        }
                    }
                }
            }

            item {
                SettingsSectionCard("Background Refresh") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RefreshInterval.entries.forEach { interval ->
                            FilterChip(
                                selected = config.refreshInterval == interval,
                                onClick = { onUpdateRefreshInterval(interval) },
                                label = { Text(interval.displayName, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GarminPalette.AccentBlue,
                                    selectedLabelColor = Color(0xFF0A101B),
                                    containerColor = GarminPalette.InnerTile,
                                    labelColor = GarminPalette.TextSecondary
                                )
                            )
                        }
                    }
                    Text(
                        text = "Sleep and HRV sync once per morning in background to preserve Garmin Personal API rate limits.",
                        color = GarminPalette.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            item {
                SettingsSectionCard("Units & Daily Targets") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        UnitSystem.entries.forEach { units ->
                            FilterChip(
                                selected = config.unitSystem == units,
                                onClick = { onUpdateUnitSystem(units) },
                                label = { Text(units.displayName, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GarminPalette.AccentBlue,
                                    selectedLabelColor = Color(0xFF0A101B),
                                    containerColor = GarminPalette.InnerTile,
                                    labelColor = GarminPalette.TextSecondary
                                )
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = caloriesGoalInput,
                            onValueChange = { caloriesGoalInput = it.filter(Char::isDigit) },
                            label = { Text("Active kcal goal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = intensityGoalInput,
                            onValueChange = { intensityGoalInput = it.filter(Char::isDigit) },
                            label = { Text("Intensity min goal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val cal = caloriesGoalInput.toIntOrNull() ?: config.activeCaloriesGoal
                            val mins = intensityGoalInput.toIntOrNull() ?: config.intensityMinutesGoal
                            onUpdateGoals(cal, mins)
                            scope.launch { snackbarHostState.showSnackbar("Daily targets saved.") }
                        },
                        modifier = Modifier.align(Alignment.End),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save Targets")
                    }
                }
            }

            item {
                val canDisableDemo = authStatus != AuthStatus.NOT_CONFIGURED
                SettingsSectionCard("Preview Mode") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Demo Mode",
                                color = GarminPalette.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (canDisableDemo) {
                                    "Display realistic sample data (90, 58, 996, In Range) for testing widget layouts."
                                } else {
                                    "Save a Garmin Personal API Key above to disable Demo Mode and show live data."
                                },
                                color = GarminPalette.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = if (canDisableDemo) config.demoModeEnabled else true,
                            enabled = canDisableDemo,
                            onCheckedChange = onToggleDemoMode
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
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
