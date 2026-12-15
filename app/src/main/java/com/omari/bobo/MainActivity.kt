package com.omari.bobo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { BoboScreen() } }
    }
}

@Composable
fun BoboScreen() {
    val pet = remember { Pet() }
    val haptic = LocalHapticFeedback.current
    var frame by remember { mutableLongStateOf(0L) }
    var hint by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        pet.sfx = { Sfx.play(it) }
        pet.haptic = { s ->
            haptic.performHapticFeedback(
                if (s == 1) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { t ->
                if (last != 0L) pet.step((t - last) / 1_000_000_000f)
                last = t
                frame = t
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(8000)
        hint = false
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { pet.resize(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(pet) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    hint = false
                    val downPos = down.position
                    pet.look(downPos.x, downPos.y)

                    // لمس مكان فارغ: العينان تتبعان الإصبع، وعند الرفع يقفز نحوه
                    if (!pet.hit(downPos.x, downPos.y)) {
                        var moved = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            pet.look(ch.position.x, ch.position.y)
                            if ((ch.position - downPos).getDistance() > viewConfiguration.touchSlop) moved = true
                            if (!ch.pressed) {
                                if (!moved) pet.callTo(ch.position.x)
                                break
                            }
                        }
                        return@awaitEachGesture
                    }

                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, downPos)
                    val t0 = System.currentTimeMillis()
                    var grabbed = false
                    var petting = false

                    while (true) {
                        val ev = withTimeoutOrNull(60L) { awaitPointerEvent() }
                        if (ev == null) {
                            // الضغط المطوّل بدون حركة = تدليل
                            if (!grabbed && !petting && System.currentTimeMillis() - t0 > 450) {
                                petting = true
                                pet.startPetting()
                            }
                            continue
                        }
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            when {
                                grabbed -> pet.release(tracker.calculateVelocity())
                                petting -> pet.stopPetting()
                                else -> pet.tap(downPos.x, downPos.y)
                            }
                            break
                        }
                        tracker.addPosition(ch.uptimeMillis, ch.position)
                        pet.look(ch.position.x, ch.position.y)
                        if (!grabbed && !petting &&
                            (ch.position - downPos).getDistance() > viewConfiguration.touchSlop
                        ) {
                            grabbed = true
                            pet.grab(downPos.x, downPos.y)
                        }
                        if (grabbed) pet.dragTo(ch.position.x, ch.position.y)
                        ch.consume()
                    }
                    // أي خروج غير متوقع (إلغاء اللمس) يجب ألا يترك الشخصية معلّقة
                    if (pet.held) pet.release(androidx.compose.ui.unit.Velocity.Zero)
                    if (pet.petting) pet.stopPetting()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val tick = frame
            drawWorld(pet)
        }

        if (hint) {
            Text(
                "المسه • اسحبه وارفعه وارمه • اضغط مطولاً لتدليله",
                color = Color(0xFF3A2A66),
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 16.dp)
            )
        }
        Text(
            "برمجة: محمد عبدالله العمري",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        )
    }
}