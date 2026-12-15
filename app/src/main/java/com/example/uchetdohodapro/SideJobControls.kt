package com.example.uchetdohodapro

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val SideJobBlue = Color(0xFF66B7EF)

/** A local editor toggle, independent of the existing group selection and shift picker. */
@Composable
internal fun DayEditorHeader(
    title: String,
    isSideJob: Boolean,
    enabled: Boolean,
    showFirstHint: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("side_job_ui", Context.MODE_PRIVATE) }
    var hint by remember(showFirstHint) {
        mutableStateOf(showFirstHint && !prefs.getBoolean("editor_hint_seen", false))
    }
    val visible = LocalScreenVisible.current
    var presented by remember { mutableStateOf(false) }
    LaunchedEffect(hint, visible) {
        if (hint && visible && !presented) {
            if (prefs.getBoolean("editor_hint_seen", false)) hint = false
            else {
                presented = true
                prefs.edit().putBoolean("editor_hint_seen", true).apply()
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), color = Color(0xFFFF8A24),
                fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isSideJob) Color(0xFF203A4C) else Color(0xFF272C30),
                border = BorderStroke(1.dp, if (isSideJob) SideJobBlue else Color(0xFF42484E))
            ) {
                IconToggleButton(
                    checked = isSideJob,
                    enabled = enabled,
                    onCheckedChange = { hint = false; onToggle(it) },
                    modifier = Modifier.size(48.dp).semantics {
                        contentDescription = "Подработка"
                        stateDescription = if (isSideJob) "Включена" else "Выключена"
                    }
                ) {
                    val tint = when {
                        !enabled -> Color(0xFF70777D)
                        isSideJob -> SideJobBlue
                        else -> Color(0xFFB8BEC3)
                    }
                    Canvas(Modifier.size(25.dp)) {
                        val u = size.width / 24f
                        val line = Stroke(width = 1.7f * u)
                        drawRoundRect(tint, Offset(8f*u, 2f*u), Size(8f*u, 6f*u), CornerRadius(1.7f*u), style = line)
                        drawRoundRect(tint, Offset(2f*u, 7f*u), Size(20f*u, 15f*u), CornerRadius(2f*u), style = line)
                        drawLine(tint, Offset(2f*u, 13f*u), Offset(22f*u, 13f*u), strokeWidth = 1.5f*u)
                        drawRoundRect(tint, Offset(10f*u, 12f*u), Size(4f*u, 3f*u), CornerRadius(0.7f*u))
                    }
                }
            }
        }
        if (isSideJob) Text("ПОДРАБОТКА · вне вахты", color = SideJobBlue,
            style = MaterialTheme.typography.labelMedium, modifier = Modifier.align(Alignment.End))
        if (hint) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF203A4C),
                border = BorderStroke(1.dp, SideJobBlue), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Нажми на значок портфеля в правом верхнем углу, чтобы отметить день как подработку.",
                        color = Color(0xFFD8EFFF), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { hint = false }, colors = ButtonDefaults.textButtonColors(contentColor = SideJobBlue)) { Text("Понятно") }
                }
            }
        }
    }
}
