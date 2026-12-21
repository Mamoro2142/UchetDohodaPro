package com.example.uchetdohodapro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Available in both themes; no network or Telegram installation required. */
@Composable
internal fun TelegramChannelButton() {
    var showQr by remember { mutableStateOf(false) }
    IconButton(onClick = { showQr = true }) {
        Canvas(Modifier.size(29.dp).semantics { contentDescription = "Telegram — QR-код канала" }) {
            drawCircle(Color(0xFF229ED9))
            val w = size.width
            val h = size.height
            // Paper plane drawn in normalized coordinates, without an extra icon dependency.
            val plane = Path().apply {
                moveTo(w * 0.19f, h * 0.47f)
                lineTo(w * 0.77f, h * 0.24f)
                quadraticBezierTo(w * 0.83f, h * 0.22f, w * 0.81f, h * 0.30f)
                lineTo(w * 0.72f, h * 0.76f)
                quadraticBezierTo(w * 0.70f, h * 0.82f, w * 0.65f, h * 0.78f)
                lineTo(w * 0.49f, h * 0.66f)
                lineTo(w * 0.40f, h * 0.75f)
                lineTo(w * 0.41f, h * 0.57f)
                lineTo(w * 0.71f, h * 0.34f)
                lineTo(w * 0.35f, h * 0.54f)
                lineTo(w * 0.19f, h * 0.49f)
                close()
            }
            drawPath(plane, Color.White)
        }
    }
    if (showQr) TelegramChannelQrDialog(onClosed = { showQr = false })
}

@Composable
private fun TelegramChannelQrDialog(onClosed: () -> Unit) {
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { visibility.targetState = false }
    LaunchedEffect(visibility.isIdle, visibility.currentState, visibility.targetState) {
        if (visibility.isIdle && !visibility.currentState && !visibility.targetState) onClosed()
    }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            // Preserve the supplied full portrait image and its QR quiet zone.
            val aspect = 1080f / 2073f
            val width = minOf(maxWidth, maxHeight * 0.90f * aspect, 420.dp)
            AnimatedVisibility(
                visibleState = visibility,
                enter = fadeIn(tween(280)) + scaleIn(
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    initialScale = 0.94f
                ),
                exit = fadeOut(tween(200)) + scaleOut(
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    targetScale = 0.97f
                )
            ) {
                Box(Modifier.width(width).aspectRatio(aspect).clip(RoundedCornerShape(18.dp))) {
                    Image(
                        painter = painterResource(R.drawable.telegram_channel_qr),
                        contentDescription = "QR-код Telegram, @DOHODVAHTA24",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                    IconButton(
                        onClick = close,
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                            .semantics { contentDescription = "Закрыть QR-код" }
                    ) {
                        Canvas(Modifier.size(32.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape)) {
                            val a = size.width * 0.32f
                            val b = size.width * 0.68f
                            drawLine(Color.White, Offset(a, a), Offset(b, b), strokeWidth = 2.dp.toPx())
                            drawLine(Color.White, Offset(b, a), Offset(a, b), strokeWidth = 2.dp.toPx())
                        }
                    }
                }
            }
        }
    }
}
