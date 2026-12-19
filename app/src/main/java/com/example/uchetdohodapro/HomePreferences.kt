package com.example.uchetdohodapro

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal enum class HomeBlock(val label: String) {
    INCOME("Заработок за вахту"), PROGRESS("Прогресс вахты"), SUMMARY("Рабочие дни и вахты"), AGENCY("Кадры 24"),
    RECENT("Последние записи")
}
internal class IncomePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("income_display_preferences", Context.MODE_PRIVATE)
    var hidden by mutableStateOf(HomeBlock.values().filter { !prefs.getBoolean("home_${it.name}", true) }.toSet())
        private set
    var motivation by mutableStateOf(prefs.getBoolean("motivation_enabled", true))
        private set
    fun visible(block: HomeBlock) = block !in hidden
    fun setVisible(block: HomeBlock, visible: Boolean) {
        hidden = if (visible) hidden - block else hidden + block
        prefs.edit().putBoolean("home_${block.name}", visible).apply()
    }
    fun setMotivationEnabled(enabled: Boolean) {
        motivation = enabled
        prefs.edit().putBoolean("motivation_enabled", enabled).apply()
    }
    fun resetHome() { HomeBlock.values().forEach { setVisible(it, true) } }
}
internal val LocalIncomePreferences = compositionLocalOf<IncomePreferences> { error("IncomePreferencesHost missing") }
@Composable
internal fun IncomePreferencesHost(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { IncomePreferences(context) }
    CompositionLocalProvider(LocalIncomePreferences provides prefs, content = content)
}
@Composable
internal fun HomePreferencesCard() {
    val prefs = LocalIncomePreferences.current
    var expanded by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().seasonalCard(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Персонализация", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Text(if (expanded) "Свернуть настройки главного экрана" else "Настройка главного экрана")
            }
            if (expanded) {
                Text("Скрытие карточек не изменяет данные и расчёты. Добавление дня и история всегда доступны.", style = MaterialTheme.typography.bodySmall)
                HomeBlock.values().forEach { block ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(block.label, Modifier.weight(1f))
                        Switch(checked = prefs.visible(block), onCheckedChange = { prefs.setVisible(block, it) })
                    }
                }
                TextButton(onClick = prefs::resetHome) { Text("Показать все карточки") }
                HorizontalDivider()
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Мотивационные подсказки")
                    Text("Личные цели и рекорды в редакторе дня", style = MaterialTheme.typography.bodySmall, color = Color(0xFF9DA5AB))
                }
                Switch(checked = prefs.motivation, onCheckedChange = prefs::setMotivationEnabled)
            }
        }
    }
}
