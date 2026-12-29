package com.rsrunning.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.VazirmatnFamily
import com.rsrunning.app.ui.theme.frostedGlassDock

enum class NavTab(val route: String, val labelEn: String, val labelFa: String, val icon: ImageVector) {
    HOME("home", "Home", "خانه", Icons.Rounded.Home),
    ACTIVITY("activity", "Feed", "تاریخچه", Icons.Rounded.Timeline),
    TRACK("track", "Track", "ردیابی", Icons.Rounded.PlayArrow),
    COACH("coach", "Coach", "مربی", Icons.Rounded.AutoAwesome),
    PROFILE("profile", "Profile", "پروفایل", Icons.Rounded.PersonOutline);

    fun label(isFa: Boolean): String = if (isFa) labelFa else labelEn
}

/**
 * Floating Apple-grade Liquid Glass dock powered by official Haze `CupertinoMaterials.regular`
 * live GPU backdrop blur with expanding obsidian active pill. Compact proportions fit cleanly
 * on every Android screen width down to 360dp.
 */
@Composable
fun FloatingGlassNavBar(
    currentTab: NavTab,
    isFa: Boolean,
    isTrackingLive: Boolean,
    onSelect: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalRsPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to p.bgBottom.copy(alpha = 0.50f),
                    1f to p.bgBottom.copy(alpha = 0.84f)
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .frostedGlassDock(shape = RoundedCornerShape(36.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .animateContentSize(animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val interaction = remember { MutableInteractionSource() }
                if (selected) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(28.dp))
                            .background(p.obsidian)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
                            .clickable(interactionSource = interaction, indication = null) { onSelect(tab) }
                            .padding(start = 12.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tab.label(isFa),
                            color = p.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = VazirmatnFamily,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF6F8FB)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label(isFa),
                                tint = p.obsidian,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(interactionSource = interaction, indication = null) { onSelect(tab) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label(isFa),
                            tint = if (tab == NavTab.TRACK && isTrackingLive) p.accentGold else p.textPrimary.copy(alpha = 0.90f),
                            modifier = Modifier.size(19.dp)
                        )
                        if (tab == NavTab.TRACK && isTrackingLive) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(7.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(p.accentEmerald)
                            )
                        }
                    }
                }
            }
        }
    }
}
