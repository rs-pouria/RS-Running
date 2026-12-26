package com.rsrunning.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsrunning.app.R
import com.rsrunning.app.data.UserSettings
import com.rsrunning.app.ui.theme.LocalRsPalette
import com.rsrunning.app.ui.theme.liquidGlass

@Composable
fun OnboardingScreen(
    initial: UserSettings,
    onLanguagePick: (String) -> Unit,
    onComplete: (name: String, weightKg: Float, heightCm: Int, weeklyGoalKm: Float, lang: String) -> Unit
) {
    val p = LocalRsPalette.current
    var lang by remember { mutableStateOf(initial.language) }
    val isFa = lang == "fa"
    var name by remember { mutableStateOf(initial.userName) }
    var weight by remember { mutableStateOf(initial.weightKg.toInt().toString()) }
    var height by remember { mutableStateOf(initial.heightCm.toString()) }
    var goal by remember { mutableStateOf(initial.weeklyGoalKm.toInt().toString()) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = p.textPrimary,
        unfocusedTextColor = p.textPrimary,
        focusedLabelColor = p.accentGold,
        unfocusedLabelColor = p.textSecondary,
        focusedBorderColor = p.accentGold,
        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
        cursorColor = p.accentGold
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.brand_logo),
            contentDescription = "RS Running",
            modifier = Modifier
                .size(88.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = "RS Running",
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = p.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isFa) "ردیابی دقیق، شیشه مایع، کاملاً محلی روی گوشی شما" else "Precision GPS tracking. Liquid Glass. 100% local.",
            style = MaterialTheme.typography.bodyLarge,
            color = p.textSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        // Language Selection Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(22.dp), cornerRadius = 22.dp)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("fa" to "فارسی (RTL)", "en" to "English").forEach { (code, label) ->
                val active = lang == code
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) p.obsidian else Color.Transparent)
                        .clickable {
                            lang = code
                            onLanguagePick(code)
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) p.accentGold else p.textSecondary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(if (isFa) "نام شما (اختیاری)" else "Your name (optional)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it.filter(Char::isDigit).take(3) },
                    label = { Text(if (isFa) "وزن (kg)" else "Weight (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = height,
                    onValueChange = { height = it.filter(Char::isDigit).take(3) },
                    label = { Text(if (isFa) "قد (cm)" else "Height (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it.filter(Char::isDigit).take(3) },
                label = { Text(if (isFa) "هدف هفتگی (کیلومتر)" else "Weekly goal (km)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(Icons.Rounded.Lock, null, tint = p.accentEmerald, modifier = Modifier.size(15.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                    text = if (isFa) "تمام اطلاعات فقط روی گوشی شما ذخیره می‌شود — بدون ثبت‌نام یا کلود." else "All data stays strictly on your phone — no account, no cloud.",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.accentEmerald
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = {
                onComplete(
                    name.trim(),
                    (weight.toFloatOrNull() ?: 72f).coerceIn(30f, 220f),
                    (height.toIntOrNull() ?: 176).coerceIn(120, 230),
                    (goal.toFloatOrNull() ?: 25f).coerceIn(3f, 400f),
                    lang
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = p.obsidian, contentColor = p.textPrimary),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .border(1.dp, p.accentGold.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
        ) {
            Text(
                text = if (isFa) "ورود به RS Running" else "Enter RS Running",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
    }
}
