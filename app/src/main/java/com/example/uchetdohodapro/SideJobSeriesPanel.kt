package com.example.uchetdohodapro

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.uchetdohodapro.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable
internal fun SideJobSeriesPanel(days: List<WorkDayEntity>) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    val visible = LocalScreenVisible.current
    LaunchedEffect(visible) { today = LocalDate.now(); while (visible) { delay(30_000); today = LocalDate.now() } }
    val series = remember(days, today) { sideJobSeries(days, today) }
    if (series.isEmpty()) return
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val dao = remember(context) { WorkDatabase.getInstance(context).workDao() }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<SideJobSeries?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val blue = Color(0xFF66B7EF)
    val green = Color(0xFF43D17D)
    val fmt = DateTimeFormatter.ofPattern("dd.MM.uuuu")
    HorizontalDivider()
    Text("Подработки", style = MaterialTheme.typography.titleLarge, color = blue)
    Text("Менее 5 дней между датами — одна серия. Через 5 дней без новой подработки серия завершена.", style = MaterialTheme.typography.bodySmall)
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    series.withIndex().toList().asReversed().forEach { (index, item) -> key(item.days.first().id) {
        var expanded by remember { mutableStateOf(!item.closed) }
        Card(Modifier.fillMaxWidth().seasonalCard()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Подработка №${index + 1}", color = blue, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(if (item.closed) "Завершена" else "Активна", color = if (item.closed) MaterialTheme.colorScheme.onSurfaceVariant else green, style = MaterialTheme.typography.bodySmall)
                }
                Text("${item.start.format(fmt)} — ${if (item.closed) item.end.format(fmt) else "по настоящее время"}")
                Text(formatRubles(item.income), color = green, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) { Text("Смены", style = MaterialTheme.typography.bodySmall); Text(item.count.toString(), style = MaterialTheme.typography.titleLarge) }
                    Column(Modifier.weight(1f)) { Text("Средний доход", style = MaterialTheme.typography.bodySmall); Text(formatRubles(item.income / item.count), style = MaterialTheme.typography.titleMedium) }
                }
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) { Text("Рабочие дни · ${item.count} ${if (expanded) "▴" else "▾"}") }
                if (expanded) {
                    val worked = item.days.mapNotNull { parseStoredDate(it.date) }.toSet()
                    val from = maxOf(item.start, item.end.minusDays(13))
                    if (from > item.start) Text("Последние 14 календарных дней серии", style = MaterialTheme.typography.bodySmall)
                    val dates = (0..ChronoUnit.DAYS.between(from, item.end).toInt()).map { from.plusDays(it.toLong()) }
                    dates.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            week.forEach { date ->
                                Column(Modifier.weight(1f).background(if (date in worked) Color(0xFF244B61) else Color(0xFF30343A), RoundedCornerShape(6.dp)).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(date.dayOfMonth.toString(), color = if (date in worked) blue else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(if (date in worked) "✓" else "·", color = if (date in worked) blue else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    item.days.forEach { day ->
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(parseStoredDate(day.date)?.format(fmt) ?: day.date)
                                Text(day.groups().joinToString(", ") { it.name }, color = Color(0xFFFF8A24), style = MaterialTheme.typography.bodySmall)
                            }
                            Text(formatRubles(day.calculateIncome()), color = green)
                        }
                    }
                }
                if (!item.closed) OutlinedButton(onClick = { pending = item }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Завершить серию подработок") }
                else Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                    if (!busy) { busy = true; error = ""; scope.launch {
                        try {
                            dao.closeSideJobSeries(item.ids, LocalDate.now())
                            clipboard.setText(AnnotatedString(sideJobSettlementText(item, loadSettlementProfile(context))))
                            Toast.makeText(context, "Заявление на расчёт скопировано", Toast.LENGTH_SHORT).show()
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) { error = e.message ?: "Не удалось подготовить расчёт" }
                        finally { busy = false }
                    } }
                }) { Text("Прошу поставить на расчёт") }
            }
        }
    } }
    pending?.let { item ->
        AlertDialog(onDismissRequest = { if (!busy) pending = null }, title = { Text("Завершить подработки?") },
            text = { Text("Следующая подработка начнёт новую серию. Состав текущей серии будет сохранён.") },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                if (!busy) { busy = true; error = ""; scope.launch {
                    try { dao.closeSideJobSeries(item.ids, LocalDate.now()); pending = null }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { error = e.message ?: "Не удалось завершить серию"; pending = null }
                    finally { busy = false }
                } }
            }) { Text("Завершить") } }, dismissButton = { TextButton(enabled = !busy, onClick = { pending = null }) { Text("Отмена") } })
    }
}
