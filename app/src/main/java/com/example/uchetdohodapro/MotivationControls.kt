package com.example.uchetdohodapro

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.uchetdohodapro.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun WorkDayEntity.motivationDay(): MotivationDay? {
    val date = parseStoredDate(date) ?: return null
    val metrics = groups().flatMap { group -> group.entries().mapNotNull { entry ->
        entry.value?.takeIf { it.isFinite() && it >= 0 }?.let { value ->
            MotivationMetric(MotivationKey(group.id, entry.definition.id), entry.definition.name, value, entry.definition.rate)
        }
    } }
    return MotivationDay(date, isSideJob, metrics)
}

@Composable
internal fun DayMotivation(draft: WorkDayEntity?, valid: Boolean = true) {
    val prefs = LocalIncomePreferences.current
    if (!LocalScreenVisible.current || !prefs.motivation || draft == null || !valid || !draft.calculateIncome().isFinite() || draft.calculateIncome() <= 0) return
    val days = LocalIncomeSnapshot.current.days
    // Parse stored group JSON once per snapshot, outside the UI thread; never include the record being edited.
    val history by produceState<List<MotivationDay>?>(null, days, draft.id) {
        value = null
        value = withContext(Dispatchers.Default) { days.asSequence().filter { draft.id == 0L || it.id != draft.id }.mapNotNull { it.motivationDay() }.toList() }
    }
    var suggestion by remember(draft.id, draft.date, draft.isSideJob) { mutableStateOf<MotivationHint?>(null) }
    LaunchedEffect(draft, history) {
        val loaded = history ?: return@LaunchedEffect
        // Wait for a short typing pause. Do not recalculate on every frame or flash a new template per digit.
        delay(300)
        suggestion = withContext(Dispatchers.Default) { draft.motivationDay()?.let { chooseMotivation(it, loaded) } }
    }
    val current = suggestion ?: return
    // Do not display a goal which is already reached while the next calculation is pending.
    if (current.goal != null && draft.calculateIncome() >= current.goal) return
    Crossfade(targetState = current, animationSpec = tween(180), label = "motivation") { item ->
        val gold = item.kind == MotivationKind.RECORD
        val tint = when (item.kind) {
            MotivationKind.RECORD, MotivationKind.NEAR_RECORD -> Color(0xFFEBC55A)
            MotivationKind.ABOVE, MotivationKind.ACHIEVED, MotivationKind.GROWTH, MotivationKind.COMPARE -> Color(0xFF43D17D)
            MotivationKind.GOAL -> Color(0xFFFF8A24)
            MotivationKind.SUPPORT -> Color(0xFF9DA5AB)
        }
        val glow = remember { Animatable(0.04f) }
        LaunchedEffect(gold) {
            if (gold) { glow.animateTo(0.24f, tween(250)); glow.animateTo(0.13f, tween(500)) }
            else glow.snapTo(0.04f)
        }
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).background(tint.copy(alpha = glow.value), RoundedCornerShape(12.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (item.goal != null && item.remaining != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Ближайшая цель", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(formatRubles(item.goal), color = tint, fontWeight = FontWeight.Medium)
                }
                val progress by animateFloatAsState(((item.goal - item.remaining) / item.goal).toFloat().coerceIn(0f, 1f), tween(220), label = "goal progress")
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = tint, trackColor = Color(0xFF383D40))
            }
            Text(item.text, color = tint, fontWeight = FontWeight.Medium)
            item.remaining?.let { Text("До цели осталось ${formatRubles(it)}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF9DA5AB)) }
        }
    }
}
