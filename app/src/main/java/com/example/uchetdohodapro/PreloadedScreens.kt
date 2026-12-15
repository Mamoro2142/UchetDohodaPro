package com.example.uchetdohodapro

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints

/** Propagates visibility into nested retained screens. Never launch dialogs or consume a hint while hidden. */
internal val LocalScreenVisible = compositionLocalOf { true }
internal val LocalPreparedGroupCatalog = compositionLocalOf<GroupCatalog?> { null }
internal val LocalPreparedTariffHistory = compositionLocalOf<List<com.example.uchetdohodapro.data.TariffHistoryEntity>?> { null }

/** All slots are composed and measured before switching. Only the selected slot is placed.
 * Keeping the previous frame until the new layout is ready avoids a blank intermediate screen.
 * Do not pass an unbounded scroll container here; this is a full-screen viewport.
 */
@Composable
internal fun RetainedScreenDeck(
    active: Int,
    modifier: Modifier = Modifier,
    underlay: Int? = null,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        check(constraints.hasBoundedWidth && constraints.hasBoundedHeight)
        val fixed = Constraints.fixed(width, height)
        val pages = measurables.map { it.measure(fixed) }
        layout(width, height) {
            if (underlay != null && underlay != active) pages.getOrNull(underlay)?.placeRelative(0, 0)
            pages.getOrNull(active)?.placeRelative(0, 0)
        }
    }
}

@Composable
internal fun ScreenSlot(visible: Boolean, content: @Composable () -> Unit) {
    val active = visible && LocalScreenVisible.current
    // Unplaced pages cannot receive pointer input. Suppress semantics/focus for the underlay too.
    val hidden = if (active) Modifier else Modifier.clearAndSetSemantics { }.focusProperties { canFocus = false }
    Box(Modifier.fillMaxSize().then(hidden)) {
        CompositionLocalProvider(LocalScreenVisible provides active) { content() }
    }
}

@Composable
internal fun StartupLoadingScreen(stage: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Учёт дохода Pro", style = MaterialTheme.typography.headlineSmall,
                color = Color(0xFFFF8A24))
            CircularProgressIndicator()
            Text(stage, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
