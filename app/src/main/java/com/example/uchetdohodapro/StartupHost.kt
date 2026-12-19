package com.example.uchetdohodapro

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import android.graphics.drawable.Animatable
import android.widget.ImageView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal class StartupState {
    var completed by mutableIntStateOf(0)
        private set
    var visible by mutableStateOf(true)
        private set
    var failed by mutableStateOf(false)
        private set
    fun complete(step: Int) { if (visible && !failed) completed = maxOf(completed, step.coerceIn(0, 12)) }
    fun finish() { complete(12); visible = false }
    fun fail() { failed = true; visible = false }
    fun restart() { completed = 0; failed = false; visible = true }
}
internal val LocalStartup = compositionLocalOf<StartupState> { error("StartupHost missing") }

@Composable
internal fun StartupHost(content: @Composable () -> Unit) {
    val state = remember { StartupState() }
    var startContent by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Give the lightweight overlay a frame before creating the database/ViewModel.
        withFrameNanos { }
        withFrameNanos { }
        // Let the first rendered animation frame settle before starting retained pages.
        withFrameNanos { }
        startContent = true
    }
    // This single overlay remains composed through Room, help index and all nine retained pages.
    val alpha by animateFloatAsState(if (state.visible) 1f else 0f, tween(if (state.failed) 0 else 200), label = "startup fade")
    CompositionLocalProvider(LocalStartup provides state) {
        Box(Modifier.fillMaxSize()) {
            if (startContent) content()
            if (state.visible || alpha > 0f) {
                WinterStartupScreen(state.completed, Modifier.matchParentSize().graphicsLayer { this.alpha = alpha }
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent().changes.forEach { it.consume() } } } })
            }
        }
    }
}

private val startupStages = listOf("Данные и настройки", "Тарифы и рабочие группы", "Подсказки", "Главная", "Вахта", "Статистика", "Профиль", "Рабочий день", "История дней", "Тарифы", "История обновлений", "Меню подсказок")
private val startupOrange = Color(0xFFFF8A24)
private val startupGreen = Color(0xFF43D17D)

@Composable
private fun WinterStartupScreen(completed: Int, modifier: Modifier = Modifier) {
    val phase = rememberWinterPhase()
    val progress by animateFloatAsState(completed / 12f, tween(180), label = "real startup progress")
    BoxWithConstraints(modifier.background(Brush.verticalGradient(listOf(Color(0xFF111315), Color(0xFF1A2028), Color(0xFF111315))))) {
        val compact = maxHeight < 630.dp
        val short = maxHeight < 480.dp
        val logoSize = if (short) 52.dp else if (compact) 82.dp else 112.dp
        val ringSize = if (short) 46.dp else if (compact) 58.dp else 82.dp
        Image(painterResource(R.drawable.startup_winter_landscape), contentDescription = null,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(if (compact) 76.dp else 112.dp), contentScale = ContentScale.Crop)
        StartupSnowLayer(phase, Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top) {
            WinterHeader(phase)
            Spacer(Modifier.height(if (compact) 2.dp else 12.dp))
            Image(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(logoSize).clip(RoundedCornerShape(22.dp)))
            Spacer(Modifier.height(8.dp))
            Text("Учёт дохода Pro", fontSize = if (compact) 23.sp else 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(if (compact) 12.dp else 24.dp))
            Box(Modifier.size(ringSize), contentAlignment = Alignment.Center) {
                // AnimatedVectorDrawable uses the platform's hardware animation path on supported Android versions.
                AndroidView(factory = { context ->
                    ImageView(context).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageResource(R.drawable.startup_ring_animated)
                        (drawable as? Animatable)?.start()
                    }
                }, modifier = Modifier.matchParentSize(), onReset = null,
                    onRelease = { (it.drawable as? Animatable)?.stop() }, update = {})
                Text("❄", color = Color(0xFFFFD9A5), fontSize = if (compact) 24.sp else 32.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text("Подготовка приложения", fontSize = if (compact) 18.sp else 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(startupStages.getOrNull(completed)?.let { "$it…" } ?: "Подготовка завершена", color = Color(0xFFB8BEC3), textAlign = TextAlign.Center, fontSize = 13.sp)
            Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(8.dp)), color = startupOrange, trackColor = Color(0xFF383D40))
                Text("${completed * 100 / 12}%", color = startupGreen, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
            // A rolling window of the real stages; no fake percentage or time-based waiting.
            val count = if (short) 1 else 3
            val first = (completed - (count - 1)).coerceIn(0, startupStages.size - count)
            for (index in first until first + count) {
                val done = index < completed
                val active = index == completed
                Card(Modifier.fillMaxWidth().padding(vertical = 3.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF22262C)), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(startupStages[index], fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            Text(if (done) "Загружено" else if (active) "Подготовка…" else "Ожидание", fontSize = 12.sp, color = Color(0xFF9DA5AB))
                        }
                        Text(if (done) "✓" else if (active) "◉" else "○", color = if (done) startupGreen else if (active) startupOrange else Color(0xFF9DA5AB), fontSize = 22.sp)
                    }
                }
            }
        }
    }
}

/** Isolate the continuously invalidated snow from progress and page preparation. */
@Composable
private fun StartupSnowLayer(phase: State<Float>, modifier: Modifier = Modifier) {
    Box(modifier.graphicsLayer {
        // Retain a separate display list; snow invalidation need not redraw the loader content.
        clip = true
    }) {
        WinterEdgeSnow(phase, Modifier.matchParentSize())
    }
}
