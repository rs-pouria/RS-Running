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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.data.GearEntity
import com.rsrunning.app.data.MapStyle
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
import com.rsrunning.app.util.L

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
    onResetAllData: () -> Unit,
    onOpenPedometer: () -> Unit,
    onImportJson: () -> Unit = {},
    onPickAutoBackupFolder: () -> Unit = {},
    hasAutoBackupFolder: Boolean = false
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem

    var showGearDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = p.textPrimary,
        unfocusedTextColor = p.textPrimary,
        focusedLabelColor = p.accentGold,
        unfocusedLabelColor = p.textSecondary,
        focusedBorderColor = p.accentGold,
        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 136.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Athlete Header Card
        item {
            Column(
                modifier = Modifier.fillMaxWidth().liquidGlass(shape = RoundedCornerShape(28.dp), cornerRadius = 28.dp, elevation = 12.dp).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(p.obsidian)
                            .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .clickable { showProfileDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(settings.displayName().take(2).uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(settings.displayName(), style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, null, tint = p.accentEmerald, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(L.localPrivacyBadge(isFa), style = MaterialTheme.typography.labelMedium, color = p.accentEmerald)
                        }
                    }
                    GlassIconButton(Icons.Rounded.Settings, L.settings(isFa), { showProfileDialog = true }, size = 40.dp)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricPill(FormatUtils.formatDistanceWithUnit(stats.totalDistanceMeters, unit, 1), if (isFa) "مجموع" else "Lifetime", Modifier.weight(1f))
                    GlassMetricPill("${stats.totalActivities}", if (isFa) "تمرین" else "Workouts", Modifier.weight(1f))
                    GlassMetricPill("${stats.longestStreakDays}d", if (isFa) "بهترین استریک" else "Best Streak", Modifier.weight(1f))
                }
            }
        }

        // Personal Records
        item {
            PersonalRecordsSection(prs = prs, isFa = isFa, unit = unit)
        }

        // Achievements
        item {
            AchievementsRow(achievements = achievements, isFa = isFa)
        }

        // Gear / Shoes Tracker
        item {
            GearTrackerCard(
                gear = gear,
                isFa = isFa,
                unit = unit,
                onAddClick = { showGearDialog = true },
                onDeleteGear = onDeleteGear
            )
        }

        // Settings & Optimization Card
        item {
            Column(
                modifier = Modifier.fillMaxWidth().liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(L.settings(isFa), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)

                SettingChipRow(L.language(isFa), listOf("fa" to "فارسی", "en" to "English"), settings.language) { lang ->
                    onUpdateSettings { it.copy(language = lang) }
                }
                SettingChipRow(L.units(isFa), listOf("METRIC" to "km", "IMPERIAL" to "mi"), settings.unitSystem.id) { u ->
                    onUpdateSettings { it.copy(unitSystem = UnitSystem.fromId(u)) }
                }
                GlassThemeGrid(
                    isFa = isFa,
                    selected = settings.glassTheme,
                    onSelect = { theme -> onUpdateSettings { it.copy(glassTheme = theme) } }
                )
                SettingChipRow(L.mapStyle(isFa), MapStyle.entries.map { it.id to it.label(isFa).substringBefore(" ") }, settings.mapStyle.id) { m ->
                    onUpdateSettings { it.copy(mapStyle = MapStyle.fromId(m)) }
                }
                SettingChipRow(L.gpsProfile(isFa), GpsProfile.entries.map { it.id to it.id.lowercase().replaceFirstChar(Char::uppercase) }, settings.gpsProfile.id) { g ->
                    onUpdateSettings { it.copy(gpsProfile = GpsProfile.fromId(g)) }
                }
                SettingChipRow(L.perfMode(isFa), PerfMode.entries.map { it.id to it.id.lowercase().replaceFirstChar(Char::uppercase) }, settings.perfMode.id) { pm ->
                    onUpdateSettings { it.copy(perfMode = PerfMode.fromId(pm)) }
                }

                // Direct shortcut to calibrated Smart Pedometer screen
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, p.accentGold.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                        .clickable { onOpenPedometer() }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, tint = p.accentGold, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isFa) "قدم‌شمار دقیق و کالیبراسیون" else "Smart Pedometer & Calibration", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = p.textPrimary)
                        Text(if (isFa) "ضد لرزش • طول گام • گزارش ۷ روزه" else "Anti-shake • Stride length • 7-day history", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = p.textSecondary, modifier = Modifier.size(18.dp))
                }

                SettingSwitchRow(if (isFa) "توقف خودکار (Auto-Pause)" else "Auto-Pause", settings.autoPauseEnabled) { v -> onUpdateSettings { it.copy(autoPauseEnabled = v) } }
                SettingSwitchRow(if (isFa) "مربی صوتی (Audio Coach)" else "Audio Coach (TTS)", settings.audioCoachEnabled) { v -> onUpdateSettings { it.copy(audioCoachEnabled = v) } }
                SettingSwitchRow(if (isFa) "یادآور روزانه استریک" else "Daily Streak Reminder", settings.reminderEnabled) { v -> onUpdateSettings { it.copy(reminderEnabled = v) } }
                SettingSwitchRow(if (isFa) "حالت تردمیل / داخل سالن (سنسور قدم)" else "Indoor Treadmill Mode (Step Sensor)", settings.indoorSensorMode) { v -> onUpdateSettings { it.copy(indoorSensorMode = v) } }

                BackupActionsSection(
                    isFa = isFa,
                    hasAutoBackupFolder = hasAutoBackupFolder,
                    onExportJson = onExportJson,
                    onImportJson = onImportJson,
                    onPickAutoBackupFolder = onPickAutoBackupFolder,
                    onReset = { showResetConfirm = true }
                )
            }
        }
    }

    if (showGearDialog) {
        AddGearDialog(
            isFa = isFa,
            fieldColors = fieldColors,
            onAdd = { name, brand, maxKm -> onAddGear(name, brand, maxKm) },
            onDismiss = { showGearDialog = false }
        )
    }

    if (showProfileDialog) {
        EditProfileDialog(
            isFa = isFa,
            settings = settings,
            fieldColors = fieldColors,
            onSave = onUpdateSettings,
            onDismiss = { showProfileDialog = false }
        )
    }

    if (showResetConfirm) {
        ResetAllConfirmDialog(
            isFa = isFa,
            onConfirm = {
                showResetConfirm = false
                onResetAllData()
            },
            onDismiss = { showResetConfirm = false }
        )
    }
}

@Composable
private fun AddGearDialog(
    isFa: Boolean,
    fieldColors: androidx.compose.material3.TextFieldColors,
    onAdd: (String, String, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalRsPalette.current
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var maxKm by remember { mutableStateOf("600") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.bgBottom,
        title = { Text(if (isFa) "افزودن کفش جدید" else "Add Running Shoe", color = p.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isFa) "نام مدل" else "Model Name") }, singleLine = true, colors = fieldColors)
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text(if (isFa) "برند" else "Brand") }, singleLine = true, colors = fieldColors)
                OutlinedTextField(value = maxKm, onValueChange = { maxKm = it.filter(Char::isDigit).take(4) }, label = { Text(if (isFa) "هدف کیلومتر" else "Max km") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) onAdd(name, brand.ifBlank { "RS" }, maxKm.toDoubleOrNull() ?: 600.0)
                onDismiss()
            }) { Text(if (isFa) "افزودن" else "Add", color = p.accentGold, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel(isFa), color = p.textMuted) } }
    )
}

@Composable
private fun EditProfileDialog(
    isFa: Boolean,
    settings: UserSettings,
    fieldColors: androidx.compose.material3.TextFieldColors,
    onSave: ((UserSettings) -> UserSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalRsPalette.current
    var name by remember { mutableStateOf(settings.userName) }
    var weight by remember { mutableStateOf(settings.weightKg.toInt().toString()) }
    var height by remember { mutableStateOf(settings.heightCm.toString()) }
    var goal by remember { mutableStateOf(settings.weeklyGoalKm.toInt().toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.bgBottom,
        title = { Text(if (isFa) "ویرایش پروفایل و هدف" else "Edit Profile & Goal", color = p.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isFa) "نام" else "Name") }, singleLine = true, colors = fieldColors)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = weight, onValueChange = { weight = it.filter(Char::isDigit).take(3) }, label = { Text(if (isFa) "وزن (kg)" else "Weight") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = height, onValueChange = { height = it.filter(Char::isDigit).take(3) }, label = { Text(if (isFa) "قد (cm)" else "Height") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = goal, onValueChange = { goal = it.filter(Char::isDigit).take(3) }, label = { Text(if (isFa) "هدف هفتگی (km)" else "Weekly Goal (km)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave {
                    it.copy(
                        userName = name.trim(),
                        weightKg = (weight.toFloatOrNull() ?: it.weightKg).coerceIn(30f, 220f),
                        heightCm = (height.toIntOrNull() ?: it.heightCm).coerceIn(120, 230),
                        weeklyGoalKm = (goal.toFloatOrNull() ?: it.weeklyGoalKm).coerceIn(3f, 400f)
                    )
                }
                onDismiss()
            }) { Text(L.save(isFa), color = p.accentGold, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel(isFa), color = p.textMuted) } }
    )
}

@Composable
private fun ResetAllConfirmDialog(isFa: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalRsPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.bgBottom,
        title = { Text(L.clearAllData(isFa), color = p.textPrimary) },
        text = { Text(if (isFa) "تمامی تمرین‌ها، رکوردها و تجهیزات ذخیره شده روی این گوشی برای همیشه پاک می‌شوند." else "All local workouts, PRs, notifications, and gear will be permanently deleted.", color = p.textSecondary) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(L.delete(isFa), color = p.accentCoral, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel(isFa), color = p.textMuted) } }
    )
}

@Composable
private fun PrGlassTile(title: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalRsPalette.current
    Column(
        modifier = modifier.liquidGlass(shape = RoundedCornerShape(18.dp), cornerRadius = 18.dp, elevation = 4.dp).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.EmojiEvents, null, tint = p.accentGold, modifier = Modifier.size(16.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary, maxLines = 1)
        Text(title, style = MaterialTheme.typography.labelSmall, color = p.textMuted, maxLines = 1)
    }
}

@Composable
private fun SettingChipRow(title: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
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
                        .border(1.dp, if (active) p.accentGold.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                        .clickable { onSelect(id) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Normal), color = p.textPrimary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val p = LocalRsPalette.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.obsidian,
                checkedTrackColor = p.accentGold,
                uncheckedThumbColor = p.textSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
    }
}

@Composable
private fun GlassThemeGrid(isFa: Boolean, selected: GlassTheme, onSelect: (GlassTheme) -> Unit) {
    val p = LocalRsPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(L.glassTheme(isFa), style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
        GlassTheme.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { theme ->
                    val active = theme == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) p.obsidian else Color.White.copy(alpha = 0.10f))
                            .border(
                                1.dp,
                                if (active) p.accentGold.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelect(theme) }
                            .padding(vertical = 9.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            theme.label(isFa),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Normal),
                            color = if (active) p.accentGold else p.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupActionsSection(
    isFa: Boolean,
    hasAutoBackupFolder: Boolean,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onPickAutoBackupFolder: () -> Unit,
    onReset: () -> Unit
) {
    val p = LocalRsPalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onExportJson,
            colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.textPrimary),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.IosShare, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(L.backupJson(isFa), maxLines = 1, fontSize = 12.sp)
        }
        Button(
            onClick = onImportJson,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f), contentColor = p.textPrimary),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(if (isFa) "بازگردانی JSON" else "Restore JSON", maxLines = 1, fontSize = 12.sp)
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onPickAutoBackupFolder,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (hasAutoBackupFolder) p.accentEmerald.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
                contentColor = if (hasAutoBackupFolder) p.accentEmerald else p.textSecondary
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1.2f)
        ) {
            val label = when {
                hasAutoBackupFolder && isFa -> "بکاپ هفتگی لوکال: فعال"
                hasAutoBackupFolder -> "Weekly Local Backup: ON"
                isFa -> "پوشه بکاپ هفتگی (لوکال)"
                else -> "Set Weekly Backup Folder"
            }
            Text(text = label, maxLines = 1, fontSize = 11.sp)
        }
        Button(
            onClick = onReset,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f), contentColor = p.accentCoral),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(0.8f)
        ) {
            Text(L.clearAllData(isFa), maxLines = 1, fontSize = 12.sp)
        }
    }
}

@Composable
private fun AchievementsRow(achievements: List<Achievement>, isFa: Boolean) {
    val p = LocalRsPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(L.achievements(isFa), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(achievements, key = { it.id }) { a ->
                Column(
                    modifier = Modifier
                        .width(146.dp)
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
                        if (isFa) a.titleFa else a.titleEn,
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

@Composable
private fun GearTrackerCard(
    gear: List<GearEntity>,
    isFa: Boolean,
    unit: UnitSystem,
    onAddClick: () -> Unit,
    onDeleteGear: (Long) -> Unit
) {
    val p = LocalRsPalette.current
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
            Text(L.gearShoes(isFa), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
            GlassIconButton(Icons.Rounded.Add, "Add Gear", onAddClick, size = 36.dp, isObsidian = true)
        }
        if (gear.isEmpty()) {
            Text(L.noGear(isFa), style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
        } else {
            gear.forEach { g ->
                val ratio = (g.distanceMeters / g.maxDistanceMeters).toFloat().coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsRun, null, tint = p.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(g.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                            Text(
                                "${FormatUtils.formatDistance(g.distanceMeters, unit, 1)} / " +
                                    FormatUtils.formatDistanceWithUnit(g.maxDistanceMeters, unit, 0),
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textMuted
                            )
                        }
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            "Delete",
                            tint = p.textMuted,
                            modifier = Modifier.size(18.dp).clickable { onDeleteGear(g.id) }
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

@Composable
private fun PersonalRecordsSection(
    prs: List<PersonalRecordEntity>,
    isFa: Boolean,
    unit: UnitSystem
) {
    val p = LocalRsPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(L.personalRecords(isFa), style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
        val prMap = prs.associateBy { it.category }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrGlassTile("1K", prMap["FASTEST_1K"]?.let { FormatUtils.formatPaceWithUnit(it.value, unit) } ?: "--:--", Modifier.weight(1f))
            PrGlassTile("5K", prMap["FASTEST_5K"]?.let { FormatUtils.formatDuration((it.value * 1000).toLong()) } ?: "--:--", Modifier.weight(1f))
            PrGlassTile("10K", prMap["FASTEST_10K"]?.let { FormatUtils.formatDuration((it.value * 1000).toLong()) } ?: "--:--", Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrGlassTile(
                if (isFa) "طولانی‌ترین" else "Longest",
                prMap["LONGEST_RUN"]?.let { FormatUtils.formatDistanceWithUnit(it.value, unit, 1) } ?: "--",
                Modifier.weight(1f)
            )
            PrGlassTile(
                if (isFa) "بیشترین صعود" else "Max Climb",
                prMap["MOST_ELEVATION"]?.let { FormatUtils.formatElevation(it.value, unit) } ?: "--",
                Modifier.weight(1f)
            )
        }
    }
}
