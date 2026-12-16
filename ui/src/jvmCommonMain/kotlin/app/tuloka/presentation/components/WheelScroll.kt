package app.tuloka.presentation.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The scroll containers a screen currently shows, newest last. An unconsumed wheel event is
 * relayed to the newest one, so the wheel also works over margins, headers and the scrollbar
 * strip, where no scroll container sits under the cursor.
 */
class WheelScrollTargets {

    private val targets = mutableStateListOf<ScrollableState>()

    val active: ScrollableState?
        get() = targets.lastOrNull()

    fun add(state: ScrollableState) {
        if (targets.none { it === state }) targets.add(state)
    }

    fun remove(state: ScrollableState) {
        targets.removeAll { it === state }
    }
}

val LocalWheelScrollTargets = compositionLocalOf<WheelScrollTargets?> { null }

/** Publishes [state] as the screen's wheel target for as long as it is composed. */
@Composable
fun WheelScrollTarget(state: ScrollableState) {
    val targets = LocalWheelScrollTargets.current ?: return
    DisposableEffect(targets, state) {
        targets.add(state)
        onDispose { targets.remove(state) }
    }
}

/**
 * Desktop only: moves [targets]'s newest scroll state when a wheel event reaches this node
 * without an inner scrollable taking it. Touchpads are wheel devices, so this covers them too.
 *
 * A press and drag on the background pans the same way, because a touchscreen reaches a desktop
 * app as a mouse drag rather than as a scroll event, and a quick flick coasts on like a finger
 * would. Drags that an inner node consumes (text selection, a scrollbar thumb) are left alone.
 */
fun Modifier.wheelScrollRelay(
    targets: WheelScrollTargets,
    step: Dp = 64.dp,
    panWithDrag: Boolean = true
): Modifier = pointerInput(targets, step, panWithDrag) {
    val pixels = step.toPx()
    val slop = 4.dp.toPx()
    val decay = exponentialDecay<Float>(frictionMultiplier = 1.6f)
    val scope = CoroutineScope(coroutineContext)
    awaitPointerEventScope {
        var panning: PanState? = null
        var coasting: Job? = null
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            when (event.type) {
                PointerEventType.Scroll -> {
                    coasting?.cancel()
                    val change = event.changes.firstOrNull() ?: continue
                    if (change.isConsumed) continue
                    val delta = change.scrollDelta.y
                    if (delta == 0f) continue
                    val state = targets.active ?: continue
                    state.dispatchRawDelta(delta * pixels)
                    change.consume()
                }

                PointerEventType.Press -> {
                    coasting?.cancel()
                    val primary = event.buttons.isPrimaryPressed
                    val change = event.changes.firstOrNull { it.pressed }
                    panning = if (panWithDrag && primary && change != null) {
                        PanState(change.id, change.position.y, change.uptimeMillis)
                    } else {
                        null
                    }
                }

                PointerEventType.Move -> {
                    val pan = panning ?: continue
                    val change = event.changes.firstOrNull { it.id == pan.id } ?: continue
                    if (!change.pressed || change.isConsumed) {
                        panning = null
                        continue
                    }
                    val dy = change.position.y - pan.lastY
                    pan.lastY = change.position.y
                    pan.track(change.uptimeMillis)
                    if (!pan.reachedSlop) {
                        pan.moved += abs(dy)
                        if (pan.moved < slop) continue
                        pan.reachedSlop = true
                    }
                    if (dy == 0f) continue
                    val state = targets.active ?: continue
                    state.dispatchRawDelta(-dy)
                    change.consume()
                }

                PointerEventType.Release -> {
                    val pan = panning
                    panning = null
                    val velocity = pan?.takeIf { it.reachedSlop }?.velocity()
                        ?.coerceIn(-MAX_FLING_SPEED, MAX_FLING_SPEED)
                    val state = targets.active
                    if (velocity == null || state == null || abs(velocity) < MIN_FLING_SPEED) continue
                    coasting?.cancel()
                    coasting = scope.launch {
                        state.scroll {
                            var last = 0f
                            AnimationState(initialValue = 0f, initialVelocity = velocity)
                                .animateDecay(decay) {
                                    val delta = value - last
                                    last = value
                                    if (delta != 0f && scrollBy(delta) != delta) cancelAnimation()
                                }
                        }
                    }
                }
            }
        }
    }
}

private class PanState(val id: PointerId, var lastY: Float, startTime: Long) {

    var moved = 0f
    var reachedSlop = false
    private val samples = ArrayDeque<Pair<Long, Float>>().apply { addLast(startTime to lastY) }

    fun track(time: Long) {
        samples.addLast(time to lastY)
        while (samples.size > VELOCITY_SAMPLES) samples.removeFirst()
    }

    /** Pixels of content per second, signed the way [ScrollableState.dispatchRawDelta] expects. */
    fun velocity(): Float {
        if (samples.size < 2) return 0f
        val last = samples.last()
        val first = samples.firstOrNull { last.first - it.first <= VELOCITY_WINDOW_MS } ?: samples.first()
        val elapsed = last.first - first.first
        if (elapsed <= 0L) return 0f
        return -(last.second - first.second) / (elapsed / 1000f)
    }
}

private const val VELOCITY_SAMPLES = 6
private const val VELOCITY_WINDOW_MS = 80L
private const val MIN_FLING_SPEED = 320f
private const val MAX_FLING_SPEED = 7_000f