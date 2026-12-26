package com.rsrunning.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.data.SplitEntity
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.RouteLatLon
import com.rsrunning.app.ui.components.GlassIconButton
import com.rsrunning.app.ui.components.GlassMetricPill
import com.rsrunning.app.ui.components.RealInteractiveMap
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils
import com.rsrunning.app.util.GoogleMapsHelper
import com.rsrunning.app.util.L
import kotlinx.coroutines.delay

@Composable
fun ActivityDetailScreen(
    activity: ActivityEntity,
    splits: List<SplitEntity>,
    settings: UserSettings,
    onBack: () -> Unit,
    onShareCard: () -> Unit,
    onExportGpx: () -> Unit,
    onUpdateMeta: (title: String, notes: String) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem
    val type = ActivityType.fromId(activity.type)
    val route = remember(activity.routeJson) { FormatUtils.decodeRoute(activity.routeJson) }

    var replayFraction by remember { mutableFloatStateOf(1f) }
    var playingReplay by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(playingReplay) {
        if (playingReplay) {
            if (replayFraction >= 0.99f) replayFraction = 0.05f
            while (playingReplay && replayFraction < 1f) {
                delay(40L)
                replayFraction = (replayFraction + 0.015f).coerceAtMost(1f)
            }
            playingReplay = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 64.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Text(type.label(isFa), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassIconButton(Icons.Rounded.Edit, L.edit(isFa), { showEditDialog = true }, size = 38.dp)
                    GlassIconButton(Icons.Rounded.DeleteOutline, L.delete(isFa), { showDeleteDialog = true }, size = 38.dp, iconTint = p.accentCoral)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(activity.title, style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                    if (activity.isPersonalRecord) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Rounded.EmojiEvents, "PR", tint = p.accentGold, modifier = Modifier.size(22.dp))
                    }
                }
                Text(FormatUtils.relativeTime(activity.startTimeMs, isFa), style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                if (activity.notes.isNotBlank()) {
                    Text(activity.notes, style = MaterialTheme.typography.bodyLarge, color = p.textSecondary, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }

        // REAL Interactive Street Map + Replay Scrubber + Open in Google Maps!
        if (route.size >= 2) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(20.dp))
                    ) {
                        RealInteractiveMap(
                            routePoints = route,
                            currentLat = null,
                            currentLon = null,
                            glassTheme = settings.glassTheme,
                            mapStyle = settings.mapStyle,
                            followUser = false,
                            interactive = true,
                            replayFraction = replayFraction,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        GlassIconButton(
                            icon = if (playingReplay) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Replay",
                            size = 38.dp,
                            isObsidian = true,
                            onClick = { playingReplay = !playingReplay }
                        )
                        Spacer(Modifier.width(10.dp))
                        Slider(
                            value = replayFraction,
                            onValueChange = { playingReplay = false; replayFraction = it },
                            valueRange = 0.05f..1f,
                            colors = SliderDefaults.colors(thumbColor = p.textPrimary, activeTrackColor = p.accentGold, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Action Bar: Share PNG Card / Open in Google Maps / Export GPX
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onShareCard,
                    colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.textPrimary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, tint = p.accentGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(L.shareCard(isFa), fontSize = 12.sp, maxLines = 1)
                }
                if (route.isNotEmpty()) {
                    Button(
                        onClick = { GoogleMapsHelper.openRouteInGoogleMaps(context, route, activity.title) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f), contentColor = p.textPrimary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Map, null, tint = p.accentEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(L.openInGoogleMaps(isFa), fontSize = 12.sp, maxLines = 1)
                    }
                }
                Button(
                    onClick = onExportGpx,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f), contentColor = p.textPrimary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.IosShare, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("GPX", fontSize = 12.sp, maxLines = 1)
                }
            }
        }

        // Hero Stats Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricPill(FormatUtils.formatDistanceWithUnit(activity.distanceMeters, unit, 2), L.distance(isFa), Modifier.weight(1f))
                    GlassMetricPill(FormatUtils.formatDuration(activity.movingDurationMs), L.movingTime(isFa), Modifier.weight(1f))
                    GlassMetricPill(FormatUtils.formatPaceWithUnit(activity.avgPaceSecPerKm, unit), L.avgPace(isFa), Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricPill(FormatUtils.formatElevation(activity.elevationGainM, unit), L.elevGain(isFa), Modifier.weight(1f))
                    GlassMetricPill("${activity.caloriesKcal.toInt()} kcal", L.calories(isFa), Modifier.weight(1f))
                    GlassMetricPill(if (activity.avgCadenceSpm > 0) "${activity.avgCadenceSpm} spm" else "--", L.cadence(isFa), Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricPill(FormatUtils.formatPaceWithUnit(activity.bestPaceSecPerKm, unit), L.bestPace(isFa), Modifier.weight(1f))
                    GlassMetricPill(if (activity.steps > 0) "${activity.steps}" else "--", L.steps(isFa), Modifier.weight(1f))
                    GlassMetricPill(if (activity.strideLengthM > 0.2) String.format("%.2f m", activity.strideLengthM) else "--", L.stride(isFa), Modifier.weight(1f))
                }
            }
        }

        if (route.size >= 4) {
            item {
                ProfileAreaChart(
                    values = route.map { it.altM },
                    title = L.elevationProfile(isFa),
                    lineColor = p.accentGold,
                    unitLabel = unit.elevUnit
                )
            }
            val validPaces = route.mapNotNull { it.paceSecPerKm.takeIf { v -> v in 120.0..1200.0 } }
            if (validPaces.size >= 4) {
                item {
                    ProfileAreaChart(
                        values = validPaces.map { 60_000.0 / it }, // speed-like visual (higher = faster)
                        title = L.paceProfile(isFa),
                        lineColor = p.accentEmerald,
                        unitLabel = "km/h"
                    )
                }
            }
        }

        if (splits.isNotEmpty()) {
            item {
                val fastestPace = splits.minOf { it.paceSecPerKm }.coerceAtLeast(1.0)
                val slowestPace = splits.maxOf { it.paceSecPerKm }.coerceAtLeast(fastestPace + 10.0)
                Column(
                    modifier = Modifier.fillMaxWidth().liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(L.splitsBreakdown(isFa), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    splits.forEach { sp ->
                        val isFastest = sp.paceSecPerKm <= fastestPace + 0.5
                        val speedRatio = (1f - ((sp.paceSecPerKm - fastestPace) / (slowestPace - fastestPace)).toFloat()).coerceIn(0.28f, 1f)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(26.dp).clip(CircleShape).background(if (isFastest) p.accentGold else Color.White.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${sp.splitIndex}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isFastest) p.obsidian else p.textPrimary)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(FormatUtils.formatPaceWithUnit(sp.paceSecPerKm, unit), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = if (isFastest) p.accentGold else p.textPrimary, modifier = Modifier.width(78.dp))
                            Box(modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.10f))) {
                                Box(modifier = Modifier.fillMaxWidth(speedRatio).height(10.dp).clip(RoundedCornerShape(5.dp)).background(if (isFastest) p.accentGold else Color.White.copy(alpha = 0.72f)))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(FormatUtils.formatElevation(sp.elevationDiffM, unit), style = MaterialTheme.typography.labelSmall, color = p.textMuted, modifier = Modifier.width(42.dp))
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var title by remember { mutableStateOf(activity.title) }
        var notes by remember { mutableStateOf(activity.notes) }
        val fc = OutlinedTextFieldDefaults.colors(
            focusedTextColor = p.textPrimary, unfocusedTextColor = p.textPrimary,
            focusedLabelColor = p.accentGold, unfocusedLabelColor = p.textSecondary,
            focusedBorderColor = p.accentGold, unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
        )
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = p.bgBottom,
            title = { Text(L.edit(isFa), color = p.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (isFa) "عنوان" else "Title") }, singleLine = true, colors = fc)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(if (isFa) "یادداشت" else "Notes") }, colors = fc)
                }
            },
            confirmButton = {
                TextButton(onClick = { onUpdateMeta(title, notes); showEditDialog = false }) {
                    Text(L.save(isFa), color = p.accentGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(L.cancel(isFa), color = p.textMuted) }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = p.bgBottom,
            title = { Text(L.confirmDeleteTitle(isFa), color = p.textPrimary) },
            text = { Text(L.confirmDeleteBody(isFa), color = p.textSecondary) },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; onDelete() }) {
                    Text(L.delete(isFa), color = p.accentCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(L.cancel(isFa), color = p.textMuted) }
            }
        )
    }
}

@Composable
private fun ProfileAreaChart(
    values: List<Double>,
    title: String,
    lineColor: Color,
    unitLabel: String
) {
    val p = LocalRsPalette.current
    val minVal = values.minOrNull() ?: 0.0
    val maxVal = values.maxOrNull() ?: 1.0
    Column(
        modifier = Modifier.fillMaxWidth().liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
            Text("${minVal.toInt()}–${maxVal.toInt()} $unitLabel", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
            val span = (maxVal - minVal).coerceAtLeast(1.0)
            val w = size.width
            val h = size.height
            val stepX = w / (values.size - 1).coerceAtLeast(1)
            val strokePath = Path()
            val fillPath = Path()
            values.forEachIndexed { idx, v ->
                val x = idx * stepX
                val y = h - (((v - minVal) / span).toFloat() * (h * 0.80f)) - h * 0.08f
                if (idx == 0) {
                    strokePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    strokePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()
            drawPath(fillPath, brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.34f), Color.Transparent)))
            drawPath(strokePath, color = lineColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, h - 1f), Offset(w, h - 1f), strokeWidth = 1f)
        }
    }
}
