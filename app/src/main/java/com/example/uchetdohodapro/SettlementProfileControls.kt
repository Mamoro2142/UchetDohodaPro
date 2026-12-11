package com.example.uchetdohodapro

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private const val PREFS = "settlement_profile"

internal fun loadSettlementProfile(context: Context): SettlementProfile =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).let { prefs ->
        SettlementProfile(
            fullName = prefs.getString("full_name", "").orEmpty(),
            inn = prefs.getString("inn", "").orEmpty(),
            number = prefs.getString("number", "").orEmpty(),
            includeRestDates = prefs.getBoolean("include_rest_dates", true)
        )
    }

internal fun saveSettlementProfile(context: Context, profile: SettlementProfile) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putString("full_name", profile.fullName.trim())
        .putString("inn", profile.inn.trim())
        .putString("number", profile.number.trim())
        .putBoolean("include_rest_dates", profile.includeRestDates)
        .apply()
}

@Composable
internal fun SettlementProfileCard() {
    val context = LocalContext.current
    var current by remember { mutableStateOf(loadSettlementProfile(context)) }
    var editing by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().seasonalCard(18.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Данные для расчёта", style = MaterialTheme.typography.titleMedium)
            Text("ФИО, ИНН и номер для автоматического заполнения заявления.", style = MaterialTheme.typography.bodySmall)
            Text(if (current.includeRestDates) "Выходные: количество и даты" else "Выходные: только количество", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { current = loadSettlementProfile(context); editing = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Настроить данные для расчёта")
            }
        }
    }
    if (editing) {
        var name by rememberSaveable { mutableStateOf(current.fullName) }
        var inn by rememberSaveable { mutableStateOf(current.inn) }
        var number by rememberSaveable { mutableStateOf(current.number) }
        var detailed by rememberSaveable { mutableStateOf(current.includeRestDates) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Данные для расчёта") },
            text = {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("ФИО") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(inn, { inn = it }, label = { Text("ИНН") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(number, { number = it }, label = { Text("Номер") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    HorizontalDivider()
                    Text("Формат выходных", style = MaterialTheme.typography.titleSmall)
                    listOf(true, false).forEach { includeDates ->
                        Row(Modifier.fillMaxWidth().selectable(selected = detailed == includeDates, onClick = { detailed = includeDates }, role = Role.RadioButton).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = detailed == includeDates, onClick = null)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(if (includeDates) "Количество и даты" else "Только количество")
                                Text(if (includeDates) "Количество выходных: 2\nДни выходные: 05.11.2026, 12.11.2026" else "Количество выходных: 2", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Text("Данные сохраняются на этом устройстве. Поля можно оставить пустыми.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = {
                val profile = SettlementProfile(name, inn, number, detailed)
                saveSettlementProfile(context, profile)
                current = loadSettlementProfile(context)
                editing = false
            }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Отмена") } }
        )
    }
}
