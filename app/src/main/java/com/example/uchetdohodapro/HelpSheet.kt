package com.example.uchetdohodapro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val HelpOrange = Color(0xFFFF8A24)
private val HelpPanel = Color(0xFF1C2023)
private val HelpDark = Color(0xFF111315)
private val HelpMuted = Color(0xFF9DA5AB)
private val HelpText = Color(0xFFF4F5F6)
private val HelpGreen = Color(0xFF43D17D)

// A real 16 dp chevron: stable dimensions regardless of font or text scaling.
@Composable
private fun HelpChevron(expanded: Boolean) {
    Canvas(Modifier.size(16.dp)) {
        val path = Path().apply {
            moveTo(size.width * .20f, size.height * (if (expanded) .62f else .38f))
            lineTo(size.width * .50f, size.height * (if (expanded) .32f else .68f))
            lineTo(size.width * .80f, size.height * (if (expanded) .62f else .38f))
        }
        drawPath(path, HelpOrange, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun HelpButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp).semantics { contentDescription = "Открыть подсказки" }) {
        Box(Modifier.size(29.dp).border(1.5.dp, HelpOrange, CircleShape), contentAlignment = Alignment.Center) {
            Text("?", color = HelpOrange, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HelpSheet(onDismiss: () -> Unit) {
    val visible = LocalScreenVisible.current
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query) { searchHelp(query) }
    val searching = query.isNotBlank()
    var toggledCategories by remember(query) { mutableStateOf(setOf<String>()) }
    var expandedTopics by remember(query) { mutableStateOf(setOf<String>()) }
    var preview by remember { mutableStateOf<HelpStep?>(null) }
    val focus = LocalFocusManager.current
    val dismiss by rememberUpdatedState(onDismiss)
    // In the same window: the prepared sheet is simply placed over Home, no Dialog/Window creation on tap.
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.48f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClick = { focus.clearFocus(force = true); onDismiss() }))
        Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.94f).imePadding(),
            color = HelpPanel, contentColor = HelpText,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit) {
                var drag = 0f
                detectVerticalDragGestures(onDragStart = { drag = 0f },
                    onVerticalDrag = { change, amount -> drag += amount; change.consume() },
                    onDragEnd = { if (drag > 48.dp.toPx()) dismiss() })
            }, contentAlignment = Alignment.Center) {
                Box(Modifier.width(32.dp).height(4.dp).background(HelpMuted, RoundedCornerShape(4.dp)))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Подсказки", fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.semantics { contentDescription = "Закрыть подсказки" }) { Text("×", fontSize = 25.sp, color = HelpMuted) }
            }
            Text("Инструкции по работе в приложении", color = HelpMuted, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                singleLine = true, label = { Text("Поиск по подсказкам") }, placeholder = { Text("Например, вахта") },
                leadingIcon = { Text("⌕", color = HelpOrange, fontSize = 23.sp) },
                trailingIcon = if (query.isNotEmpty()) ({ IconButton(onClick = { query = "" }, modifier = Modifier.semantics { contentDescription = "Очистить поиск" }) { Text("×", fontSize = 22.sp) } }) else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }))
            Text(if (searching) "Найдено: ${results.sumOf { it.topics.size }} · Разделов: ${results.size}" else "Всего подсказок: ${helpCatalog.sumOf { it.topics.size }}",
                color = HelpMuted, style = MaterialTheme.typography.bodySmall)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (results.isEmpty()) item {
                    Text("Ничего не найдено. Попробуй другое слово: тариф, вахта, акт, копия.", color = HelpMuted, modifier = Modifier.padding(vertical = 16.dp))
                }
                results.forEach { category ->
                    val open = searching != (category.name in toggledCategories)
                    item(key = "category:${category.name}", contentType = "helpCategory") {
                        // No animated winter decoration per row. Keep the existing dark palette.
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF272C30)),
                            border = BorderStroke(1.dp, Color(0xFF41464A))) {
                            Row(Modifier.fillMaxWidth().semantics { stateDescription = if (open) "Раскрыто" else "Свёрнуто" }
                                .clickable(role = Role.Button) {
                                    focus.clearFocus()
                                    toggledCategories = if (category.name in toggledCategories) toggledCategories - category.name else toggledCategories + category.name
                                }.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(category.name, color = HelpOrange, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(category.topics.size.toString(), color = HelpMuted, style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.semantics { contentDescription = "Подсказок: ${category.topics.size}" })
                                HelpChevron(open)
                            }
                        }
                    }
                    // Each question is an independent lazy item. Closed sections do not create their contents.
                    if (open) category.topics.forEach { topic ->
                        item(key = "topic:${category.name}:${topic.question}", contentType = "helpTopic") {
                            val expanded = topic.question in expandedTopics
                            Box(Modifier.padding(start = 8.dp)) {
                                HelpTopicCard(topic, expanded, onToggle = {
                                    focus.clearFocus()
                                    expandedTopics = if (expanded) expandedTopics - topic.question else expandedTopics + topic.question
                                }, onPreview = { preview = it })
                            }
                        }
                    }
                }
            }
        }
        }
        if (visible) preview?.let { step ->
            AlertDialog(onDismissRequest = { preview = null }, title = { Text(step.screen) }, text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HelpMiniScreen(step, large = true)
                    Text(step.instruction)
                    Text("Схематичное изображение интерфейса", color = HelpMuted, style = MaterialTheme.typography.bodySmall)
                }
            }, confirmButton = { TextButton(onClick = { preview = null }) { Text("Закрыть") } })
        }
    }
}

@Composable
private fun HelpTopicCard(topic: HelpTopic, expanded: Boolean, onToggle: () -> Unit, onPreview: (HelpStep) -> Unit) {
    Column(Modifier.fillMaxWidth().background(HelpPanel, RoundedCornerShape(12.dp))
        .border(1.dp, if (expanded) HelpOrange else Color(0xFF41464A), RoundedCornerShape(12.dp))) {
        Row(Modifier.fillMaxWidth().semantics { stateDescription = if (expanded) "Раскрыто" else "Свёрнуто" }.clickable(role = Role.Button, onClick = onToggle).heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(topic.question, color = HelpText, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(6.dp))
            HelpChevron(expanded)
        }
        if (expanded) {
            Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(topic.note, color = HelpMuted, style = MaterialTheme.typography.bodySmall)
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth >= 450.dp) 3 else 2
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        topic.steps.chunked(columns).forEachIndexed { rowIndex, steps ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                steps.forEachIndexed { index, step ->
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box(Modifier.fillMaxWidth().clickable(role = Role.Button) { onPreview(step) }) { HelpMiniScreen(step) }
                                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Box(Modifier.size(19.dp).background(HelpOrange, CircleShape), contentAlignment = Alignment.Center) {
                                                Text((rowIndex * columns + index + 1).toString(), color = HelpDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text(step.instruction, color = HelpText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                                repeat(columns - steps.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                Text("Нажми на миниатюру, чтобы увеличить", color = HelpMuted, fontSize = 10.sp)
            }
        }
    }
}

/** Compact vector-like illustrations, not screenshots: no private data or bitmap assets. */
@Composable
private fun HelpMiniScreen(step: HelpStep, large: Boolean = false) {
    val small = if (large) 12.sp else 9.sp
    val normal = if (large) 15.sp else 11.sp
    val padding = if (large) 12.dp else 7.dp
    val shape = RoundedCornerShape(10.dp)
    Column(Modifier.fillMaxWidth().heightIn(min = if (large) 180.dp else 112.dp).background(HelpDark, shape)
        .border(1.dp, Color(0xFF5A6064), shape).padding(padding), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (step.screen == "Вкладки") {
            Text("УЧЁТ ДОХОДА", fontSize = small, color = HelpOrange, fontWeight = FontWeight.Bold)
            Text(step.control, color = HelpText, fontSize = normal, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(if (large) 25.dp else 10.dp))
            Row(Modifier.fillMaxWidth().background(HelpPanel, RoundedCornerShape(6.dp)).padding(3.dp)) {
                listOf("Главная" to "⌂", "Вахта" to "▣", "Статистика" to "▥", "Профиль" to "⚙").forEach { (name, symbol) ->
                    val selected = name == step.control
                    Column(Modifier.weight(1f).then(if (selected) Modifier.border(1.dp, HelpOrange, RoundedCornerShape(5.dp)) else Modifier).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(symbol, color = if (selected) HelpOrange else HelpMuted, fontSize = normal)
                        Text(if (large) name else when (name) { "Статистика" -> "Стат."; "Главная" -> "Дом"; else -> name }, fontSize = if (large) 9.sp else 7.sp, color = if (selected) HelpOrange else HelpMuted, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            Text(step.screen, color = HelpText, fontSize = normal, fontWeight = FontWeight.Bold)
            // Context above the highlighted control follows the actual app's sections.
            val context = when (step.screen) {
                "Главная" -> if (step.control.contains("Снежинка") || step.control.contains("Тема") || step.control.contains("тема")) "УЧЁТ ДОХОДА    ❄" else "ЗАРАБОТАНО ЗА ВАХТУ"
                "Новый рабочий день", "Редактирование дня" -> "Дата   ·   Раздел"
                "История вахт", "Архив вахт", "Вахта №3", "Управление вахтами" -> "Рабочих дней · Заработано"
                "Расчёт по вахте" -> "Завершённая вахта"
                "Тарифы", "Новый тариф", "Редактирование группы", "Новая группа" -> "Рабочие показатели · Ставки"
                "Подработки" -> "Подработка · Смены"
                "Профиль" -> "УЧЁТ ДОХОДА"
                "Статистика" -> "Анализ твоего заработка"
                "Календарь вахты" -> "Пн  Вт  Ср  Чт  Пт  Сб  Вс"
                "Добавить аванс", "Добавить штраф" -> "Сумма · Дата · Вахта"
                else -> ""
            }
            if (context.isNotEmpty()) Text(context, color = HelpMuted, fontSize = small)
            if (step.screen == "Календарь вахты") Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                (12..18).forEach { day ->
                    val color = when (day) { 12 -> HelpGreen; 13,14 -> Color(0xFFEAC54C); else -> HelpMuted }
                    Box(Modifier.weight(1f).background(HelpPanel, RoundedCornerShape(3.dp)).padding(vertical = 4.dp), contentAlignment = Alignment.Center) { Text(day.toString(), color = color, fontSize = small) }
                }
            }
            if (step.screen == "Главная" && (step.control == "+ Аванс" || step.control == "+ Штраф")) {
                Box(Modifier.fillMaxWidth().background(HelpOrange, RoundedCornerShape(5.dp)).padding(4.dp), contentAlignment = Alignment.Center) { Text("+ Добавить рабочий день", color = HelpDark, fontSize = small, textAlign = TextAlign.Center) }
            }
            Row(Modifier.fillMaxWidth().background(Color(0xFF302A23), RoundedCornerShape(6.dp)).border(1.5.dp, HelpOrange, RoundedCornerShape(6.dp)).padding(vertical = 6.dp, horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(step.control, color = HelpOrange, fontSize = normal, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("‹", color = HelpOrange, fontSize = normal, fontWeight = FontWeight.Bold)
            }
        }
    }
}
