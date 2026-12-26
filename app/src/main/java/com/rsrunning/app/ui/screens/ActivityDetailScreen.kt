package com.rsrunning.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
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
import com.rsrunning.app.ui.components.StylizedRoutePreview
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils
import kotlinx.coroutines.delay

@Composable
fun ActivityDetailScreen(
    activity: ActivityEntity,
    splits: List<SplitEntity>,
    settings: UserSettings,
    onBack: () -> Unit,
    onExportGpx: () -> Unit,
    onDelete: () -> Unit
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem
    val type = ActivityType.fromId(activity.type)
    val route = remember(activity.routeJson) { FormatUtils.decodeRoute(activity.routeJson) }

    var replayFraction by remember { mutableFloatStateOf(1f) }
    var playingReplay by remember { mutableStateOf(false) }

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
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 60.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Text(
                    text = type.label(isFa),
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton(Icons.Rounded.IosShare, "Export GPX", onExportGpx, size = 40.dp)
                    GlassIconButton(Icons.Rounded.DeleteOutline, "Delete", onDelete, size = 40.dp, iconTint = p.accentCoral)
                }
            }
        }

        // Title & PR banner
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = activity.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = p.textPrimary
                    )
                    if (activity.isPersonalRecord) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Rounded.EmojiEvents, "PR", tint = p.accentGold, modifier = Modifier.size(22.dp))
                    }
                }
                Text(
                    text = FormatUtils.relativeTime(activity.startTimeMs, isFa),
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textMuted
                )
                if (activity.notes.isNotBlank()) {
                    Text(
                        text = activity.notes,
                        style = MaterialTheme.typography.bodyLarge,
                        color = p.textSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        // Interactive Route Map + Replay Scrubber
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StylizedRoutePreview(
                    points = route,
                    replayFraction = replayFraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    cornerRadius = 20.dp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = if (playingReplay) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Replay Route",
                        size = 38.dp,
                        isObsidian = true,
                        onClick = { playingReplay = !playingReplay }
                    )
                    Spacer(Modifier.width(10.dp))
                    Slider(
                        value = replayFraction,
                        onValueChange = {
                            playingReplay = false
                            replayFraction = it
                        },
                        valueRange = 0.05f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = p.textPrimary,
                            activeTrackColor = p.accentGold,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Hero Stats Grid (2 rows x 3 cols)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricPill(
                        value = FormatUtils.formatDistanceWithUnit(activity.distanceMeters, unit, 2),
                        label = if (isFa) "مسافت" else "Distance",
                        modifier = Modifier.weight(1f)
                    )
                    GlassMetricPill(
                        value = FormatUtils.formatDuration(activity.movingDurationMs),
                        label = if (isFa) "زمان حرکت" else "Moving Time",
                        modifier = Modifier.weight(1f)
                    )
                    GlassMetricPill(
                        value = FormatUtils.formatPaceWithUnit(activity.avgPaceSecPerKm, unit),
                        label = if (isFa) "میانگین پیس" else "Avg Pace",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricPill(
                        value = FormatUtils.formatElevation(activity.elevationGainM, unit),
                        label = if (isFa) "صعود" else "Elev Gain",
                        modifier = Modifier.weight(1f)
                    )
                    GlassMetricPill(
                        value = "${activity.caloriesKcal.toInt()} kcal",
                        label = if (isFa) "کالری" else "Calories",
                        modifier = Modifier.weight(1f)
                    )
                    GlassMetricPill(
                        value = if (activity.avgCadenceSpm > 0) "${activity.avgCadenceSpm} spm" else "--",
                        label = if (isFa) "کادنس" else "Cadence",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricPill(
                        value = FormatUtils.formatPaceWithUnit(activity.bestPaceSecPerKm, unit),
                        label = if (isFa) "بهترین پیس" else "Best Pace",
                        modifier = Modifier.weight(1f)
                    )
                    GlassMetricPill(
                        value = if (activity.steps > 0) "${activity.steps}" else "--",
                        label = if (isFa) "قدم‌ها" else "Steps",
                        modifier = Modifier.weight(1f)
                    )
                    GlassMetricPill(
                        value = if (activity.strideLengthM > 0.2) String.format("%.2f m", activity.strideLengthM) else "--",
                        label = if (isFa) "طول گام" else "Stride",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Elevation Profile Chart
        if (route.size >= 4) {
            item {
                ElevationAreaChart(
                    points = route,
                    title = if (isFa) "نمودار ارتفاع مسیر" else "Elevation Profile",
                    lineColor = p.accentGold
                )
            }
        }

        // Splits Breakdown Table
        if (splits.isNotEmpty()) {
            item {
                val fastestPace = splits.minOf { it.paceSecPerKm }.coerceAtLeast(1.0)
                val slowestPace = splits.maxOf { it.paceSecPerKm }.coerceAtLeast(fastestPace + 10.0)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isFa) "جدول اسپلیت‌ها" else "Splits Breakdown",
                        style = MaterialTheme.typography.titleLarge,
                        color = p.textPrimary
                    )
                    splits.forEach { sp ->
                        val isFastest = sp.paceSecPerKm <= fastestPace + 0.5
                        val speedRatio = (1f - ((sp.paceSecPerKm - fastestPace) / (slowestPace - fastestPace)).toFloat())
                            .coerceIn(0.28f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (isFastest) p.accentGold else Color.White.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${sp.splitIndex}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFastest) p.obsidian else p.textPrimary
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = FormatUtils.formatPaceWithUnit(sp.paceSecPerKm, unit),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isFastest) p.accentGold else p.textPrimary,
                                modifier = Modifier.width(74.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(speedRatio)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (isFastest) p.accentGold else Color.White.copy(alpha = 0.72f))
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = FormatUtils.formatElevation(sp.elevationDiffM, unit),
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textMuted,
                                modifier = Modifier.width(42.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ElevationAreaChart(
    points: List<RouteLatLon>,
    title: String,
    lineColor: Color
) {
    val p = LocalRsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val minAlt = points.minOf { it.altM }
            val maxAlt = points.maxOf { it.altM }
            val span = (maxAlt - minAlt).coerceAtLeast(1.0)
            val w = size.width
            val h = size.height
            val stepX = w / (points.size - 1).coerceAtLeast(1)

            val strokePath = Path()
            val fillPath = Path()
            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val y = h - (((pt.altM - minAlt) / span).toFloat() * (h * 0.80f)) - h * 0.08f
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

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.34f), Color.Transparent))
            )
            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Subtle baseline
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, h - 1f),
                end = Offset(w, h - 1f),
                strokeWidth = 1f
            )
        }
    }
}
