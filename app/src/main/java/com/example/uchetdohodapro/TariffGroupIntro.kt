package com.example.uchetdohodapro

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal const val TARIFF_GROUP_INTRO_SEEN = "own_group_intro_seen"
private val introOrange = Color(0xFFFF8A24)
private val introPanel = Color(0xFF1C2023)
private val introText = Color(0xFFF4F5F6)
private val introMuted = Color(0xFF9DA5AB)
private val introGreen = Color(0xFF43D17D)

/** Only the visible button's halo animates; its layout and text never move.
 * No frame clock is requested for the retained/hidden tariff pages.
 */
@Composable
internal fun CreateGroupPulseButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    animate: Boolean = true
) {
    val pulse = if (LocalScreenVisible.current && enabled && animate) {
        val transition = rememberInfiniteTransition(label = "createGroupPulse")
        transition.animateFloat(
            initialValue = 0.18f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "createGroupHalo"
        )
    } else rememberUpdatedState(0f)

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .drawBehind {
                // Read animated state during drawing only; no per-frame recomposition/measurement.
                val inset = 1.5.dp.toPx()
                val halo = pulse.value
                if (halo > 0f && size.width > inset * 2 && size.height > inset * 2) {
                    drawRoundRect(
                        color = introOrange.copy(alpha = halo),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(17.dp.toPx()),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }
            .padding(4.dp)
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = introOrange, contentColor = Color(0xFF111315))
    ) {
        Text("+ Создать свою группу", fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun TariffGroupIntroDialog(
    onDismiss: () -> Unit,
    onCreateGroup: () -> Unit,
    createEnabled: Boolean = true
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = Color(0xFF111315),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(44.dp).background(Color(0xFF30251C), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(25.dp)) {
                        val w = size.width
                        val h = size.height
                        val folder = Path().apply {
                            moveTo(w * 0.10f, h * 0.24f)
                            lineTo(w * 0.43f, h * 0.24f)
                            lineTo(w * 0.54f, h * 0.35f)
                            lineTo(w * 0.91f, h * 0.35f)
                            lineTo(w * 0.91f, h * 0.83f)
                            lineTo(w * 0.10f, h * 0.83f)
                            close()
                        }
                        drawPath(folder, introOrange, style = Stroke(1.8.dp.toPx()))
                        drawLine(introOrange, Offset(w * 0.39f, h * 0.59f), Offset(w * 0.64f, h * 0.59f), strokeWidth = 2.dp.toPx())
                        drawLine(introOrange, Offset(w * 0.515f, h * 0.47f), Offset(w * 0.515f, h * 0.71f), strokeWidth = 2.dp.toPx())
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Создайте свою группу тарифов", color = introOrange, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Настройте приложение под свою работу", color = introMuted, fontSize = 13.sp)
                }
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Для разных складов, отделов или условий работы вы можете создавать собственные группы и устанавливать индивидуальные тарифы.",
                    color = introText,
                    style = MaterialTheme.typography.bodyMedium
                )
                Column(
                    Modifier.fillMaxWidth().background(introPanel, RoundedCornerShape(14.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text("Например: Склад №1", color = introMuted, style = MaterialTheme.typography.labelLarge)
                    listOf("Пики" to "3,50 ₽", "Вес" to "1,20 ₽/кг", "Боксы" to "15 ₽").forEach { (name, rate) ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(name, color = introText, modifier = Modifier.weight(1f))
                            Text(rate, color = introGreen, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                CreateGroupPulseButton(onClick = onCreateGroup, enabled = createEnabled)
                TextButton(onClick = onDismiss) {
                    Text("Понятно, продолжить", color = introMuted)
                }
            }
        }
    )
}
