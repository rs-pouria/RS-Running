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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.VazirmatnFamily
import com.rsrunning.app.ui.theme.glassShimmer
import com.rsrunning.app.ui.theme.headlineAccentStyle
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils
import com.rsrunning.app.util.L
import java.util.Calendar
import java.util.Locale

@Composable
fun HomeScreen(
    settings: UserSettings,
    stats: DashboardStats,
    activities: List<ActivityEntity>,
    notifications: List<AppNotificationEntity>,
    unreadCount: Int,
    onStartQuickTrack: () -> Unit,
    onSaveManualWorkout: (title: String, type: ActivityType, distKm: Double, mins: Int, notes: String) -> Unit,
    onOpenActivityFeed: () -> Unit,
    onOpenActivityDetail: (Long) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPedometer: () -> Unit,
    onMarkNotificationsRead: () -> Unit,
    unfinishedWorkout: ActivityEntity? = null,
    onResumeUnfinished: (ActivityEntity) -> Unit = {},
    onSaveUnfinished: (ActivityEntity) -> Unit = {},
    onDiscardUnfinished: (ActivityEntity) -> Unit = {}
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem
    val displayName = settings.displayName()
    var searchQuery by remember { mutableStateOf("") }
    var showNotifications by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }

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
        contentPadding = PaddingValues(top = 12.dp, bottom = 136.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        // Top Greeting Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .liquidGlass(shape = CircleShape, cornerRadius = 23.dp, elevation = 4.dp)
                        .clickable { onOpenProfile() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = displayName.take(2).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = p.textPrimary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = L.greeting(displayName, isFa),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, null, tint = p.accentGold, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = L.progressPct(stats.progressPercent, isFa),
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.textSecondary
                        )
                    }
                }
                GlassIconButton(
                    icon = Icons.Rounded.NotificationsNone,
                    contentDescription = L.notifications(isFa),
                    badgeDot = unreadCount > 0,
                    onClick = {
                        showNotifications = true
                        onMarkNotificationsRead()
                    }
                )
            }
        }

        // Unfinished Workout Crash-Recovery Banner
        if (unfinishedWorkout != null) {
            item {
                UnfinishedWorkoutCard(
                    workout = unfinishedWorkout,
                    isFa = isFa,
                    unit = unit,
                    onResume = { onResumeUnfinished(unfinishedWorkout) },
                    onSave = { onSaveUnfinished(unfinishedWorkout) },
                    onDiscard = { onDiscardUnfinished(unfinishedWorkout) }
                )
            }
        }

        // Editorial Headline + '+' Menu (Start Live GPS or Manual Entry)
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
                        text = L.heroLine1(isFa),
                        style = MaterialTheme.typography.headlineLarge,
                        color = p.textPrimary
                    )
                    Text(
                        text = L.heroLine2(isFa),
                        style = headlineAccentStyle(isFa),
                        color = p.textPrimary
                    )
                }
                Box {
                    GlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = L.startFirstWorkout(isFa),
                        size = 54.dp,
                        isObsidian = true,
                        onClick = { showAddMenu = true }
                    )
                    DropdownMenu(
                        expanded = showAddMenu,
                        onDismissRequest = { showAddMenu = false },
                        containerColor = p.bgBottom
                    ) {
                        DropdownMenuItem(
                            text = { Text(L.startFirstWorkout(isFa), color = p.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = p.accentGold) },
                            onClick = {
                                showAddMenu = false
                                onStartQuickTrack()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(L.addManualWorkout(isFa), color = p.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.EditNote, null, tint = p.textSecondary) },
                            onClick = {
                                showAddMenu = false
                                showManualDialog = true
                            }
                        )
                    }
                }
            }
        }

        // Frosted Glass Search Bar (only shown when user has workouts)
        if (activities.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp, elevation = 4.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = p.textSecondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = L.searchHint(isFa),
                                style = MaterialTheme.typography.bodyLarge,
                                color = p.textSecondary.copy(alpha = 0.72f)
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = p.textPrimary, fontSize = 14.sp, fontFamily = VazirmatnFamily),
                            cursorBrush = SolidColor(p.accentGold),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = p.textSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }
            }
        }

        // Live Smart Pedometer Banner (one tap to open full calibrated Pedometer)
        item {
            val stepGoal = stats.dailyStepsGoal.coerceAtLeast(1000)
            val stepFrac = (stats.todaySteps.toFloat() / stepGoal).coerceIn(0f, 1f)
            val estDistM = stats.todaySteps * settings.calibratedStrideMeters(isRunning = false)
            val estKcal = (stats.todaySteps * settings.weightKg * 0.00055).toInt()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp, tintAlphaBoost = 0.04f)
                    .glassShimmer(durationMs = 6000, intensity = 0.08f)
                    .clickable { onOpenPedometer() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidProgressRing(
                    progress = stepFrac,
                    size = 56.dp,
                    strokeWidth = 4.5.dp,
                    activeColor = if (stepFrac >= 1f) p.accentEmerald else p.accentGold
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.DirectionsWalk,
                        contentDescription = null,
                        tint = if (stepFrac >= 1f) p.accentEmerald else p.accentGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFa) "قدم‌شمار دقیق امروز" else "Today's Smart Pedometer",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textSecondary
                    )
                    Text(
                        text = "\u2066${String.format(Locale.US, "%,d", stats.todaySteps)}\u2069 / \u2066${String.format(Locale.US, "%,d", stepGoal)}\u2069",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                        color = p.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "${FormatUtils.formatDistanceWithUnit(estDistM, unit, 2)}  •  \u2066$estKcal kcal\u2069",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.obsidian)
                        .border(1.dp, p.accentGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "\u2066${(stepFrac * 100).toInt()}%\u2069",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (stepFrac >= 1f) p.accentEmerald else p.accentGold
                    )
                }
            }
        }

        // Goal Crusher Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(L.goalCrusher(isFa), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                Text(
                    L.viewAll(isFa),
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textSecondary,
                    modifier = Modifier.clickable { onOpenProfile() }
                )
            }
        }

        // Horizontal Goal Glass Cards (100% real data!)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val progress = (stats.weekDistanceMeters / stats.weekGoalMeters).toFloat().coerceIn(0f, 1f)
                    GoalGlassCard(
                        label = L.thisWeek(isFa),
                        value = FormatUtils.formatDistanceWithUnit(stats.weekDistanceMeters, unit, 1),
                        pill = "${stats.progressPercent}%",
                        progress = progress,
                        ringColor = p.obsidian,
                        icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        onClick = onOpenProfile
                    )
                }
                item {
                    val streakProg = (stats.streakDays / 7f).coerceIn(0f, 1f)
                    GoalGlassCard(
                        label = L.streak(isFa),
                        value = L.days(stats.streakDays, isFa),
                        pill = if (stats.streakDays > 0) L.keepItUp(isFa) else L.startNow(isFa),
                        progress = streakProg,
                        ringColor = p.accentGold,
                        icon = Icons.Rounded.LocalFireDepartment,
                        onClick = onOpenProfile
                    )
                }
                item {
                    val mProg = (stats.monthDistanceMeters / stats.monthGoalMeters).toFloat().coerceIn(0f, 1f)
                    GoalGlassCard(
                        label = L.thisMonth(isFa),
                        value = FormatUtils.formatDistanceWithUnit(stats.monthDistanceMeters, unit, 1),
                        pill = "${(mProg * 100).toInt()}%",
                        progress = mProg,
                        ringColor = p.accentEmerald,
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        onClick = onOpenProfile
                    )
                }
                item {
                    val stepProg = (stats.todaySteps.toFloat() / stats.dailyStepsGoal).coerceIn(0f, 1f)
                    GoalGlassCard(
                        label = L.todaySteps(isFa),
                        value = "\u2066${String.format(Locale.US, "%,d", stats.todaySteps)}\u2069",
                        pill = "${(stepProg * 100).toInt()}%",
                        progress = stepProg,
                        ringColor = p.accentGold,
                        icon = Icons.Rounded.EmojiEvents,
                        onClick = onOpenPedometer
                    )
                }
            }
        }

        // Weekly Activity Bar Chart
        item {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                WeeklySparkBarChart(
                    dailyMeters = stats.weeklyDailyMeters,
                    labels = dayLabels,
                    todayIndex = todayIdx
                )
            }
        }

        // Recent Activities Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(L.recentActivities(isFa), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                if (activities.isNotEmpty()) {
                    Text(
                        L.viewAll(isFa),
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textSecondary,
                        modifier = Modifier.clickable { onOpenActivityFeed() }
                    )
                }
            }
        }

        if (activities.isEmpty()) {
            // Crisp real empty state (ZERO fake data!)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp)
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(p.obsidian)
                            .border(1.dp, p.accentGold.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = p.accentGold, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        text = L.noWorkoutsTitle(isFa),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = p.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = L.noWorkoutsBody(isFa),
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartQuickTrack,
                            colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.textPrimary),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1.25f)
                        ) {
                            Text(L.startFirstWorkout(isFa), maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { showManualDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f), contentColor = p.textPrimary),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Text(L.addManualWorkout(isFa), maxLines = 1, fontSize = 12.sp)
                        }
                    }
                }
            }
        } else {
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
                        Icon(activityIcon(type), type.label(isFa), tint = p.textPrimary, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(act.title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(FormatUtils.relativeTime(act.startTimeMs, isFa), style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(FormatUtils.formatDistanceWithUnit(act.distanceMeters, unit, 1), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = p.textPrimary)
                        Text(FormatUtils.formatDuration(act.movingDurationMs), style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        ManualWorkoutDialog(
            isFa = isFa,
            onDismiss = { showManualDialog = false },
            onSave = { title, type, distKm, mins, notes ->
                showManualDialog = false
                onSaveManualWorkout(title, type, distKm, mins, notes)
            }
        )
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
                Text(L.notifications(isFa), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                if (notifications.isEmpty()) {
                    Text(L.noNotifications(isFa), style = MaterialTheme.typography.bodyMedium, color = p.textMuted, modifier = Modifier.padding(vertical = 24.dp))
                } else {
                    notifications.take(10).forEach { n ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(18.dp), cornerRadius = 18.dp, elevation = 2.dp)
                                .padding(14.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isFa) n.titleFa else n.titleEn, style = MaterialTheme.typography.titleMedium, color = if (n.type == "PR") p.accentGold else p.textPrimary)
                                Text(FormatUtils.relativeTime(n.timestampMs, isFa), style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(if (isFa) n.bodyFa else n.bodyEn, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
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
            .width(148.dp)
            .height(128.dp)
            .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp)
            .clickable { onClick() }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = p.textPrimary, maxLines = 1)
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
                Text(pill, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium), color = p.textPrimary, maxLines = 1)
            }
            LiquidProgressRing(progress = progress, size = 50.dp, strokeWidth = 3.5.dp, activeColor = ringColor) {
                Icon(icon, label, tint = p.textPrimary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun ManualWorkoutDialog(
    isFa: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, type: ActivityType, distKm: Double, mins: Int, notes: String) -> Unit
) {
    val p = LocalRsPalette.current
    var selectedType by remember { mutableStateOf(ActivityType.RUN) }
    var title by remember { mutableStateOf("") }
    var distText by remember { mutableStateOf("") }
    var minsText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fc = OutlinedTextFieldDefaults.colors(
        focusedTextColor = p.textPrimary,
        unfocusedTextColor = p.textPrimary,
        focusedLabelColor = p.accentGold,
        unfocusedLabelColor = p.textSecondary,
        focusedBorderColor = p.accentGold,
        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.bgBottom,
        title = { Text(L.addManualWorkout(isFa), color = p.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ActivityType.entries) { t ->
                        val active = t == selectedType
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) p.obsidian else Color.White.copy(alpha = 0.10f))
                                .border(1.dp, if (active) p.accentGold else Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                                .clickable { selectedType = t }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(t.label(isFa), color = p.textPrimary, fontSize = 11.sp)
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(if (isFa) "عنوان" else "Title") }, singleLine = true, colors = fc)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = distText,
                        onValueChange = { distText = it.replace(',', '.').filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(if (isFa) "کیلومتر" else "km") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = fc,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minsText,
                        onValueChange = { minsText = it.filter(Char::isDigit).take(4) },
                        label = { Text(if (isFa) "دقیقه" else "Minutes") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fc,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(if (isFa) "یادداشت (اختیاری)" else "Notes (optional)") }, colors = fc)
                errorMsg?.let { Text(it, color = p.accentCoral, style = MaterialTheme.typography.labelMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = distText.toDoubleOrNull() ?: 0.0
                val m = minsText.toIntOrNull() ?: 0
                if (d <= 0.0 || m <= 0) {
                    errorMsg = if (isFa) "لطفاً مسافت و زمان معتبر وارد کنید." else "Enter valid distance and minutes."
                } else {
                    onSave(title, selectedType, d, m, notes)
                }
            }) { Text(L.save(isFa), color = p.accentGold, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(L.cancel(isFa), color = p.textMuted) }
        }
    )
}

@Composable
private fun UnfinishedWorkoutCard(
    workout: ActivityEntity,
    isFa: Boolean,
    unit: com.rsrunning.app.domain.UnitSystem,
    onResume: () -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit
) {
    val p = LocalRsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .liquidGlass(shape = RoundedCornerShape(22.dp), cornerRadius = 22.dp, tintAlphaBoost = 0.08f)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (isFa) "تمرین ناتمام پیدا شد!" else "Unfinished Workout Found",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = p.accentGold
        )
        Text(
            text = "${workout.title} • ${FormatUtils.formatDistanceWithUnit(workout.distanceMeters, unit, 2)} • " +
                FormatUtils.formatDuration(workout.movingDurationMs),
            style = MaterialTheme.typography.bodyMedium,
            color = p.textSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.accentGold),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isFa) "ادامه" else "Resume", maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f), contentColor = p.textPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(L.save(isFa), maxLines = 1, fontSize = 12.sp)
            }
            TextButton(onClick = onDiscard) {
                Text(L.delete(isFa), color = p.accentCoral, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}
