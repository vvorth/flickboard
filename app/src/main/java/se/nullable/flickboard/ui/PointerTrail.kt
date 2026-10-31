package se.nullable.flickboard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import se.nullable.flickboard.R
import se.nullable.flickboard.ui.settings.AppSettings
import se.nullable.flickboard.ui.settings.PointerTrailRenderer
import se.nullable.flickboard.ui.settings.localAppSetting
import se.nullable.flickboard.ui.theme.LocalKeyboardTheme
import se.nullable.flickboard.util.RingBuffer
import se.nullable.flickboard.util.ringBuffer
import kotlin.math.ceil
import kotlin.math.log
import kotlin.math.pow
import kotlin.time.Duration.Companion.milliseconds

sealed interface PointerTrailState {
    val trailRegistry: TrailRegistry<Trail>

    class TrailRegistry<out T : Trail>(private val newTrail: (keyPosition: Offset) -> T) {
        private val _activeTrails = mutableStateListOf<T>()
        val activeTrails get() = _activeTrails.toList()
        fun removeTrail(trail: Trail) {
            _activeTrails.remove(trail)
        }
        fun clearInactiveTrails() {
            for (trail in activeTrails) {
                if (!trail.isActive) {
                    removeTrail(trail)
                }
            }
        }

        inner class ForKey(val keyPosition: Offset) {
            fun onDown(): Trail = run {
                clearInactiveTrails()
                newTrail(keyPosition)
                    .also(_activeTrails::add)
            }

            // silly hack, equals/etc can't see other's
            // outer class but we still want to keep it
            // in mind for equality
            private val registry = this@TrailRegistry

            // kotlin doesn't accept inner data classes :(
            override fun equals(other: Any?): Boolean {
                return other is TrailRegistry<T>.ForKey
                        && this.registry == other.registry
                        && this.keyPosition == other.keyPosition
            }

            override fun hashCode(): Int {
                var result = registry.hashCode()
                result = 31 * result + keyPosition.hashCode()
                return result
            }
        }
    }

    sealed class Trail {
        var isActive: Boolean by mutableStateOf(true)
            private set

        fun onUp() {
            isActive = false
        }

        abstract fun addPoint(offsetRelativeToKey: Offset)
    }

    companion object {
        const val FADE_PER_POINT: Float = 0.95F
    }
}

/**
 * [PointerTrailState] that eagerly renders each line to a persistent [ImageBitmap].
 *
 * This is implementation is on track for removal,
 * because it bypasses hardware acceleration and causes heavy choppiness on some devices,
 * see https://codeberg.org/natkr/flickboard/issues/452.
 */
private class BitmapPointerTrailState(val density: State<Density>) : PointerTrailState {
    override val trailRegistry = PointerTrailState.TrailRegistry<Trail>(
        newTrail = { keyPosition ->
            Trail(
                size = targetSize,
                keyPosition = keyPosition,
                density = density,
            )
        },
    )
    var targetSize: IntSize = IntSize(1, 1)

    class Trail(
        size: IntSize,
        private val keyPosition: Offset,
        private val density: State<Density>,
    ) : PointerTrailState.Trail() {
        /**
         * The current trail overlay
         * This is *mutable* and only replaced when the trail changes size.
         * To be notified whenever the trail is modified,
         * read (and discard the value of) [needRedraw].
         */
        // impl: after mutating, always set `needRedraw = Unit`
        val bitmap = ImageBitmap(size.width, size.height)
        private val canvas = Canvas(bitmap)

        /**
         * Dummy-valued state that can be read to subscribe to redraw notifications.
         */
        var needRedraw by mutableStateOf(Unit, neverEqualPolicy())
            private set

        private var previousPoint: Offset? = null
        override fun addPoint(offsetRelativeToKey: Offset) {
            val pos = offsetRelativeToKey + keyPosition

            // Fade out previous points into the background
            canvas.drawRect(
                0f,
                0f,
                bitmap.width.toFloat(),
                bitmap.height.toFloat(),
                FadePaint,
            )

            density.value.apply {
                TrailPaint.strokeWidth = 10.dp.toPx()
            }
            canvas.drawLine(
                paint = TrailPaint,
                p1 = pos,
                p2 = previousPoint ?: pos,
            )

            needRedraw = Unit
            previousPoint = pos
        }
    }

    companion object {
        private val FadePaint = Paint().also {
            it.color = Color.Transparent.copy(alpha = PointerTrailState.FADE_PER_POINT)
            it.blendMode = BlendMode.Modulate
        }
        private val TrailPaint = Paint().also {
            it.color = Color.Black
            it.strokeCap = StrokeCap.Round
        }
    }
}

/**
 * [PointerTrailState] that buffers all points into a list,
 * and is rendered from scratch every time.
 */
private class DeferredPointerTrailState : PointerTrailState {
    override val trailRegistry = PointerTrailState.TrailRegistry<Trail>(
        newTrail = { keyPosition -> Trail(keyPosition = keyPosition) },
    )

    class Trail(
        private val keyPosition: Offset,
    ) : PointerTrailState.Trail() {
        private val _points = ringBuffer<Offset>(POINTS_WORTH_KEEPING)

        /**
         * This is *mutable* and only replaced when the trail changes size.
         * To be notified whenever the trail is modified,
         * read (and discard the value of) [needRedraw].
         */
        val points: RingBuffer<Offset> = _points

        /**
         * Dummy-valued state that can be read to subscribe to redraw notifications.
         */
        var needRedraw by mutableStateOf(Unit, neverEqualPolicy())
            private set

        override fun addPoint(offsetRelativeToKey: Offset) {
            val pos = offsetRelativeToKey + keyPosition
            _points.push(pos)
            needRedraw = Unit
        }
    }

    companion object {
        // Rough estimate of how many points are still visible before they've faded out completely
        private val POINTS_WORTH_KEEPING = ceil(
            log(
                // Conservative estimate, assuming 8-bit alpha this means that the
                // colour has faded completely into the background
                1F / 256,
                PointerTrailState.FADE_PER_POINT,
            ),
        ).toInt()
    }
}

@Composable
fun rememberPointerTrailState(): PointerTrailState =
    when (localAppSetting(AppSettings.pointerTrailRenderer).value) {
        PointerTrailRenderer.Deferred -> remember { DeferredPointerTrailState() }
        PointerTrailRenderer.Eager -> {
            val density = rememberUpdatedState(LocalDensity.current)
            remember { BitmapPointerTrailState(density) }
        }
    }

@Composable
fun PointerTrail(modifier: Modifier, state: PointerTrailState) {
    val pointerTrailColour = LocalKeyboardTheme.current.pointerTrailColour
    val pointerTrailTint = ColorFilter.tint(pointerTrailColour)
    for (trail in state.trailRegistry.activeTrails) {
        key(trail) {
            if (!trail.isActive) {
                LaunchedEffect(Unit) {
                    delay(2000.milliseconds)
                    state.trailRegistry.removeTrail(trail)
                }
            }
        }
    }
    @Suppress("UnusedVariable", "unused", "LocalVariableName")
    val _enforceExhaustive: Unit = when (state) {
        is BitmapPointerTrailState ->
            Canvas(
                modifier.onSizeChanged {
                    state.targetSize = IntSize(it.width, it.height)
                },
                stringResource(R.string.pointerTrail),
            ) {
                for (trail in state.trailRegistry.activeTrails) {
                    trail.needRedraw
                    drawImage(trail.bitmap, colorFilter = pointerTrailTint)
                }
            }

        is DeferredPointerTrailState -> {
            val trailPaint = remember {
                Paint().also {
                    it.color = Color.Black
                    it.strokeCap = StrokeCap.Round
                    it.blendMode = BlendMode.Src
                }
            }
            Canvas(
                modifier.graphicsLayer(colorFilter = pointerTrailTint),
                stringResource(R.string.pointerTrail),
            ) {
                trailPaint.strokeWidth = 10.dp.toPx()
                for (trail in state.trailRegistry.activeTrails) {
                    trail.needRedraw
                    drawIntoCanvas { canvas ->
                        var previousPoint: Offset? = null
                        var i = trail.points.size
                        trail.points.forEach { pos ->
                            i -= 1
                            trailPaint.alpha = PointerTrailState.FADE_PER_POINT.pow(i)
                            canvas.drawLine(
                                paint = trailPaint,
                                p1 = pos,
                                p2 = previousPoint ?: pos,
                            )
                            previousPoint = pos
                        }
                    }
                }
            }
        }
    }
}