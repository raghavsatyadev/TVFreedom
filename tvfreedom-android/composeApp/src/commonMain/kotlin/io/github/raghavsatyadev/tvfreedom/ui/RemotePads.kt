@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.tvfreedom.tv.KeyCodes
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Tactile circular M3E D-pad with Up / Down / Left / Right and OK center pill. */
@Composable
fun DpadControl(onKey: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.size(252.dp),
            shape = CircleShape,
            color = c.surfaceContainerHigh,
            tonalElevation = 2.dp,
        ) {
            Box(Modifier.fillMaxSize().padding(14.dp)) {
                FilledTonalIconButton(
                    onClick = { onKey(KeyCodes.DPAD_UP) },
                    modifier = Modifier.align(Alignment.TopCenter).size(62.dp),
                ) { Icon(Icons.Up, "Up", Modifier.size(32.dp)) }

                FilledTonalIconButton(
                    onClick = { onKey(KeyCodes.DPAD_DOWN) },
                    modifier = Modifier.align(Alignment.BottomCenter).size(62.dp),
                ) { Icon(Icons.Down, "Down", Modifier.size(32.dp)) }

                FilledTonalIconButton(
                    onClick = { onKey(KeyCodes.DPAD_LEFT) },
                    modifier = Modifier.align(Alignment.CenterStart).size(62.dp),
                ) { Icon(Icons.Prev, "Left", Modifier.size(32.dp)) }

                FilledTonalIconButton(
                    onClick = { onKey(KeyCodes.DPAD_RIGHT) },
                    modifier = Modifier.align(Alignment.CenterEnd).size(62.dp),
                ) { Icon(Icons.Next, "Right", Modifier.size(32.dp)) }

                Button(
                    onClick = { onKey(KeyCodes.DPAD_CENTER) },
                    modifier = Modifier.align(Alignment.Center).size(86.dp),
                    shapes = ButtonDefaults.shapes(shape = CircleShape),
                ) { Text("OK", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) }
            }
        }
    }
}

/** Swipeable gesture touchpad: swipe = D-pad arrows, tap = OK, long-press = Menu. */
@Composable
fun TouchpadControl(onKey: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val thresholdPx = with(LocalDensity.current) { 52.dp.toPx() }
    val minStepGap = 110.milliseconds
    var accX by remember { mutableStateOf(0f) }
    var accY by remember { mutableStateOf(0f) }
    var lastStepMark by remember { mutableStateOf<TimeSource.Monotonic.ValueTimeMark?>(null) }
    Card(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onKey(KeyCodes.DPAD_CENTER) },
                    onLongPress = { onKey(KeyCodes.MENU) },
                )
            }
            .pointerInput(thresholdPx) {
                detectDragGestures(
                    onDragStart = { accX = 0f; accY = 0f },
                    onDragEnd = { accX = 0f; accY = 0f },
                    onDragCancel = { accX = 0f; accY = 0f },
                ) { _, drag ->
                    accX += drag.x
                    accY += drag.y
                    if (abs(accX) >= thresholdPx || abs(accY) >= thresholdPx) {
                        val ready = lastStepMark?.let { it.elapsedNow() >= minStepGap } ?: true
                        if (ready) {
                            if (abs(accX) > abs(accY)) {
                                onKey(if (accX > 0) KeyCodes.DPAD_RIGHT else KeyCodes.DPAD_LEFT)
                            } else {
                                onKey(if (accY > 0) KeyCodes.DPAD_DOWN else KeyCodes.DPAD_UP)
                            }
                            lastStepMark = TimeSource.Monotonic.markNow()
                        }
                        accX = 0f
                        accY = 0f
                    }
                }
            },
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh),
    ) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Touch, null, Modifier.size(48.dp), tint = c.primary)
            Spacer(Modifier.height(12.dp))
            Text("Swipe to move", style = MaterialTheme.typography.titleMedium)
            Text("Tap to select · Hold for menu", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

/** Virtual `/dev/uhid` mouse pointer: drag to move, tap to click, two fingers to scroll, plus Left/Right buttons. */
@Composable
fun PointerControl(
    uhidError: String,
    onMouse: (buttons: Int, dx: Int, dy: Int, wheel: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (uhidError.isNotEmpty()) Notice(uhidError)
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val first = awaitFirstDown()
                        var moved = false
                        var prevPos = first.position
                        var twoFinger = false
                        var scrollAcc = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size >= 2) {
                                twoFinger = true
                                val avgY = pressed.map { it.position.y - it.previousPosition.y }.average().toFloat()
                                scrollAcc += avgY
                                if (abs(scrollAcc) >= 24f) {
                                    val w = if (scrollAcc > 0) -1 else 1
                                    onMouse(0, 0, 0, w)
                                    scrollAcc = 0f
                                    moved = true
                                }
                                pressed.forEach { it.consume() }
                            } else if (!twoFinger) {
                                val p = pressed.first()
                                val dx = ((p.position.x - prevPos.x) * 1.35f).roundToInt().coerceIn(-127, 127)
                                val dy = ((p.position.y - prevPos.y) * 1.35f).roundToInt().coerceIn(-127, 127)
                                if (dx != 0 || dy != 0) {
                                    onMouse(0, dx, dy, 0)
                                    moved = true
                                    prevPos = p.position
                                }
                                p.consume()
                            }
                        }
                        if (!moved && !twoFinger) {
                            onMouse(1, 0, 0, 0)
                            onMouse(0, 0, 0, 0)
                        }
                    }
                },
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh),
        ) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Mouse, null, Modifier.size(44.dp), tint = c.primary)
                Spacer(Modifier.height(10.dp))
                Text("Drag to move cursor", style = MaterialTheme.typography.titleMedium)
                Text("Tap to click · Two fingers to scroll", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(
                onClick = { onMouse(1, 0, 0, 0); onMouse(0, 0, 0, 0) },
                modifier = Modifier.weight(1f),
                shapes = ButtonDefaults.shapes(),
            ) { Text("Left click") }
            FilledTonalButton(
                onClick = { onMouse(2, 0, 0, 0); onMouse(0, 0, 0, 0) },
                modifier = Modifier.weight(1f),
                shapes = ButtonDefaults.shapes(),
            ) { Text("Right click") }
        }
    }
}

/**
 * Classic sideways game controller laid out upright on the phone:
 * Hold sideways (turn 90° counter-clockwise): D-pad/Stick under left thumb, Home/Select/Start in middle,
 * X/Y/A/B diamond under right thumb, L/R shoulders along the top edge. All labels rotate 90° to read upright.
 */
@Composable
fun GamepadControl(
    uhidError: String,
    onGamepad: (buttonMask: Int, hat: Int, lx: Int, ly: Int) -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var useStick by remember { mutableStateOf(false) }
    var mask by remember { mutableIntStateOf(0) }
    var hat by remember { mutableIntStateOf(8) } // 8 = centered (null state)
    var lx by remember { mutableIntStateOf(0) }
    var ly by remember { mutableIntStateOf(0) }

    fun push(newMask: Int = mask, newHat: Int = hat, newLx: Int = lx, newLy: Int = ly) {
        mask = newMask; hat = newHat; lx = newLx; ly = newLy
        onGamepad(mask, hat, lx, ly)
    }

    fun setBit(bit: Int, down: Boolean) {
        val next = if (down) mask or (1 shl bit) else mask and (1 shl bit).inv()
        push(newMask = next)
    }

    Column(
        modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (uhidError.isNotEmpty()) Notice(uhidError)

        // Top half (left hand when rotated sideways): L shoulder + D-pad or Stick
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                FilterChip(
                    selected = !useStick,
                    onClick = { useStick = false; push(newLx = 0, newLy = 0) },
                    label = { Text("D-pad") },
                )
                FilterChip(
                    selected = useStick,
                    onClick = { useStick = true; push(newHat = 8) },
                    label = { Text("Stick") },
                )
            }
            if (useStick) {
                // Rotate drag axes 90° counter-clockwise so landscape stick matches screen axes
                ThumbStick(
                    onMove = { px, py -> push(newLx = py, newLy = -px) },
                    modifier = Modifier.size(164.dp),
                )
            } else {
                // Sideways orientation: portrait Right=Up(0), Left=Down(4), Top=Left(6), Bottom=Right(2)
                Box(Modifier.size(164.dp)) {
                    PadButton("◀", { push(newHat = if (it) 6 else 8) }, Modifier.align(Alignment.TopCenter).size(52.dp), rotated = true)
                    PadButton("▶", { push(newHat = if (it) 2 else 8) }, Modifier.align(Alignment.BottomCenter).size(52.dp), rotated = true)
                    PadButton("▼", { push(newHat = if (it) 4 else 8) }, Modifier.align(Alignment.CenterStart).size(52.dp), rotated = true)
                    PadButton("▲", { push(newHat = if (it) 0 else 8) }, Modifier.align(Alignment.CenterEnd).size(52.dp), rotated = true)
                }
            }
            PadButton("L", { setBit(4, it) }, Modifier.width(56.dp).height(96.dp), rotated = true)
        }

        // Middle: Home, Select, Start
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PadButton("SEL", { setBit(6, it) }, Modifier.size(56.dp), rotated = true)
            FilledTonalButton(onClick = onHome, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Home, "Home", Modifier.graphicsLayer { rotationZ = 90f })
            }
            PadButton("STR", { setBit(7, it) }, Modifier.size(56.dp), rotated = true)
        }

        // Bottom half (right hand when rotated sideways): classic Nintendo X/Y/A/B diamond + R shoulder
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(56.dp))
            Box(Modifier.size(176.dp)) {
                PadButton("Y", { setBit(3, it) }, Modifier.align(Alignment.TopCenter).size(56.dp), accent = true, rotated = true)
                PadButton("A", { setBit(0, it) }, Modifier.align(Alignment.BottomCenter).size(56.dp), accent = true, rotated = true)
                PadButton("B", { setBit(1, it) }, Modifier.align(Alignment.CenterStart).size(56.dp), accent = true, rotated = true)
                PadButton("X", { setBit(2, it) }, Modifier.align(Alignment.CenterEnd).size(56.dp), accent = true, rotated = true)
            }
            PadButton("R", { setBit(5, it) }, Modifier.width(56.dp).height(96.dp), rotated = true)
        }
    }
}

@Composable
private fun PadButton(
    label: String,
    onPressChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    rotated: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    var down by remember { mutableStateOf(false) }
    val bg = when {
        down -> c.primary
        accent -> c.primaryContainer
        else -> c.surfaceContainerHigh
    }
    val fg = when {
        down -> c.onPrimary
        accent -> c.onPrimaryContainer
        else -> c.onSurface
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown()
                    down = true
                    onPressChange(true)
                    while (awaitPointerEvent().changes.any { it.pressed }) {
                        // hold
                    }
                    down = false
                    onPressChange(false)
                }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.graphicsLayer { rotationZ = if (rotated) 90f else 0f },
        )
    }
}

@Composable
private fun ThumbStick(onMove: (Int, Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    var knob by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(c.surfaceContainerHigh)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val radius = size.width / 2f
                    val maxR = radius * 0.65f
                    while (true) {
                        val ev = awaitPointerEvent()
                        val p = ev.changes.firstOrNull { it.pressed } ?: break
                        val dx = (p.position.x - radius).coerceIn(-maxR, maxR)
                        val dy = (p.position.y - radius).coerceIn(-maxR, maxR)
                        knob = Offset(dx, dy)
                        onMove(((dx / maxR) * 127f).roundToInt(), ((dy / maxR) * 127f).roundToInt())
                        p.consume()
                    }
                    knob = Offset.Zero
                    onMove(0, 0)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(c.primaryContainer, radius = size.minDimension * 0.24f, center = center + knob)
            drawCircle(c.primary, radius = size.minDimension * 0.14f, center = center + knob)
        }
    }
}
