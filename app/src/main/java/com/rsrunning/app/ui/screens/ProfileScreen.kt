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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.data.GearEntity
import com.rsrunning.app.data.PersonalRecordEntity
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.Achievement
import com.rsrunning.app.domain.DashboardStats
import com.rsrunning.app.domain.GlassTheme
import com.rsrunning.app.domain.GpsProfile
import com.rsrunning.app.domain.PerfMode
import com.rsrunning.app.domain.UnitSystem
import com.rsrunning.app.ui.components.GlassIconButton
import com.rsrunning.app.ui.components.GlassMetricPill
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils

@Composable
fun ProfileScreen(
    settings: UserSettings,
    stats: DashboardStats,
    prs: List<PersonalRecordEntity>,
    achievements: List<Achievement>,
    gear: List<GearEntity>,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onAddGear: (name: String, brand: String, maxKm: Double) -> Unit,
    onDeleteGear: (Long) -> Unit,
    onExportJson: () -> Unit,
    onClearSamples: () -> Unit
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem

    var showGearDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 112.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Athlete Header Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(28.dp), cornerRadius = 28.dp, elevation = 12.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(p.obsidian)
                            .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .clickable { showNameDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = settings.userName.take(2).uppercase(),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = p.textPrimary
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = settings.userName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = p.textPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, null, tint = p.accentEmerald, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isFa) "۱۰۰٪ لوکال • بدون کلود" else "100% Local • Zero Cloud",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.accentEmerald
                            )
                        }
                    }
                    GlassIconButton(Icons.Rounded.Settings, "Edit Profile", { showNameDialog = true }, size = 40.dp)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricPill(
                        value = FormatUtils.formatDistanceWithUnit(stats.totalDistanceMeters, unit, 1),
                        label = if (isFa) "مجموع" else "Lifetime",
                        modifier = Modifier.weight(1f)
                    )
                    GlassMetricPill(
                        value = "${stats.totalActivities}",
                        label = if (isFa) "تمرین" else "Workouts",
                        modifier = Modifier.weight(1f)
                    )
                    GlassMetricPill(
                        value = "${stats.longestStreakDays}d",
                        label = if (isFa) "بهترین استریک" else "Best Streak",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Personal Records Trophy Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isFa) "رکوردهای شخصی" else "Personal Records",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
                val prMap = prs.associateBy { it.category }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrGlassTile(
                        title = "1K",
                        value = prMap["FASTEST_1K"]?.let { FormatUtils.formatPaceWithUnit(it.value, unit) } ?: "--:--",
                        modifier = Modifier.weight(1f)
                    )
                    PrGlassTile(
                        title = "5K",
                        value = prMap["FASTEST_5K"]?.let { FormatUtils.formatDuration((it.value * 1000).toLong()) } ?: "--:--",
                        modifier = Modifier.weight(1f)
                    )
                    PrGlassTile(
                        title = "10K",
                        value = prMap["FASTEST_10K"]?.let { FormatUtils.formatDuration((it.value * 1000).toLong()) } ?: "--:--",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrGlassTile(
                        title = if (isFa) "طولانی‌ترین" else "Longest",
                        value = prMap["LONGEST_RUN"]?.let { FormatUtils.formatDistanceWithUnit(it.value, unit, 1) } ?: "--",
                        modifier = Modifier.weight(1f)
                    )
                    PrGlassTile(
                        title = if (isFa) "بیشترین صعود" else "Max Climb",
                        value = prMap["MOST_ELEVATION"]?.let { FormatUtils.formatElevation(it.value, unit) } ?: "--",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Achievements Badges Horizontal Shelf
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isFa) "نشان‌ها و دستاوردها" else "Achievements",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(achievements, key = { it.id }) { a ->
                        Column(
                            modifier = Modifier
                                .width(142.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(22.dp),
                                    cornerRadius = 22.dp,
                                    tintAlphaBoost = if (a.unlocked) 0.08f else -0.04f,
                                    elevation = 4.dp
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (a.unlocked) p.accentGold else Color.White.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.EmojiEvents,
                                    null,
                                    tint = if (a.unlocked) p.obsidian else p.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = if (isFa) a.titleFa else a.titleEn,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                color = if (a.unlocked) p.textPrimary else p.textMuted,
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(a.progress)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (a.unlocked) p.accentGold else p.textSecondary)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Gear / Shoe Mileage Tracker
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isFa) "کفش‌ها و تجهیزات" else "Gear & Shoes",
                        style = MaterialTheme.typography.titleLarge,
                        color = p.textPrimary
                    )
                    GlassIconButton(Icons.Rounded.Add, "Add Gear", { showGearDialog = true }, size = 36.dp, isObsidian = true)
                }
                if (gear.isEmpty()) {
                    Text(
                        text = if (isFa) "کفشی اضافه نشده." else "No shoes added yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textMuted
                    )
                } else {
                    gear.forEach { g ->
                        val ratio = (g.distanceMeters / g.maxDistanceMeters).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.DirectionsRun, null, tint = p.textPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(g.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    Text(
                                        "${FormatUtils.formatDistance(g.distanceMeters, unit, 1)} / ${FormatUtils.formatDistanceWithUnit(g.maxDistanceMeters, unit, 0)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = p.textMuted
                                    )
                                }
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    "Delete Gear",
                                    tint = p.textMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { onDeleteGear(g.id) }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (ratio > 0.85f) p.accentCoral else p.accentEmerald)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Complete Settings Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isFa) "تنظیمات و بهینه‌سازی" else "Settings & Optimization",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )

                // Language Toggle (EN / FA RTL)
                SettingChipRow(
                    title = if (isFa) "زبان برنامه" else "Language",
                    options = listOf("en" to "English", "fa" to "فارسی"),
                    selected = settings.language,
                    onSelect = { lang -> onUpdateSettings { it.copy(language = lang) } }
                )

                // Units Toggle
                SettingChipRow(
                    title = if (isFa) "واحد اندازه‌گیری" else "Units",
                    options = listOf("METRIC" to "km", "IMPERIAL" to "mi"),
                    selected = settings.unitSystem.id,
                    onSelect = { u -> onUpdateSettings { it.copy(unitSystem = UnitSystem.fromId(u)) } }
                )

                // Liquid Glass Theme Selector
                SettingChipRow(
                    title = if (isFa) "تم شیشه مایع" else "Glass Theme",
                    options = GlassTheme.entries.map { it.id to it.label(isFa).substringBefore(" ") },
                    selected = settings.glassTheme.id,
                    onSelect = { t -> onUpdateSettings { it.copy(glassTheme = GlassTheme.fromId(t)) } }
                )

                // GPS Accuracy Profile
                SettingChipRow(
                    title = if (isFa) "دقت GPS" else "GPS Profile",
                    options = GpsProfile.entries.map { it.id to it.id.lowercase().replaceFirstChar(Char::uppercase) },
                    selected = settings.gpsProfile.id,
                    onSelect = { g -> onUpdateSettings { it.copy(gpsProfile = GpsProfile.fromId(g)) } }
                )

                // Performance Mode (All Phones Optimization!)
                SettingChipRow(
                    title = if (isFa) "بهینه‌سازی عملکرد" else "Performance",
                    options = PerfMode.entries.map { it.id to it.id.lowercase().replaceFirstChar(Char::uppercase) },
                    selected = settings.perfMode.id,
                    onSelect = { pm -> onUpdateSettings { it.copy(perfMode = PerfMode.fromId(pm)) } }
                )

                SettingSwitchRow(
                    title = if (isFa) "توقف خودکار (Auto-Pause)" else "Auto-Pause",
                    checked = settings.autoPauseEnabled,
                    onChecked = { v -> onUpdateSettings { it.copy(autoPauseEnabled = v) } }
                )
                SettingSwitchRow(
                    title = if (isFa) "مربی صوتی (Audio Coach)" else "Audio Coach (TTS)",
                    checked = settings.audioCoachEnabled,
                    onChecked = { v -> onUpdateSettings { it.copy(audioCoachEnabled = v) } }
                )
                SettingSwitchRow(
                    title = if (isFa) "یادآور روزانه استریک" else "Daily Streak Reminder",
                    checked = settings.reminderEnabled,
                    onChecked = { v -> onUpdateSettings { it.copy(reminderEnabled = v) } }
                )
                SettingSwitchRow(
                    title = if (isFa) "حالت شبیه‌ساز دمو (بدون GPS)" else "Demo GPS Simulator (Indoor)",
                    checked = settings.demoModeEnabled,
                    onChecked = { v -> onUpdateSettings { it.copy(demoModeEnabled = v) } }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onExportJson,
                        colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.textPrimary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.IosShare, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isFa) "پشتیبان‌گیری JSON" else "Backup JSON", maxLines = 1)
                    }
                    Button(
                        onClick = onClearSamples,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = p.textPrimary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isFa) "حذف نمونه‌ها" else "Clear Samples", maxLines = 1)
                    }
                }
            }
        }
    }

    if (showGearDialog) {
        var name by remember { mutableStateOf("") }
        var brand by remember { mutableStateOf("") }
        var maxKm by remember { mutableStateOf("600") }
        AlertDialog(
            onDismissRequest = { showGearDialog = false },
            containerColor = p.bgBottom,
            title = { Text(if (isFa) "افزودن کفش جدید" else "Add Running Shoe", color = p.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isFa) "نام مدل" else "Model Name") })
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text(if (isFa) "برند" else "Brand") })
                    OutlinedTextField(value = maxKm, onValueChange = { maxKm = it }, label = { Text(if (isFa) "هدف کیلومتر" else "Max km") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) onAddGear(name, brand.ifBlank { "RS" }, maxKm.toDoubleOrNull() ?: 600.0)
                    showGearDialog = false
                }) { Text(if (isFa) "افزودن" else "Add", color = p.accentGold) }
            },
            dismissButton = {
                TextButton(onClick = { showGearDialog = false }) { Text(if (isFa) "انصراف" else "Cancel", color = p.textMuted) }
            }
        )
    }

    if (showNameDialog) {
        var name by remember { mutableStateOf(settings.userName) }
        var goal by remember { mutableStateOf(settings.weeklyGoalKm.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = p.bgBottom,
            title = { Text(if (isFa) "ویرایش پروفایل و هدف" else "Edit Profile & Goal", color = p.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isFa) "نام" else "Name") })
                    OutlinedTextField(value = goal, onValueChange = { goal = it }, label = { Text(if (isFa) "هدف هفتگی (km)" else "Weekly Goal (km)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateSettings {
                        it.copy(
                            userName = name.ifBlank { "Athlete" },
                            weeklyGoalKm = (goal.toFloatOrNull() ?: 30f).coerceIn(5f, 400f)
                        )
                    }
                    showNameDialog = false
                }) { Text(if (isFa) "ذخیره" else "Save", color = p.accentGold) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text(if (isFa) "انصراف" else "Cancel", color = p.textMuted) }
            }
        )
    }
}

@Composable
private fun PrGlassTile(title: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalRsPalette.current
    Column(
        modifier = modifier
            .liquidGlass(shape = RoundedCornerShape(18.dp), cornerRadius = 18.dp, elevation = 4.dp)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.EmojiEvents, null, tint = p.accentGold, modifier = Modifier.size(16.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary, maxLines = 1)
        Text(title, style = MaterialTheme.typography.labelSmall, color = p.textMuted, maxLines = 1)
    }
}

@Composable
private fun SettingChipRow(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val p = LocalRsPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (id, label) ->
                val active = id == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) p.obsidian else Color.White.copy(alpha = 0.10f))
                        .border(
                            1.dp,
                            if (active) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(id) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                        color = p.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    val p = LocalRsPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.obsidian,
                checkedTrackColor = p.textPrimary,
                uncheckedThumbColor = p.textSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
    }
}
