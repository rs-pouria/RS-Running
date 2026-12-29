package com.rsrunning.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.data.DailyStepsEntity
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.service.PedometerService
import com.rsrunning.app.tracking.DailyPedometerState
import com.rsrunning.app.tracking.StepSensitivity
import com.rsrunning.app.ui.components.GlassIconButton
import com.rsrunning.app.ui.components.LiquidProgressRing
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.glassInlay
import com.rsrunning.app.ui.theme.glassPressScale
import com.rsrunning.app.ui.theme.glassShimmer
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PedometerScreen(
    settings: UserSettings,
    pedometer: DailyPedometerState,
    recentDays: List<DailyStepsEntity>,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    onResetToday: () -> Unit,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onStartService: () -> Unit
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem
    val goal = settings.dailyStepsGoal.coerceAtLeast(1000)
    val steps = pedometer.steps
    val progress = (steps.toFloat() / goal).coerceIn(0f, 1f)
    val remaining = (goal - steps).coerceAtLeast(0)
    val pct = (progress * 100f).toInt()
    val isHardware = pedometer.sensorSource == "HARDWARE"
    var showResetConfirm by remember { mutableStateOf(false) }

    val activeMin = pedometer.activeSeconds / 60
    val activeSec = pedometer.activeSeconds % 60
    val activeFormatted = String.format(Locale.US, "%d:%02d", activeMin, activeSec)

    // Build exact 7-day history strictly from real Room rows + live today count
    val last7 = remember(recentDays, steps) {
        val byKey = recentDays.associateBy { it.dateKey }
        val todayKey = PedometerService.currentDateKey()
        val labelFmt = SimpleDateFormat(if (isFa) "EEE" else "EEE", if (isFa) Locale("fa", "IR") else Locale.US)
        val cal = Calendar.getInstance()
        (6 downTo 0).map { offset ->
            cal.timeInMillis = System.currentTimeMillis() - offset * 86_400_000L
            val key = PedometerService.currentDateKey(cal.timeInMillis)
            val valSteps = if (key == todayKey) maxOf(byKey[key]?.steps ?: 0, steps) else (byKey[key]?.steps ?: 0)
            Triple(labelFmt.format(cal.time).take(2), valSteps, offset == 0)
        }
    }
    val maxDaySteps = remember(last7, goal) { maxOf(last7.maxOfOrNull { it.second } ?: 0, goal).coerceAtLeast(1000) }
    val weeklyTotal = remember(last7) { last7.sumOf { it.second } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = if (isFa) "بازگشت" else "Back",
                    onClick = onBack,
                    size = 44.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFa) "قدم‌شمار دقیق" else "Smart Pedometer",
                        style = MaterialTheme.typography.headlineMedium,
                        color = p.textPrimary
                    )
                    Text(
                        text = if (isFa) "شمارش پس‌زمینه ضد لرزش • ۱۰۰٪ لوکال" else "Anti-shake background tracking • 100% local",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .glassInlay(RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            if (isHardware) Icons.Rounded.Memory else Icons.Rounded.Shield,
                            null,
                            tint = if (isHardware) p.accentEmerald else p.accentGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isHardware) (if (isFa) "سخت‌افزاری" else "HW") else (if (isFa) "IMU هوشمند" else "IMU"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = p.textPrimary
                        )
                    }
                }
            }
        }

        // Hero Liquid Glass Ring Card with shimmer sweep
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(30.dp), cornerRadius = 30.dp, tintAlphaBoost = 0.05f)
                    .glassShimmer(durationMs = 5600, intensity = 0.09f)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LiquidProgressRing(
                    progress = progress,
                    size = 212.dp,
                    strokeWidth = 11.dp,
                    activeColor = if (progress >= 1f) p.accentEmerald else p.accentGold
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.AutoMirrored.Rounded.DirectionsWalk,
                            null,
                            tint = if (pedometer.isPaused) p.textMuted else p.accentGold,
                            modifier = Modifier.size(24.dp)
                        )
                        AnimatedContent(
                            targetState = steps,
                            transitionSpec = {
                                (fadeIn() + slideInVertically { it / 3 }).togetherWith(fadeOut() + slideOutVertically { -it / 3 })
                            },
                            label = "steps_counter"
                        ) { count ->
                            Text(
                                text = "\u2066${String.format(Locale.US, "%,d", count)}\u2069",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = p.textPrimary
                            )
                        }
                        Text(
                            text = if (pedometer.isPaused) {
                                if (isFa) "متوقف شده" else "PAUSED"
                            } else {
                                if (isFa) "هدف: \u2066${String.format(Locale.US, "%,d", goal)}\u2069 ($pct%)"
                                else "Goal: ${String.format(Locale.US, "%,d", goal)} ($pct%)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textSecondary
                        )
                    }
                }

                Text(
                    text = if (remaining == 0) {
                        if (isFa) "هدف امروز با موفقیت تکمیل شد!" else "Daily step goal achieved!"
                    } else {
                        if (isFa) "\u2066${String.format(Locale.US, "%,d", remaining)}\u2069 قدم تا هدف امروز"
                        else "${String.format(Locale.US, "%,d", remaining)} steps remaining today"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (remaining == 0) p.accentEmerald else p.textSecondary,
                    textAlign = TextAlign.Center
                )

                // 4 Live Inlay Metrics
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepMetricInlay(
                        icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        value = FormatUtils.formatDistanceWithUnit(pedometer.distanceMeters, unit, 2),
                        label = if (isFa) "مسافت" else "Dist",
                        tint = p.accentGold,
                        modifier = Modifier.weight(1f)
                    )
                    StepMetricInlay(
                        icon = Icons.Rounded.LocalFireDepartment,
                        value = "\u2066${pedometer.caloriesKcal.roundToInt()} kcal\u2069",
                        label = if (isFa) "کالری" else "Burn",
                        tint = p.accentCoral,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepMetricInlay(
                        icon = Icons.Rounded.Timer,
                        value = "\u2066$activeFormatted\u2069",
                        label = if (isFa) "زمان فعال" else "Active",
                        tint = p.accentEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    StepMetricInlay(
                        icon = Icons.Rounded.Speed,
                        value = if (pedometer.cadenceSpm > 0) "\u2066${pedometer.cadenceSpm} spm\u2069" else "--",
                        label = if (isFa) "کادنس" else "Cadence",
                        tint = p.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Pause / Resume & Reset Action Buttons
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val pauseSrc = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            if (!pedometer.isRunning) onStartService() else onTogglePause()
                        },
                        interactionSource = pauseSrc,
                        colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.textPrimary),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .glassPressScale(pauseSrc)
                            .height(48.dp)
                    ) {
                        Icon(
                            if (pedometer.isPaused || !pedometer.isRunning) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            null,
                            tint = p.accentGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (pedometer.isPaused || !pedometer.isRunning) (if (isFa) "شروع / ادامه" else "Start / Resume")
                            else (if (isFa) "توقف موقت" else "Pause"),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    val resetSrc = remember { MutableInteractionSource() }
                    Button(
                        onClick = { showResetConfirm = true },
                        interactionSource = resetSrc,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f), contentColor = p.textPrimary),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .glassPressScale(resetSrc)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isFa) "صفر کردن" else "Reset", maxLines = 1)
                    }
                }

                if (!isHardware || pedometer.suppressedShakes > 0) {
                    Text(
                        text = if (isFa) {
                            "فیلتر ضد لرزش فعال • \u2066${pedometer.suppressedShakes}\u2069 حرکت کاذب حذف شد"
                        } else {
                            "Anti-shake filter active • ${pedometer.suppressedShakes} false shakes rejected"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted
                    )
                }
            }
        }

        // 7-Day Real Step History Bar Chart
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isFa) "گزارش ۷ روز گذشته" else "7-Day Step History", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                    Text(
                        text = if (isFa) "جمع: \u2066${String.format(Locale.US, "%,d", weeklyTotal)}\u2069" else "Total: ${String.format(Locale.US, "%,d", weeklyTotal)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.accentGold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    last7.forEach { (label, valSteps, isToday) ->
                        val frac = (valSteps.toFloat() / maxDaySteps).coerceIn(0.05f, 1f)
                        val barColor = if (valSteps >= goal) {
                            Brush.verticalGradient(listOf(p.accentEmerald, p.accentEmerald.copy(alpha = 0.55f)))
                        } else if (isToday) {
                            Brush.verticalGradient(listOf(p.accentGold, p.accentGold.copy(alpha = 0.45f)))
                        } else {
                            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.14f)))
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (valSteps > 0) {
                                Text(
                                    text = if (valSteps >= 1000) "\u2066${String.format(Locale.US, "%.1fk", valSteps / 1000f)}\u2069" else "$valSteps",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = if (isToday) p.accentGold else p.textMuted,
                                    maxLines = 1
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height((72 * frac).dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(barColor)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal),
                                color = if (isToday) p.textPrimary else p.textMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Calibration & Precision Controls Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(if (isFa) "کالیبراسیون و تنظیمات دقت" else "Calibration & Accuracy", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)

                // Goal Presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isFa) "هدف قدم روزانه" else "Daily Step Goal", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(4000, 6000, 8000, 10000, 12000, 15000)) { g ->
                            val active = g == settings.dailyStepsGoal
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) p.obsidian else Color.White.copy(alpha = 0.10f))
                                    .border(1.dp, if (active) p.accentGold else Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                                    .clickable { onUpdateSettings { it.copy(dailyStepsGoal = g) } }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text("\u2066${g / 1000}K\u2069", color = p.textPrimary, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }

                // Sensitivity Selector (Anti-shake filter)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isFa) "حساسیت فیلتر ضد لرزش (حالت سنسور IMU)" else "Anti-Shake Sensitivity (IMU Fallback)", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StepSensitivity.entries.forEach { s ->
                            val active = s == settings.stepSensitivity
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) p.obsidian else Color.White.copy(alpha = 0.10f))
                                    .border(1.dp, if (active) p.accentGold else Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                                    .clickable { onUpdateSettings { it.copy(stepSensitivity = s) } }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(s.label(isFa), color = p.textPrimary, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                            }
                        }
                    }
                }

                // Stride Length Calibration Slider
                val strideCm = (settings.calibratedStrideMeters(isRunning = false) * 100.0).roundToInt()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (isFa) "کالیبراسیون طول گام" else "Stride Calibration", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        Text("\u2066$strideCm cm\u2069 (${(settings.strideCalibrationFactor * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = p.accentGold)
                    }
                    Slider(
                        value = settings.strideCalibrationFactor,
                        onValueChange = { v -> onUpdateSettings { it.copy(strideCalibrationFactor = v.coerceIn(0.75f, 1.35f)) } },
                        valueRange = 0.75f..1.35f,
                        colors = SliderDefaults.colors(
                            thumbColor = p.accentGold,
                            activeTrackColor = p.accentGold,
                            inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                        )
                    )
                }

                // Toggles
                PedometerToggleRow(
                    title = if (isFa) "شمارش همیشه فعال در پس‌زمینه" else "Always-On Background Counting",
                    checked = settings.pedometerEnabled,
                    onChecked = { enabled ->
                        onUpdateSettings { it.copy(pedometerEnabled = enabled) }
                        if (enabled) onStartService()
                    }
                )
                PedometerToggleRow(
                    title = if (isFa) "نمایش قدم‌ها در نوتیفیکیشن ثابت" else "Persistent Notification Progress",
                    checked = settings.pedometerNotifEnabled,
                    onChecked = { enabled -> onUpdateSettings { it.copy(pedometerNotifEnabled = enabled) } }
                )
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = p.bgBottom,
            title = { Text(if (isFa) "صفر کردن قدم‌های امروز؟" else "Reset Today's Steps?", color = p.textPrimary) },
            text = { Text(if (isFa) "شمارش امروز به صفر برمی‌گردد ولی سابقه روزهای قبل حفظ می‌شود." else "Today's count will reset to zero. Previous days stay saved.", color = p.textSecondary) },
            confirmButton = {
                TextButton(onClick = { showResetConfirm = false; onResetToday() }) {
                    Text(if (isFa) "صفر کردن" else "Reset", color = p.accentCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(if (isFa) "انصراف" else "Cancel", color = p.textMuted)
                }
            }
        )
    }
}

@Composable
private fun StepMetricInlay(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val p = LocalRsPalette.current
    Row(
        modifier = modifier
            .glassInlay(RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Column {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = p.textPrimary, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted, maxLines = 1)
        }
    }
}

@Composable
private fun PedometerToggleRow(title: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val p = LocalRsPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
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
