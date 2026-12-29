package com.rsrunning.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.ui.components.GlassIconButton
import com.rsrunning.app.ui.components.GlassMetricPill
import com.rsrunning.app.ui.components.StylizedRoutePreview
import com.rsrunning.app.ui.components.activityIcon
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils
import com.rsrunning.app.util.L

@Composable
fun ActivityFeedScreen(
    settings: UserSettings,
    activities: List<ActivityEntity>,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onToggleLike: (ActivityEntity) -> Unit,
    onShareCard: (ActivityEntity) -> Unit,
    onExportGpx: (ActivityEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onImportGpx: () -> Unit,
    onExportBackup: () -> Unit
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem
    var selectedFilter by remember { mutableStateOf("ALL") }
    var deleteCandidate by remember { mutableStateOf<ActivityEntity?>(null) }

    val filtered = remember(activities, selectedFilter) {
        if (selectedFilter == "ALL") activities else activities.filter { it.type == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 136.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Text(L.activityFeed(isFa), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = p.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassIconButton(Icons.Rounded.FileOpen, if (isFa) "ورود GPX" else "Import GPX", onImportGpx, size = 40.dp)
                    GlassIconButton(Icons.Rounded.IosShare, L.backupJson(isFa), onExportBackup, size = 40.dp)
                }
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterGlassChip(L.all(activities.size, isFa), selectedFilter == "ALL") { selectedFilter = "ALL" }
                }
                items(ActivityType.entries) { type ->
                    FilterGlassChip(type.label(isFa), selectedFilter == type.id) { selectedFilter = type.id }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(L.noWorkoutsTitle(isFa), style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(L.noWorkoutsBody(isFa), style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                }
            }
        }

        items(filtered, key = { it.id }) { act ->
            val type = ActivityType.fromId(act.type)
            val route = remember(act.routeJson) { FormatUtils.decodeRoute(act.routeJson) }
            var menuOpen by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp, elevation = 10.dp)
                    .clickable { onOpenDetail(act.id) }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(p.obsidian).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(activityIcon(type), type.label(isFa), tint = p.textPrimary, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(settings.displayName(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = p.textPrimary)
                            if (act.isPersonalRecord) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.EmojiEvents, "PR", tint = p.accentGold, modifier = Modifier.size(15.dp))
                            }
                        }
                        Text("${FormatUtils.relativeTime(act.startTimeMs, isFa)}  •  ${type.label(isFa)}", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    }
                    Box {
                        Icon(Icons.Rounded.MoreHoriz, "Options", tint = p.textSecondary, modifier = Modifier.size(26.dp).clickable { menuOpen = true })
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = p.bgBottom) {
                            DropdownMenuItem(
                                text = { Text(L.shareCard(isFa), color = p.textPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Share, null, tint = p.accentGold) },
                                onClick = { menuOpen = false; onShareCard(act) }
                            )
                            DropdownMenuItem(
                                text = { Text(L.exportGpx(isFa), color = p.textPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.IosShare, null, tint = p.textSecondary) },
                                onClick = { menuOpen = false; onExportGpx(act) }
                            )
                            DropdownMenuItem(
                                text = { Text(L.delete(isFa), color = p.accentCoral) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = p.accentCoral) },
                                onClick = { menuOpen = false; deleteCandidate = act }
                            )
                        }
                    }
                }

                Text(act.title, style = MaterialTheme.typography.titleLarge, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    StylizedRoutePreview(route, Modifier.weight(1.35f).height(158.dp), cornerRadius = 18.dp)
                    Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassMetricPill(FormatUtils.formatDistanceWithUnit(act.distanceMeters, unit, 2), L.distance(isFa), Modifier.fillMaxWidth())
                        GlassMetricPill(FormatUtils.formatDuration(act.movingDurationMs), L.duration(isFa), Modifier.fillMaxWidth())
                        GlassMetricPill(FormatUtils.formatPaceWithUnit(act.avgPaceSecPerKm, unit), L.pace(isFa), Modifier.fillMaxWidth())
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Terrain, null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("${L.elevation(isFa)}: ${FormatUtils.formatElevation(act.elevationGainM, unit)}", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(FormatUtils.formatCalories(act.caloriesKcal), style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                        Icon(
                            if (act.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            "Favorite",
                            tint = if (act.liked) p.accentCoral else p.textSecondary,
                            modifier = Modifier.size(20.dp).clickable { onToggleLike(act) }
                        )
                    }
                }
            }
        }
    }

    deleteCandidate?.let { victim ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = p.bgBottom,
            title = { Text(L.confirmDeleteTitle(isFa), color = p.textPrimary) },
            text = { Text(L.confirmDeleteBody(isFa), color = p.textSecondary) },
            confirmButton = {
                TextButton(onClick = { onDelete(victim.id); deleteCandidate = null }) {
                    Text(L.delete(isFa), color = p.accentCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text(L.cancel(isFa), color = p.textMuted) }
            }
        )
    }
}

@Composable
private fun FilterGlassChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalRsPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) p.obsidian else Color.White.copy(alpha = 0.12f))
            .border(1.dp, if (selected) p.accentGold.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal), color = p.textPrimary)
    }
}
