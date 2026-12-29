package com.rsrunning.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.domain.ActivityType
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.liquidGlass

fun activityIcon(type: ActivityType): ImageVector = when (type) {
    ActivityType.RUN -> Icons.AutoMirrored.Rounded.DirectionsRun
    ActivityType.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
    ActivityType.TRAIL -> Icons.Rounded.Terrain
    ActivityType.HIKE -> Icons.Rounded.Landscape
    ActivityType.CYCLE -> Icons.AutoMirrored.Rounded.DirectionsBike
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    badgeDot: Boolean = false,
    isObsidian: Boolean = false,
    iconTint: Color? = null
) {
    val p = LocalRsPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(stiffness = 600f, dampingRatio = 0.65f),
        label = "btn_scale"
    )

    val bgMod = if (isObsidian) {
        Modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(p.obsidian)
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
    } else {
        Modifier
            .size(size)
            .scale(scale)
            .liquidGlass(shape = CircleShape, cornerRadius = size / 2, elevation = 6.dp)
    }

    Box(
        modifier = modifier
            .then(bgMod)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint ?: p.textPrimary,
            modifier = Modifier.size(size * 0.48f)
        )
        if (badgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(p.accentCoral)
                    .border(1.2.dp, p.bgTop, CircleShape)
            )
        }
    }
}

@Composable
fun LiquidProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    strokeWidth: Dp = 4.dp,
    activeColor: Color = Color(0xFF14161A),
    centerContent: @Composable () -> Unit
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(stiffness = 120f, dampingRatio = 0.8f),
        label = "ring_progress"
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 2f
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = (this.size.minDimension - strokePx * 2.4f) / 2f
            )
            drawArc(
                color = Color.White.copy(alpha = 0.25f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = animated * 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        centerContent()
    }
}

@Composable
fun WeeklySparkBarChart(
    dailyMeters: List<Double>,
    labels: List<String>,
    todayIndex: Int,
    modifier: Modifier = Modifier
) {
    val p = LocalRsPalette.current
    val maxVal = (dailyMeters.maxOrNull() ?: 1000.0).coerceAtLeast(1000.0)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        dailyMeters.forEachIndexed { i, value ->
            val hasData = value > 0.0
            val ratio = if (hasData) (value / maxVal).toFloat().coerceIn(0.18f, 1f) else 0.16f
            val isToday = i == todayIndex
            val animHeight by animateFloatAsState(
                targetValue = ratio,
                animationSpec = spring(stiffness = 140f),
                label = "bar_$i"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .width(12.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Track capsule
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                    )
                    // Active bar or clean subtle indicator cap
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (hasData) (52f * animHeight).dp else 9.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    isToday && hasData -> Brush.verticalGradient(listOf(p.accentGold, Color.White))
                                    isToday -> Brush.verticalGradient(listOf(p.accentGold, p.accentGold.copy(alpha = 0.65f)))
                                    hasData -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.35f)))
                                    else -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.18f)))
                                }
                            )
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = labels.getOrElse(i) { "" },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) p.textPrimary else p.textMuted,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun GlassMetricPill(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val p = LocalRsPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = p.textPrimary,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = p.textMuted,
            maxLines = 1
        )
    }
}
