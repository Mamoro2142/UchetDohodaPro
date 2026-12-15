package com.example.uchetdohodapro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uchetdohodapro.data.parseNonNegativeNumber

internal data class DayMetricInput(val id: String, val name: String, val value: String, val rate: Double?)

internal fun standardDayMetricInputs(values: List<String>, rates: List<Double>, hasRates: Boolean = true): List<DayMetricInput> =
    listOf("Пики", "Вес", "Объём", "Боксы", "Часы").mapIndexed { i, name ->
        DayMetricInput("base:$i", name, values[i], rates[i].takeIf { hasRates })
    }

/** Stable ordering: first configured metric spans the width; following metrics form pairs. */
internal fun metricGridRows(count: Int, twoColumns: Boolean): List<List<Int>> {
    if (count <= 0) return emptyList()
    return listOf(listOf(0)) + (1 until count).toList().chunked(if (twoColumns) 2 else 1)
}

@Composable
internal fun DayMetricGrid(
    metrics: List<DayMetricInput>, enabled: Boolean, onValueChange: (Int, String) -> Unit,
    firstFocus: FocusRequester? = null, nextGroupFocus: FocusRequester? = null
) {
    // Explicit row-major order, including user-defined metrics and following groups.
    val focusRequesters = remember(metrics.map { it.id }, firstFocus) {
        List(metrics.size) { i -> if (i == 0 && firstFocus != null) firstFocus else FocusRequester() }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val twoColumns = maxWidth >= 250.dp
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            metricGridRows(metrics.size, twoColumns).forEach { indices ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    indices.forEach { index ->
                        val item = metrics[index]
                        key(item.id) {
                            DayMetricCell(item, index == 0, enabled, { onValueChange(index, it) }, Modifier.weight(1f),
                                focusRequesters[index], focusRequesters.getOrNull(index + 1) ?: nextGroupFocus)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun DayMetricCell(
    item: DayMetricInput, primary: Boolean, enabled: Boolean, onChange: (String) -> Unit,
    modifier: Modifier, fieldFocus: FocusRequester, nextFocus: FocusRequester?
) {
    val relocation = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    // Repeat relocation as the keyboard changes the available viewport, not only on tap.
    LaunchedEffect(focused, imeBottom) {
        if (focused) {
            withFrameNanos { }
            relocation.bringIntoView()
        }
    }
    val orange = Color(0xFFFF8A24)
    val green = Color(0xFF43D17D)
    val muted = Color(0xFFB8BEC3)
    val parsed = parseNonNegativeNumber(item.value)
    val amount = if (parsed != null && item.rate != null) parsed * item.rate else null
    val invalid = item.value.isNotBlank() && (parsed == null || amount?.isFinite() == false)
    Surface(
        modifier = modifier.bringIntoViewRequester(relocation),
        shape = RoundedCornerShape(14.dp),
        color = if (primary) Color(0xFF322B25) else Color(0xFF26292D),
        border = BorderStroke(1.dp, if (primary) Color(0xFFC47733) else Color(0xFF41454B))
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(item.name, color = if (primary) orange else Color(0xFFF4F5F6),
                fontWeight = FontWeight.SemiBold, fontSize = if (primary) 16.sp else 13.sp)
            Text(item.rate?.let { "Тариф: ${formatRubles(it)}" } ?: "Тариф не задан", color = muted, fontSize = 11.sp)
            OutlinedTextField(
                value = item.value,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth()
                    .focusRequester(fieldFocus)
                    .focusProperties { next = nextFocus ?: FocusRequester.Default }
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = item.name },
                enabled = enabled,
                singleLine = true,
                isError = invalid,
                placeholder = { Text("—", color = muted) },
                textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = if (primary) 23.sp else 19.sp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = if (nextFocus != null) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onNext = { nextFocus?.requestFocus() },
                    onDone = { focusManager.clearFocus(); keyboard?.hide() }
                ),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = orange,
                    unfocusedBorderColor = Color(0xFF555B60)
                )
            )
            Text(
                if (invalid) "Проверьте значение" else amount?.let(::formatRubles) ?: "—",
                color = if (invalid) MaterialTheme.colorScheme.error else green,
                fontSize = if (primary) 16.sp else 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
