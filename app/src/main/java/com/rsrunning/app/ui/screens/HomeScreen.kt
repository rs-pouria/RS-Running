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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.data.ActivityEntity
import com.rsrunning.app.data.AppNotificationEntity
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.domain.DashboardStats
import com.rsrunning.app.ui.components.GlassIconButton
import com.rsrunning.app.ui.components.LiquidProgressRing
import com.rsrunning.app.ui.components.WeeklySparkBarChart
import com.rsrunning.app.ui.components.activityIcon
import com.rsrunning.app.ui.theme.HeadlineItalicStyle
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils
import java.util.Calendar

@Composable
fun HomeScreen(
    settings: UserSettings,
    stats: DashboardStats,
    activities: List<ActivityEntity>,
    notifications: List<AppNotificationEntity>,
    unreadCount: Int,
    onStartQuickTrack: () -> Unit,
    onOpenActivityFeed: () -> Unit,
    onOpenActivityDetail: (Long) -> Unit,
    onOpenProfile: () -> Unit,
    onMarkNotificationsRead: () -> Unit
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem
    var searchQuery by remember { mutableStateOf("") }
    var showNotifications by remember { mutableStateOf(false) }

    val filtered = remember(activities, searchQuery) {
        if (searchQuery.isBlank()) activities.take(6)
        else activities.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.type.contains(searchQuery, ignoreCase = true) ||
                it.notes.contains(searchQuery, ignoreCase = true)
        }
    }

    val dayLabels = if (isFa) listOf("د", "س", "چ", "پ", "ج", "ش", "ی") else listOf("M", "T", "W", "T", "F", "S", "S")
    val calDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    val todayIdx = (calDow + 5) % 7

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Greeting Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Monochrome glass avatar circle
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .liquidGlass(shape = CircleShape, cornerRadius = 23.dp, elevation = 4.dp)
                        .clickable { onOpenProfile() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = settings.userName.take(2).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = p.textPrimary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFa) "سلام، ${settings.userName}" else "Hello, ${settings.userName}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = p.accentGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (isFa) "پیشرفت: ${stats.progressPercent}%" else "Progress: ${stats.progressPercent}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.textSecondary
                        )
                    }
                }
                GlassIconButton(
                    icon = Icons.Rounded.NotificationsNone,
                    contentDescription = "Notifications",
                    badgeDot = unreadCount > 0,
                    onClick = {
                        showNotifications = true
                        onMarkNotificationsRead()
                    }
                )
            }
        }

        // Editorial Headline + Obsidian '+' FAB
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFa) "آماده‌ای" else "Preparing",
                        style = MaterialTheme.typography.headlineLarge,
                        color = p.textPrimary
                    )
                    Text(
                        text = if (isFa) "برای حرکت بزرگ؟" else "for the big move.",
                        style = HeadlineItalicStyle,
                        color = p.textPrimary
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Start Workout",
                    size = 54.dp,
                    isObsidian = true,
                    onClick = onStartQuickTrack
                )
            }
        }

        // Frosted Glass Search Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp, elevation = 4.dp)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = p.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (isFa) "جستجوی تمرین‌ها..." else "Search",
                            style = MaterialTheme.typography.bodyLarge,
                            color = p.textSecondary.copy(alpha = 0.72f)
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = p.textPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(p.textPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = p.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { searchQuery = "" }
                    )
                }
            }
        }

        // Goal Crusher Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isFa) "رکوردشکن اهداف" else "Goal Crusher",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
                Text(
                    text = if (isFa) "مشاهده همه" else "View all",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textSecondary,
                    modifier = Modifier.clickable { onOpenProfile() }
                )
            }
        }

        // Horizontal Goal Crusher Glass Cards
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val progress = (stats.weekDistanceMeters / stats.weekGoalMeters).toFloat().coerceIn(0f, 1f)
                    GoalGlassCard(
                        label = if (isFa) "این هفته" else "This Week",
                        value = FormatUtils.formatDistanceWithUnit(stats.weekDistanceMeters, unit, 1),
                        pill = "${stats.progressPercent}%",
                        progress = progress,
                        ringColor = p.obsidian,
                        icon = Icons.Rounded.DirectionsWalk,
                        onClick = onOpenProfile
                    )
                }
                item {
                    val streakProg = (stats.streakDays / 7f).coerceIn(0f, 1f)
                    GoalGlassCard(
                        label = if (isFa) "استریک" else "Streak",
                        value = if (isFa) "${stats.streakDays} روز" else "${stats.streakDays} Days",
                        pill = if (stats.streakDays > 0) (if (isFa) "ادامه بده!" else "Keep it up!") else (if (isFa) "شروع کن" else "Start now"),
                        progress = streakProg,
                        ringColor = p.accentGold,
                        icon = Icons.Rounded.LocalFireDepartment,
                        onClick = onOpenProfile
                    )
                }
                item {
                    val mProg = (stats.monthDistanceMeters / stats.monthGoalMeters).toFloat().coerceIn(0f, 1f)
                    GoalGlassCard(
                        label = if (isFa) "ماه جاری" else "This Month",
                        value = FormatUtils.formatDistanceWithUnit(stats.monthDistanceMeters, unit, 1),
                        pill = "${(mProg * 100).toInt()}%",
                        progress = mProg,
                        ringColor = p.accentEmerald,
                        icon = Icons.Rounded.TrendingUp,
                        onClick = onOpenProfile
                    )
                }
                item {
                    val stepProg = (stats.todaySteps.toFloat() / stats.dailyStepsGoal).coerceIn(0f, 1f)
                    GoalGlassCard(
                        label = if (isFa) "قدم امروز" else "Today Steps",
                        value = "${stats.todaySteps}",
                        pill = "${stats.weekRunsCount} runs",
                        progress = stepProg,
                        ringColor = p.textPrimary,
                        icon = Icons.Rounded.EmojiEvents,
                        onClick = onOpenProfile
                    )
                }
            }
        }

        // Weekly Activity Sparkline Chart
        item {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                WeeklySparkBarChart(
                    dailyMeters = stats.weeklyDailyMeters,
                    labels = dayLabels,
                    todayIndex = todayIdx
                )
            }
        }

        // Recent Activities Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isFa) "فعالیت‌های اخیر" else "Recent Activities",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
                Text(
                    text = if (isFa) "مشاهده همه" else "View all",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textSecondary,
                    modifier = Modifier.clickable { onOpenActivityFeed() }
                )
            }
        }

        // Recent Activity Glass Row Cards
        items(filtered, key = { it.id }) { act ->
            val type = ActivityType.fromId(act.type)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(shape = RoundedCornerShape(22.dp), cornerRadius = 22.dp, elevation = 6.dp)
                    .clickable { onOpenActivityDetail(act.id) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = activityIcon(type),
                        contentDescription = type.label(isFa),
                        tint = p.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = act.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = FormatUtils.relativeTime(act.startTimeMs, isFa),
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textMuted
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FormatUtils.formatDistanceWithUnit(act.distanceMeters, unit, 1),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = p.textPrimary
                    )
                    Text(
                        text = FormatUtils.formatDuration(act.movingDurationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textMuted
                    )
                }
            }
        }
    }

    if (showNotifications) {
        ModalBottomSheet(
            onDismissRequest = { showNotifications = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.bgBottom,
            contentColor = p.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isFa) "اعلان‌ها و رکوردها" else "Notifications & Milestones",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
                if (notifications.isEmpty()) {
                    Text(
                        text = if (isFa) "اعلان جدیدی وجود ندارد." else "You're all caught up.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textMuted,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    notifications.take(10).forEach { n ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(18.dp), cornerRadius = 18.dp, elevation = 2.dp)
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isFa) n.titleFa else n.titleEn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (n.type == "PR") p.accentGold else p.textPrimary
                                )
                                Text(
                                    text = FormatUtils.relativeTime(n.timestampMs, isFa),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.textMuted
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isFa) n.bodyFa else n.bodyEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.textSecondary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun GoalGlassCard(
    label: String,
    value: String,
    pill: String,
    progress: Float,
    ringColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val p = LocalRsPalette.current
    Column(
        modifier = Modifier
            .width(152.dp)
            .height(142.dp)
            .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp, elevation = 8.dp)
            .clickable { onClick() }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = p.textSecondary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                color = p.textPrimary,
                maxLines = 1
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = pill,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = p.textPrimary,
                    maxLines = 1
                )
            }
            LiquidProgressRing(
                progress = progress,
                size = 50.dp,
                strokeWidth = 3.5.dp,
                activeColor = ringColor
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = p.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
