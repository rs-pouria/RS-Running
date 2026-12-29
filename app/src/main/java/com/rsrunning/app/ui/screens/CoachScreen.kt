package com.rsrunning.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.domain.IntervalPreset
import com.rsrunning.app.domain.PmcDayPoint
import com.rsrunning.app.domain.TrainingCoachEngine
import com.rsrunning.app.domain.TrainingLoadReport
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.glassInlay
import com.rsrunning.app.ui.theme.liquidGlass
import com.rsrunning.app.util.FormatUtils
import kotlin.math.roundToInt

@Composable
fun CoachScreen(
    settings: UserSettings,
    report: TrainingLoadReport,
    onStartPreset: (IntervalPreset) -> Unit,
    onStartFreeRun: () -> Unit
) {
    val p = LocalRsPalette.current
    val isFa = settings.isFa
    val unit = settings.unitSystem

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 136.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isFa) "مربی هوشمند" else "Smart Coach",
                    style = MaterialTheme.typography.headlineLarge,
                    color = p.textPrimary
                )
                Text(
                    text = if (isFa) "تحلیل بار تمرینی، آمادگی، VDOT و تمرین‌های هدایت‌شده آفلاین" else "On-device load, fitness, VDOT & guided intervals",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textSecondary
                )
            }
        }

        // Today's Adaptive Coach Recommendation Card
        item {
            val rec = report.recommendation
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(26.dp), tintAlphaBoost = 0.06f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(p.obsidian),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = p.accentGold, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isFa) "پیشنهاد امروز" else "Today's Workout",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.accentGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isFa) rec.intensityTagFa else rec.intensityTagEn,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = p.textPrimary,
                        modifier = Modifier
                            .glassInlay(RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = if (isFa) rec.titleFa else rec.titleEn,
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
                Text(
                    text = if (isFa) rec.bodyFa else rec.bodyEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textSecondary
                )
                Button(
                    onClick = {
                        val preset = TrainingCoachEngine.presetById(rec.presetId)
                        if (preset != null) onStartPreset(preset) else onStartFreeRun()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.textPrimary),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = p.accentGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isFa) "شروع این تمرین" else "Start This Session",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Fitness / Fatigue / Form / ACWR Dashboard
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(26.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isFa) "آمادگی و فرم (PMC)" else "Fitness & Form (PMC)",
                        style = MaterialTheme.typography.titleLarge,
                        color = p.textPrimary
                    )
                    if (report.overProgressionWarning) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.accentCoral.copy(alpha = 0.18f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = p.accentCoral, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isFa) "+${report.weekChangePct}% حجم" else "+${report.weekChangePct}% vol", fontSize = 10.sp, color = p.accentCoral, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoachStatInlay(if (isFa) "آمادگی" else "Fitness", "${report.ctl.roundToInt()}", "CTL", p.accentEmerald, Modifier.weight(1f))
                    CoachStatInlay(if (isFa) "خستگی" else "Fatigue", "${report.atl.roundToInt()}", "ATL", p.accentCoral, Modifier.weight(1f))
                    val tsbStr = (if (report.tsb >= 0) "+" else "") + report.tsb.roundToInt()
                    CoachStatInlay(if (isFa) "فرم" else "Form", tsbStr, "TSB", p.accentGold, Modifier.weight(1f))
                    val acwrColor = when {
                        report.acwr > 1.45 -> p.accentCoral
                        report.acwr in 0.8..1.3 -> p.accentEmerald
                        else -> p.textPrimary
                    }
                    CoachStatInlay("ACWR", "%.2f".format(report.acwr), if (isFa) "نسبت" else "Ratio", acwrColor, Modifier.weight(1f))
                }

                if (report.pmcHistory.size >= 4) {
                    PmcChartCanvas(points = report.pmcHistory, ctlColor = p.accentEmerald, atlColor = p.accentCoral)
                }

                // 80/20 Polarized Bar
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (isFa) "تعادل ۸۰/۲۰ (آسان / پرفشار)" else "80/20 Polarized Split", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        Text("\u2066${report.easyPercent}% / ${report.hardPercent}%\u2069", style = MaterialTheme.typography.labelMedium, color = p.textPrimary, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.10f))) {
                        val easyW = (report.easyPercent / 100f).coerceIn(0.05f, 0.95f)
                        Box(modifier = Modifier.weight(easyW).height(9.dp).background(p.accentEmerald))
                        Box(modifier = Modifier.weight((1f - easyW).coerceAtLeast(0.05f)).height(9.dp).background(p.accentGold))
                    }
                }
            }
        }

        // VDOT & Race Time Predictor + Training Pace Zones
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(26.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Speed, null, tint = p.accentGold, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isFa) "پیش‌بینی مسابقه و VDOT" else "VDOT & Race Predictor", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    }
                    if (report.vdot > 0.0) {
                        Text(
                            text = "VDOT ${"%.1f".format(report.vdot)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = p.obsidian,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(p.accentGold).padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                if (report.racePredictions.isEmpty()) {
                    Text(
                        text = if (isFa) "برای محاسبه دقیق VDOT، پیش‌بینی زمان ۵K تا ماراتن و نواحی پیس تمرینی، یک دویدن حداقل ۸۰۰ متری ثبت یا فایل GPX وارد کنید." else "Log or import a real run of at least 800m to unlock your VDOT, race finish predictions, and custom pace zones.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textSecondary
                    )
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        report.racePredictions.forEach { pred ->
                            Column(
                                modifier = Modifier.weight(1f).glassInlay(RoundedCornerShape(14.dp)).padding(vertical = 9.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(pred.label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                Text(FormatUtils.formatDuration((pred.predictedSec * 1000.0).toLong()), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary, maxLines = 1)
                            }
                        }
                    }

                    // 5 Jack Daniels Training Pace Zones
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        report.paceZones.forEach { z ->
                            Row(
                                modifier = Modifier.fillMaxWidth().glassInlay(RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(p.obsidian), contentAlignment = Alignment.Center) {
                                        Text(z.code, color = p.accentGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isFa) z.nameFa else z.nameEn, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                                }
                                Text(
                                    text = "\u2066${FormatUtils.formatPace(z.minSecPerKm, unit)}–${FormatUtils.formatPace(z.maxSecPerKm, unit)}${unit.paceUnit}\u2069",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = p.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Guided Interval Workouts Header
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bolt, null, tint = p.accentGold, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (isFa) "تمرین‌های اینتروال هدایت‌شده" else "Guided Interval Workouts", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
            }
        }

        items(TrainingCoachEngine.intervalPresets, key = { it.id }) { preset ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(22.dp))
                    .clickable { onStartPreset(preset) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(preset.title(isFa), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                    Text(preset.subtitle(isFa), style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                }
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(p.obsidian).border(1.dp, p.accentGold.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = p.accentGold, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun CoachStatInlay(label: String, value: String, sub: String, tint: Color, modifier: Modifier = Modifier) {
    val p = LocalRsPalette.current
    Column(
        modifier = modifier.glassInlay(RoundedCornerShape(14.dp)).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = tint, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = p.textPrimary, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = p.textMuted, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
private fun PmcChartCanvas(points: List<PmcDayPoint>, ctlColor: Color, atlColor: Color) {
    val maxVal = points.maxOf { maxOf(it.ctl, it.atl) }.coerceAtLeast(10.0)
    Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
        val w = size.width
        val h = size.height
        val step = w / (points.size - 1).coerceAtLeast(1)

        val ctlPath = Path()
        val atlPath = Path()
        val fillCtl = Path()

        points.forEachIndexed { idx, pt ->
            val x = idx * step
            val yCtl = h - ((pt.ctl / maxVal).toFloat() * h * 0.85f) - 4f
            val yAtl = h - ((pt.atl / maxVal).toFloat() * h * 0.85f) - 4f
            if (idx == 0) {
                ctlPath.moveTo(x, yCtl)
                atlPath.moveTo(x, yAtl)
                fillCtl.moveTo(x, h)
                fillCtl.lineTo(x, yCtl)
            } else {
                ctlPath.lineTo(x, yCtl)
                atlPath.lineTo(x, yAtl)
                fillCtl.lineTo(x, yCtl)
            }
        }
        fillCtl.lineTo(w, h)
        fillCtl.close()

        drawPath(fillCtl, brush = Brush.verticalGradient(listOf(ctlColor.copy(alpha = 0.25f), Color.Transparent)))
        drawPath(ctlPath, color = ctlColor, style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(atlPath, color = atlColor.copy(alpha = 0.9f), style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, h - 1f), Offset(w, h - 1f), strokeWidth = 1f)
    }
}
