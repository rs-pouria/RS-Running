package com.rsrunning.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.rsrunning.app.data.GearEntity
import com.rsrunning.app.data.MapStyle
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.LiveTrackingState
import com.rsrunning.app.domain.TrackingStatus
import com.rsrunning.app.ui.components.GlassIconButton
import com.rsrunning.app.ui.components.RealInteractiveMap
import com.rsrunning.app.ui.components.activityIcon
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils
import com.rsrunning.app.util.GoogleMapsHelper
import com.rsrunning.app.util.L

@Composable
fun LiveTrackScreen(
    settings: UserSettings,
    state: LiveTrackingState,
    gear: List<GearEntity>,
    onStart: (ActivityType, Boolean) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onLap: () -> Unit,
    onSelectType: (ActivityType) -> Unit,
    onChangeMapStyle: (MapStyle) -> Unit,
    onSave: (title: String, notes: String, shoeId: Long?, effort: Int) -> Unit,
    onDiscard: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem

    var locked by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }
    var layerMenu by remember { mutableStateOf(false) }
    var altMetricsPage by remember { mutableStateOf(false) }
    var showSaveSheet by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var recenterNonce by remember { mutableIntStateOf(0) }

    // Real hardware permission & GPS power checks
    val hasLocPerm = remember(recenterNonce, state.status) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val lm = remember { context.getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    val gpsEnabled = remember(recenterNonce, state.status) {
        runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
    }

    val isActive = state.status != TrackingStatus.IDLE
    val isPaused = state.status == TrackingStatus.PAUSED || state.status == TrackingStatus.AUTO_PAUSED

    // Immediately try centering map on real last known location when entering Track screen
    var previewLat by remember { mutableStateOf(state.currentLat) }
    var previewLon by remember { mutableStateOf(state.currentLon) }
    DisposableEffect(hasLocPerm) {
        if (hasLocPerm && previewLat == null) {
            runCatching {
                val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                if (loc != null) {
                    previewLat = loc.latitude
                    previewLon = loc.longitude
                }
            }
        }
        onDispose { }
    }

    val activeLat = state.currentLat ?: previewLat
    val activeLon = state.currentLon ?: previewLon

    Box(modifier = Modifier.fillMaxSize()) {
        // REAL interactive OpenStreetMap styled seamlessly in the active Liquid Glass theme!
        RealInteractiveMap(
            routePoints = state.routePoints,
            currentLat = activeLat,
            currentLon = activeLon,
            glassTheme = settings.glassTheme,
            mapStyle = settings.mapStyle,
            followUser = true,
            interactive = !locked,
            recenterNonce = recenterNonce,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle atmospheric top/bottom gradient scrim so floating glass HUD stays razor legible
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(Brush.verticalGradient(listOf(p.bgBottom.copy(alpha = 0.72f), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(340.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, p.bgBottom.copy(alpha = 0.90f), p.bgBottom)))
        )

        // Top Floating Liquid Glass Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Map Layers Switcher (Dark Glass / Street Classic / Topo)
            Box {
                GlassIconButton(
                    icon = Icons.Rounded.Layers,
                    contentDescription = L.mapStyle(isFa),
                    size = 42.dp,
                    onClick = { if (!locked) layerMenu = true }
                )
                DropdownMenu(
                    expanded = layerMenu,
                    onDismissRequest = { layerMenu = false },
                    containerColor = p.bgBottom
                ) {
                    MapStyle.entries.forEach { ms ->
                        DropdownMenuItem(
                            text = { Text(ms.label(isFa), color = if (ms == settings.mapStyle) p.accentGold else p.textPrimary) },
                            onClick = {
                                layerMenu = false
                                onChangeMapStyle(ms)
                            }
                        )
                    }
                    if (activeLat != null && activeLon != null) {
                        DropdownMenuItem(
                            text = { Text(L.openInGoogleMaps(isFa), color = p.accentEmerald) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = p.accentEmerald) },
                            onClick = {
                                layerMenu = false
                                GoogleMapsHelper.openLocationInGoogleMaps(context, activeLat, activeLon, state.activityType.label(isFa))
                            }
                        )
                    }
                }
            }

            // Activity Type Selector Pill
            Box {
                Row(
                    modifier = Modifier
                        .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp, elevation = 6.dp)
                        .clickable(enabled = !isActive && !locked) { typeMenu = true }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(activityIcon(state.activityType), null, tint = p.textPrimary, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(state.activityType.label(isFa), style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = p.textSecondary, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(
                    expanded = typeMenu,
                    onDismissRequest = { typeMenu = false },
                    containerColor = p.bgBottom
                ) {
                    ActivityType.entries.forEach { t ->
                        DropdownMenuItem(
                            text = { Text(t.label(isFa), color = p.textPrimary) },
                            leadingIcon = { Icon(activityIcon(t), null, tint = p.textSecondary) },
                            onClick = {
                                typeMenu = false
                                onSelectType(t)
                            }
                        )
                    }
                }
            }

            // Re-center / Open Google Maps
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassIconButton(
                    icon = Icons.Rounded.MyLocation,
                    contentDescription = "Recenter",
                    size = 42.dp,
                    iconTint = when {
                        !hasLocPerm || !gpsEnabled -> p.accentCoral
                        state.satellitesUsed >= 6 -> p.accentEmerald
                        state.hasGpsFix -> p.accentGold
                        else -> p.textPrimary
                    },
                    onClick = {
                        if (!hasLocPerm) onRequestPermissions()
                        else if (!gpsEnabled) GoogleMapsHelper.openLocationSettings(context)
                        else recenterNonce++
                    }
                )
            }
        }

        // Actionable Permission / GPS-Off / Status Chip
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!settings.indoorSensorMode && !hasLocPerm) {
                Row(
                    modifier = Modifier
                        .liquidGlass(shape = RoundedCornerShape(18.dp), cornerRadius = 18.dp, elevation = 6.dp)
                        .clickable { onRequestPermissions() }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.GpsOff, null, tint = p.accentCoral, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(L.permMissingTitle(isFa), style = MaterialTheme.typography.labelMedium, color = p.textPrimary)
                }
            } else if (!settings.indoorSensorMode && !gpsEnabled) {
                Row(
                    modifier = Modifier
                        .liquidGlass(shape = RoundedCornerShape(18.dp), cornerRadius = 18.dp, elevation = 6.dp)
                        .clickable { GoogleMapsHelper.openLocationSettings(context) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.GpsOff, null, tint = p.accentGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${L.gpsOffTitle(isFa)} • ${L.gpsOffAction(isFa)}", style = MaterialTheme.typography.labelMedium, color = p.accentGold)
                }
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.obsidian.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isPaused -> p.accentGold
                                    isActive && (state.hasGpsFix || state.isIndoorMode) -> p.accentEmerald
                                    isActive -> p.accentGold
                                    else -> p.textMuted
                                }
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = buildString {
                            when {
                                state.status == TrackingStatus.AUTO_PAUSED -> append(L.autoPaused(isFa))
                                isPaused -> append(L.paused(isFa))
                                state.isIndoorMode -> append(L.indoorMode(isFa))
                                isActive && !state.hasGpsFix -> append(L.acquiringGps(isFa))
                                isActive -> append(L.liveGps(isFa))
                                else -> append(if (settings.indoorSensorMode) L.indoorMode(isFa) else L.openInGoogleMaps(isFa).let { if (isFa) "آماده ردیابی واقعی GPS" else "Ready for live GPS" })
                            }
                            if (state.satellitesUsed > 0) append(" • ${state.satellitesUsed}/${state.satellitesVisible} sat")
                            if (state.gpsAccuracyM > 0f && !state.isIndoorMode) append(" • ±${state.gpsAccuracyM.toInt()}m")
                            if (state.gpsConfidencePct > 0 && !state.isIndoorMode) append(" • ${state.gpsConfidencePct}%")
                            if (state.rejectedSpikes > 0 && !state.isIndoorMode) append(" • ${state.rejectedSpikes}✗")
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = p.textPrimary
                    )
                }
            }

            // Guided Interval Workout Phase Banner (RunnerUp-style)
            if (state.activeIntervalPresetId != null && state.intervalPhaseType != null && state.intervalRemainingSec > 0) {
                val phaseColor = when (state.intervalPhaseType) {
                    com.rsrunning.app.domain.IntervalPhaseType.HARD -> p.accentGold
                    com.rsrunning.app.domain.IntervalPhaseType.RECOVERY -> p.accentEmerald
                    else -> p.textSecondary
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(p.obsidian.copy(alpha = 0.85f))
                        .border(1.dp, phaseColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(phaseColor))
                    Text(
                        text = if (isFa) state.intervalLabelFa else state.intervalLabelEn,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = phaseColor
                    )
                    Text(
                        text = FormatUtils.formatDuration(state.intervalRemainingSec * 1000L),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = p.textPrimary
                    )
                    Text(
                        text = "\u2066${state.intervalStepIndex + 1}/${state.intervalTotalSteps}\u2069",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted
                    )
                }
            }
        }

        // Bottom Telemetry Deck
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 96.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = FormatUtils.formatDistance(state.distanceMeters, unit, 2),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp, fontWeight = FontWeight.Bold),
                color = p.textPrimary
            )
            Text(
                text = "${L.distance(isFa)} (${unit.distanceUnit})",
                style = MaterialTheme.typography.bodyLarge,
                color = p.textSecondary
            )

            Spacer(Modifier.height(16.dp))

            // Frosted Glass Telemetry Strip (Tap to toggle page)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp, tintAlphaBoost = 0.08f)
                    .clickable { altMetricsPage = !altMetricsPage }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!altMetricsPage) {
                    LiveMetricBadge(Icons.Rounded.Speed, FormatUtils.formatPaceWithUnit(state.avgPaceSecPerKm, unit), L.avgPace(isFa), Modifier.weight(1f), state.isPrPace)
                    LiveMetricBadge(Icons.Rounded.Timer, FormatUtils.formatDuration(state.movingDurationMs), L.duration(isFa), Modifier.weight(1f))
                    LiveMetricBadge(Icons.Rounded.LocalFireDepartment, "${state.caloriesKcal.toInt()} kcal", L.calories(isFa), Modifier.weight(1f))
                } else {
                    LiveMetricBadge(Icons.Rounded.Speed, "${state.cadenceSpm} spm", L.cadence(isFa), Modifier.weight(1f))
                    LiveMetricBadge(Icons.Rounded.GpsFixed, FormatUtils.formatElevation(state.elevationGainM, unit), L.elevGain(isFa), Modifier.weight(1f))
                    LiveMetricBadge(Icons.Rounded.EmojiEvents, "${state.steps}", L.steps(isFa), Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                GlassIconButton(
                    icon = Icons.Rounded.Flag,
                    contentDescription = "Lap",
                    size = 54.dp,
                    onClick = { if (!locked && isActive) onLap() }
                )
                GlassIconButton(
                    icon = if (!isActive || isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = "Start/Pause",
                    size = 74.dp,
                    isObsidian = true,
                    onClick = {
                        if (!locked) {
                            when {
                                !isActive -> {
                                    if (!settings.indoorSensorMode && !hasLocPerm) {
                                        onRequestPermissions()
                                    } else if (!settings.indoorSensorMode && !gpsEnabled) {
                                        GoogleMapsHelper.openLocationSettings(context)
                                    } else {
                                        onStart(state.activityType, settings.indoorSensorMode)
                                    }
                                }
                                isPaused -> onResume()
                                else -> onPause()
                            }
                        }
                    }
                )
                GlassIconButton(
                    icon = if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = "Lock",
                    size = 54.dp,
                    iconTint = if (locked) p.accentGold else p.textPrimary,
                    onClick = { locked = !locked }
                )
            }

            AnimatedVisibility(visible = isPaused && !locked) {
                Row(modifier = Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(p.obsidian)
                            .border(1.dp, p.accentEmerald.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                            .clickable { showSaveSheet = true }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Stop, null, tint = p.accentEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(L.finishAndSave(isFa), style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(1.dp, p.accentCoral.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                            .clickable { showDiscardDialog = true }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(L.discard(isFa), style = MaterialTheme.typography.titleMedium, color = p.accentCoral)
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = p.bgBottom,
            title = { Text(L.discard(isFa), color = p.textPrimary) },
            text = { Text(if (isFa) "این تمرین ذخیره نخواهد شد. مطمئن هستید؟" else "This unsaved session will be lost. Discard?", color = p.textSecondary) },
            confirmButton = {
                TextButton(onClick = { showDiscardDialog = false; onDiscard() }) {
                    Text(L.discard(isFa), color = p.accentCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text(L.cancel(isFa), color = p.textMuted) }
            }
        )
    }

    if (showSaveSheet) {
        SaveWorkoutSheet(
            settings = settings,
            state = state,
            gear = gear,
            onDismiss = { showSaveSheet = false },
            onDiscard = { showSaveSheet = false; showDiscardDialog = true },
            onSave = { title, notes, shoeId, effort ->
                showSaveSheet = false
                onSave(title, notes, shoeId, effort)
            }
        )
    }
}

@Composable
private fun LiveMetricBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    showPrDot: Boolean = false
) {
    val p = LocalRsPalette.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = p.textPrimary, modifier = Modifier.size(19.dp))
            }
            if (showPrDot) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).size(15.dp).clip(CircleShape).background(p.accentGold),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.EmojiEvents, null, tint = p.obsidian, modifier = Modifier.size(10.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted, maxLines = 1)
    }
}

@Composable
private fun SaveWorkoutSheet(
    settings: UserSettings,
    state: LiveTrackingState,
    gear: List<GearEntity>,
    onDismiss: () -> Unit,
    onDiscard: () -> Unit,
    onSave: (String, String, Long?, Int) -> Unit
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem
    var title by remember { mutableStateOf(state.activityType.label(isFa)) }
    var notes by remember { mutableStateOf("") }
    var selectedShoeId by remember { mutableStateOf(gear.firstOrNull { it.isDefault }?.id ?: gear.firstOrNull()?.id) }
    var effort by remember { mutableIntStateOf(3) }

    val fc = OutlinedTextFieldDefaults.colors(
        focusedTextColor = p.textPrimary,
        unfocusedTextColor = p.textPrimary,
        focusedLabelColor = p.accentGold,
        unfocusedLabelColor = p.textSecondary,
        focusedBorderColor = p.accentGold,
        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.bgBottom,
        contentColor = p.textPrimary
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(L.finishAndSave(isFa), style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
            Row(
                modifier = Modifier.fillMaxWidth().liquidGlass(shape = RoundedCornerShape(18.dp), cornerRadius = 18.dp, elevation = 2.dp).padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(FormatUtils.formatDistanceWithUnit(state.distanceMeters, unit), fontWeight = FontWeight.Bold, color = p.textPrimary)
                    Text(L.distance(isFa), style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(FormatUtils.formatDuration(state.movingDurationMs), fontWeight = FontWeight.Bold, color = p.textPrimary)
                    Text(L.duration(isFa), style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(FormatUtils.formatPaceWithUnit(state.avgPaceSecPerKm, unit), fontWeight = FontWeight.Bold, color = p.textPrimary)
                    Text(L.pace(isFa), style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
            }
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (isFa) "عنوان تمرین" else "Title") }, singleLine = true, colors = fc, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(if (isFa) "یادداشت‌ها" else "Notes") }, colors = fc, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isFa) "میزان فشار (۱-۵)" else "Effort (1-5)", color = p.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..5).forEach { lvl ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (effort == lvl) p.accentGold else Color.White.copy(alpha = 0.12f))
                                .clickable { effort = lvl },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$lvl", color = if (effort == lvl) p.obsidian else p.textPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onDiscard, modifier = Modifier.weight(1f)) {
                    Text(L.discard(isFa), color = p.accentCoral)
                }
                Button(
                    onClick = { onSave(title, notes, selectedShoeId, effort) },
                    colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.textPrimary),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1.6f)
                ) {
                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(L.saveLocally(isFa))
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
