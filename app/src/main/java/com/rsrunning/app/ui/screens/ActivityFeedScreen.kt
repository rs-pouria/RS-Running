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
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

@Composable
fun ActivityFeedScreen(
    settings: UserSettings,
    activities: List<ActivityEntity>,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onToggleLike: (ActivityEntity) -> Unit,
    onExportGpx: (ActivityEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onExportBackup: () -> Unit
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem
    var selectedFilter by remember { mutableStateOf<String>("ALL") }

    val filtered = remember(activities, selectedFilter) {
        if (selectedFilter == "ALL") activities
        else activities.filter { it.type == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header matching Dribbble Shot #2
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
                )
                Text(
                    text = if (isFa) "فید فعالیت‌ها" else "Activity Feed",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = p.textPrimary
                )
                GlassIconButton(
                    icon = Icons.Rounded.IosShare,
                    contentDescription = "Export Local Backup",
                    onClick = onExportBackup
                )
            }
        }

        // Filter Chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterGlassChip(
                        label = if (isFa) "همه (${activities.size})" else "All (${activities.size})",
                        selected = selectedFilter == "ALL",
                        onClick = { selectedFilter = "ALL" }
                    )
                }
                items(ActivityType.entries) { type ->
                    FilterGlassChip(
                        label = type.label(isFa),
                        selected = selectedFilter == type.id,
                        onClick = { selectedFilter = type.id }
                    )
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
                    Text(
                        text = if (isFa) "هنوز تمرینی ثبت نشده" else "No activities yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = p.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isFa) "از تب ردیابی اولین پیاده‌روی یا دویدن خود را شروع کنید." else "Open the Track tab to log your first GPS session locally.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textMuted
                    )
                }
            }
        }

        // Rich Feed Cards matching Dribbble Reference #2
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
                // Card Top Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(p.obsidian)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = activityIcon(type),
                            contentDescription = type.label(isFa),
                            tint = p.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = settings.userName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = p.textPrimary
                            )
                            if (act.isPersonalRecord) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "PR",
                                    tint = p.accentGold,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (act.isSample) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isFa) "نمونه" else "Sample",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.textMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${FormatUtils.relativeTime(act.startTimeMs, isFa)}  •  ${type.label(isFa)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textMuted
                        )
                    }
                    Box {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Options",
                            tint = p.textSecondary,
                            modifier = Modifier
                                .size(26.dp)
                                .clickable { menuOpen = true }
                        )
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isFa) "خروجی GPX" else "Export GPX") },
                                leadingIcon = { Icon(Icons.Rounded.IosShare, null) },
                                onClick = {
                                    menuOpen = false
                                    onExportGpx(act)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isFa) "حذف فعالیت" else "Delete") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                onClick = {
                                    menuOpen = false
                                    onDelete(act.id)
                                }
                            )
                        }
                    }
                }

                // Activity Title
                Text(
                    text = act.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Map Preview + Stacked Metric Pills (signature shot #2 layout!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StylizedRoutePreview(
                        points = route,
                        modifier = Modifier
                            .weight(1.35f)
                            .height(164.dp),
                        cornerRadius = 18.dp
                    )
                    Column(
                        modifier = Modifier.weight(0.9f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassMetricPill(
                            value = FormatUtils.formatDistanceWithUnit(act.distanceMeters, unit, 2),
                            label = if (isFa) "مسافت" else "Distance",
                            modifier = Modifier.fillMaxWidth()
                        )
                        GlassMetricPill(
                            value = FormatUtils.formatDuration(act.movingDurationMs),
                            label = if (isFa) "زمان" else "Duration",
                            modifier = Modifier.fillMaxWidth()
                        )
                        GlassMetricPill(
                            value = FormatUtils.formatPaceWithUnit(act.avgPaceSecPerKm, unit),
                            label = if (isFa) "پیس" else "Pace",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Elevation Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Terrain,
                            contentDescription = null,
                            tint = p.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isFa) "ارتفاع: ${FormatUtils.formatElevation(act.elevationGainM, unit)}"
                            else "Elevation: ${FormatUtils.formatElevation(act.elevationGainM, unit)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.textSecondary
                        )
                    }
                    Text(
                        text = FormatUtils.formatCalories(act.caloriesKcal),
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textMuted
                    )
                }

                // Divider line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                )

                // Footer interaction bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onToggleLike(act) }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ThumbUp,
                                contentDescription = "Kudos",
                                tint = if (act.liked) p.accentGold else p.textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${act.likesCount}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.textSecondary
                            )
                        }
                        if (act.avgCadenceSpm > 0) {
                            Text(
                                text = "${act.avgCadenceSpm} spm",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted
                            )
                        }
                    }
                    Icon(
                        imageVector = if (act.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (act.liked) p.accentCoral else p.textSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onToggleLike(act) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = LocalRsPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) p.obsidian else Color.White.copy(alpha = 0.12f))
            .border(
                1.dp,
                if (selected) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.18f),
                RoundedCornerShape(20.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = p.textPrimary
        )
    }
}
