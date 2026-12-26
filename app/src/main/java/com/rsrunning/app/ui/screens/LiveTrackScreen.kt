package com.rsrunning.app.ui.screens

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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.data.GearEntity
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.LiveTrackingState
import com.rsrunning.app.domain.TrackingStatus
import com.rsrunning.app.ui.components.GlassIconButton
import com.rsrunning.app.ui.components.LiveCompassMapCanvas
import com.rsrunning.app.ui.components.activityIcon
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils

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
    onSave: (title: String, notes: String, shoeId: Long?, effort: Int) -> Unit,
    onDiscard: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem

    var locked by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }
    var altMetricsPage by remember { mutableStateOf(false) }
    var showSaveSheet by remember { mutableStateOf(false) }

    val isActive = state.status != TrackingStatus.IDLE
    val isPaused = state.status == TrackingStatus.PAUSED || state.status == TrackingStatus.AUTO_PAUSED

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed atmospheric map canvas + signature compass puck (Reference Shot #3!)
        LiveCompassMapCanvas(
            points = state.routePoints,
            headingDeg = state.headingDeg,
            modifier = Modifier.fillMaxSize()
        )

        // Top Floating Liquid Glass Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Weather / Temp Glass Chip
            Row(
                modifier = Modifier
                    .liquidGlass(shape = RoundedCornerShape(22.dp), cornerRadius = 22.dp, elevation = 4.dp)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = p.textPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "${state.weatherTempC}°",
                    style = MaterialTheme.typography.titleMedium,
                    color = p.textPrimary
                )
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
                    Icon(
                        imageVector = activityIcon(state.activityType),
                        contentDescription = null,
                        tint = p.textPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = state.activityType.label(isFa),
                        style = MaterialTheme.typography.titleMedium,
                        color = p.textPrimary
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = p.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                    ActivityType.entries.forEach { t ->
                        DropdownMenuItem(
                            text = { Text(t.label(isFa)) },
                            leadingIcon = { Icon(activityIcon(t), null) },
                            onClick = {
                                typeMenu = false
                                onSelectType(t)
                            }
                        )
                    }
                }
            }

            // Re-center / GNSS Signal Chip
            GlassIconButton(
                icon = if (state.satellitesUsed > 0) Icons.Rounded.GpsFixed else Icons.Rounded.NearMe,
                contentDescription = "GPS Signal",
                size = 42.dp,
                iconTint = when {
                    state.satellitesUsed >= 6 -> p.accentEmerald
                    state.satellitesUsed > 0 -> p.accentGold
                    else -> p.textPrimary
                },
                onClick = { onRequestPermissions() }
            )
        }

        // Subtle live status chip below top bar when active or simulated
        if (isActive || settings.demoModeEnabled) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 66.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.28f))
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
                                isActive -> p.accentEmerald
                                else -> p.textMuted
                            }
                        )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = buildString {
                        if (isPaused) append(if (isFa) "متوقف" else "PAUSED")
                        else if (isActive) append(if (isFa) "در حال ردیابی" else "LIVE GPS")
                        else append(if (isFa) "حالت دمو فعال" else "DEMO READY")
                        if (state.isSimulated) append(if (isFa) " • شبیه‌سازی" else " • SIM")
                        if (state.satellitesUsed > 0) append(" • ${state.satellitesUsed} sat")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = p.textPrimary
                )
            }
        }

        // Lower Telemetry Deck anchored cleanly above floating nav bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 96.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Huge centered Distance Hero readout (Reference Shot #3!)
            Text(
                text = FormatUtils.formatDistance(state.distanceMeters, unit, 2),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.5).sp
                ),
                color = p.textPrimary
            )
            Text(
                text = if (isFa) "مسافت (${unit.distanceUnit})" else "Distance (${unit.distanceUnit})",
                style = MaterialTheme.typography.bodyLarge,
                color = p.textSecondary
            )

            Spacer(Modifier.height(20.dp))

            // Frosted Glass Telemetry Strip (Tap to toggle Pace/Duration/Cal vs Cadence/Elev/Steps!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintAlphaBoost = 0.06f,
                        elevation = 10.dp
                    )
                    .clickable { altMetricsPage = !altMetricsPage }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!altMetricsPage) {
                    LiveMetricBadge(
                        icon = Icons.Rounded.Speed,
                        value = FormatUtils.formatPaceWithUnit(state.avgPaceSecPerKm, unit),
                        label = if (isFa) "میانگین پیس" else "Avg Pace",
                        showPrDot = state.isPrPace,
                        modifier = Modifier.weight(1f)
                    )
                    LiveMetricBadge(
                        icon = Icons.Rounded.Timer,
                        value = FormatUtils.formatDuration(state.movingDurationMs),
                        label = if (isFa) "مدت" else "Duration",
                        modifier = Modifier.weight(1f)
                    )
                    LiveMetricBadge(
                        icon = Icons.Rounded.LocalFireDepartment,
                        value = "${state.caloriesKcal.toInt()} kcal",
                        label = if (isFa) "کالری" else "Calories",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LiveMetricBadge(
                        icon = Icons.Rounded.Speed,
                        value = "${state.cadenceSpm} spm",
                        label = if (isFa) "کادنس" else "Cadence",
                        modifier = Modifier.weight(1f)
                    )
                    LiveMetricBadge(
                        icon = Icons.Rounded.Flag,
                        value = FormatUtils.formatElevation(state.elevationGainM, unit),
                        label = if (isFa) "صعود" else "Elevation",
                        modifier = Modifier.weight(1f)
                    )
                    LiveMetricBadge(
                        icon = Icons.Rounded.EmojiEvents,
                        value = "${state.steps}",
                        label = if (isFa) "قدم‌ها" else "Steps",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Primary Tactile Control Buttons (Lap / Play-Pause / Lock)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                GlassIconButton(
                    icon = Icons.Rounded.Flag,
                    contentDescription = "Lap",
                    size = 54.dp,
                    onClick = {
                        if (!locked && isActive) onLap()
                    }
                )

                // Hero Obsidian Play / Pause Button
                GlassIconButton(
                    icon = when {
                        !isActive -> Icons.Rounded.PlayArrow
                        isPaused -> Icons.Rounded.PlayArrow
                        else -> Icons.Rounded.Pause
                    },
                    contentDescription = "Start/Pause",
                    size = 74.dp,
                    isObsidian = true,
                    onClick = {
                        if (!locked) {
                            when {
                                !isActive -> {
                                    onRequestPermissions()
                                    onStart(state.activityType, settings.demoModeEnabled)
                                }
                                isPaused -> onResume()
                                else -> onPause()
                            }
                        }
                    }
                )

                GlassIconButton(
                    icon = if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = "Screen Lock",
                    size = 54.dp,
                    iconTint = if (locked) p.accentGold else p.textPrimary,
                    onClick = { locked = !locked }
                )
            }

            // Finish & Save pill shown neatly when paused
            AnimatedVisibility(visible = isPaused && !locked) {
                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(p.obsidian)
                            .border(1.dp, p.accentEmerald.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                            .clickable { showSaveSheet = true }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Stop, null, tint = p.accentEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isFa) "پایان و ذخیره" else "Finish & Save",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.textPrimary
                        )
                    }
                }
            }
        }
    }

    if (showSaveSheet) {
        SaveWorkoutSheet(
            settings = settings,
            state = state,
            gear = gear,
            onDismiss = { showSaveSheet = false },
            onDiscard = {
                showSaveSheet = false
                onDiscard()
            },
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
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(p.accentGold),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.EmojiEvents, null, tint = p.obsidian, modifier = Modifier.size(10.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = p.textPrimary,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = p.textMuted,
            maxLines = 1
        )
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
    var title by remember { mutableStateOf("${state.activityType.label(isFa)} Session") }
    var notes by remember { mutableStateOf("") }
    var selectedShoeId by remember { mutableStateOf(gear.firstOrNull { it.isDefault }?.id ?: gear.firstOrNull()?.id) }
    var effort by remember { mutableIntStateOf(3) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.bgBottom,
        contentColor = p.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isFa) "ذخیره تمرین" else "Save Workout",
                style = MaterialTheme.typography.headlineMedium,
                color = p.textPrimary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(18.dp), cornerRadius = 18.dp, elevation = 2.dp)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(FormatUtils.formatDistanceWithUnit(state.distanceMeters, unit), fontWeight = FontWeight.Bold, color = p.textPrimary)
                    Text(if (isFa) "مسافت" else "Distance", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(FormatUtils.formatDuration(state.movingDurationMs), fontWeight = FontWeight.Bold, color = p.textPrimary)
                    Text(if (isFa) "زمان" else "Time", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(FormatUtils.formatPaceWithUnit(state.avgPaceSecPerKm, unit), fontWeight = FontWeight.Bold, color = p.textPrimary)
                    Text(if (isFa) "پیس" else "Pace", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (isFa) "عنوان تمرین" else "Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = p.textPrimary,
                    unfocusedTextColor = p.textPrimary,
                    focusedBorderColor = p.textPrimary,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                )
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(if (isFa) "یادداشت‌ها" else "Notes") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = p.textPrimary,
                    unfocusedTextColor = p.textPrimary,
                    focusedBorderColor = p.textPrimary,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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
                            Text(
                                text = "$lvl",
                                color = if (effort == lvl) p.obsidian else p.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDiscard,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isFa) "دور انداختن" else "Discard", color = p.accentCoral)
                }
                Button(
                    onClick = { onSave(title, notes, selectedShoeId, effort) },
                    colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.textPrimary),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.weight(1.6f)
                ) {
                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isFa) "ذخیره محلی" else "Save Locally")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
