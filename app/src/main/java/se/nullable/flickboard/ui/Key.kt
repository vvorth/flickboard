package se.nullable.flickboard.ui

import android.gesture.GestureLibrary
import android.gesture.GesturePoint
import android.gesture.GestureStroke
import android.os.Trace
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.Paragraph
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastFirstOrNull
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import se.nullable.flickboard.model.Action
import se.nullable.flickboard.model.ActionTint
import se.nullable.flickboard.model.ActionVisual
import se.nullable.flickboard.model.CircleDirection
import se.nullable.flickboard.model.Direction
import se.nullable.flickboard.model.FastActionType
import se.nullable.flickboard.model.FieldType
import se.nullable.flickboard.model.Gesture
import se.nullable.flickboard.model.KeyM
import se.nullable.flickboard.model.KeyboardState
import se.nullable.flickboard.model.TextDirection
import se.nullable.flickboard.ui.layout.KeyLabelGrid
import se.nullable.flickboard.ui.settings.AppSettings
import se.nullable.flickboard.ui.settings.GestureRecognizer
import se.nullable.flickboard.ui.settings.LocalSettingsContext
import se.nullable.flickboard.ui.settings.localAppSetting
import se.nullable.flickboard.ui.theme.LocalKeyboardTheme
import se.nullable.flickboard.util.angle
import se.nullable.flickboard.util.averageOf
import se.nullable.flickboard.util.direction
import se.nullable.flickboard.util.div
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

@Composable
fun Key(
    key: KeyM,
    onAction: OnAction?,
    keyboardState: KeyboardState,
    fieldType: FieldType,
    modifier: Modifier = Modifier,
    trailState: State<PointerTrailState.TrailRegistry<*>.ForKey?> = remember { mutableStateOf(null) },
    layoutTextDirection: TextDirection,
    allowFastActions: Boolean = true,
    highlightedAction: Action? = null,
) {
    if (!key.rendered) {
        Box(modifier)
        return
    }

    val settingsCtx = LocalSettingsContext.current
    val actionVisualScale = settingsCtx[AppSettings.actionVisualScale].state
    val scale = AppSettings.currentScale
    val keyHeight = settingsCtx[AppSettings.keyHeight].state.value * scale
    val keyRoundness = settingsCtx[AppSettings.keyRoundness].state
    val keyOutline = settingsCtx[AppSettings.keyOutline].state
    val keyOpacity = settingsCtx[AppSettings.keyOpacity].state
    val enableFastActions = settingsCtx[AppSettings.enableFastActions].state
    val clockwiseCircleBehaviour = settingsCtx[AppSettings.clockwiseCircleBehaviour].state
    val counterClockwiseCircleBehaviour =
        settingsCtx[AppSettings.counterClockwiseCircleBehaviour].state
    val backAndForthSwipeBehaviour = settingsCtx[AppSettings.backAndForthSwipeBehaviour].state
    val longHoldBehaviour = settingsCtx[AppSettings.longHoldBehaviour].state
    val swipeThreshold = settingsCtx[AppSettings.swipeThreshold].state
    val fastSwipeThreshold = settingsCtx[AppSettings.fastSwipeThreshold].state
    val enableLongSwipes = settingsCtx[AppSettings.enableLongSwipes].state
    val longHoldThresholdMillis = settingsCtx[AppSettings.longHoldThresholdMillis].state
    val longSwipeThreshold = settingsCtx[AppSettings.longSwipeThreshold].state
    val gestureRecognizer = settingsCtx[AppSettings.gestureRecognizer].state
    val circleJaggednessThreshold = settingsCtx[AppSettings.circleJaggednessThreshold].state
    val circleDiscontinuityThreshold = settingsCtx[AppSettings.circleDiscontinuityThreshold].state
    val circleAngleThreshold = settingsCtx[AppSettings.circleAngleThreshold].state
    val enableHapticFeedbackOnGestureStart =
        settingsCtx[AppSettings.enableHapticFeedbackOnGestureStart].state
    val enableHapticFeedbackOnGestureSuccess =
        settingsCtx[AppSettings.enableHapticFeedbackOnGestureSuccess].state
    val enableVisualFeedbackSetting = settingsCtx[AppSettings.enableVisualFeedback].state
    val disableVisualFeedbackForPasswords =
        settingsCtx[AppSettings.disableVisualFeedbackForPasswords].state
    val enableVisualFeedback = enableVisualFeedbackSetting.value
            && !(fieldType == FieldType.Password && disableVisualFeedbackForPasswords.value)
    val dropLastGesturePoint = settingsCtx[AppSettings.dropLastGesturePoint].state
    val ignoreJumpsLongerThanPx = settingsCtx[AppSettings.ignoreJumpsLongerThanPx].state
    val flicksMustBeLongerThanSeconds = settingsCtx[AppSettings.flicksMustBeLongerThanSeconds].state
    val keyboardTheme = LocalKeyboardTheme.current
    val currentKeyboardState = rememberUpdatedState(keyboardState)
    val keyActionTakenState = remember { KeyActionTakenState() }
    val gestureLibrary = LocalDollar1GestureLibrary.current
    val onActionModifier = if (onAction != null) {
        val haptics = rememberUpdatedState(Haptics.get)

        fun onGestureStart() {
            if (enableHapticFeedbackOnGestureStart.value) {
                haptics.value.vibrate(HapticFeedbackReason.GestureStart)
            }
        }

        fun handleAction(action: Action, gesture: Gesture?, isFast: Boolean): Boolean {
            if (enableHapticFeedbackOnGestureSuccess.value || (isFast && enableHapticFeedbackOnGestureStart.value)) {
                haptics.value.vibrate(HapticFeedbackReason.GestureSuccess)
            }
            if (enableVisualFeedback) {
                if (!action.isHiddenAction) {
                    keyActionTakenState.lastActionTaken =
                        KeyActionTakenState.TakenAction(action, currentKeyboardState.value)
                }
            }
            return onAction.onAction(action, key, gesture)
        }
        Modifier.pointerInput(key) {
            awaitEachConcurrentGesture { readyForNext ->
                val down = awaitAnyDown().also { it.consume() }
                readyForNext()
                onGestureStart()
                awaitGesture(
                    down = down,
                    swipeThreshold = swipeThreshold.value.dp,
                    fastSwipeThreshold = fastSwipeThreshold.value.dp,
                    longSwipeThreshold = when {
                        enableLongSwipes.value -> longSwipeThreshold.value
                        else -> Float.POSITIVE_INFINITY
                    },
                    longHoldThresholdMillis = longHoldThresholdMillis.value,
                    circleJaggednessThreshold = circleJaggednessThreshold.value,
                    circleDiscontinuityThreshold = circleDiscontinuityThreshold.value,
                    circleAngleThreshold = circleAngleThreshold.value,
                    gestureRecognizer = gestureRecognizer.value,
                    fastActions = key.fastActions.takeIf { enableFastActions.value && allowFastActions }
                        ?: emptyMap(),
                    onFastAction = { action ->
                        handleAction(
                            action,
                            gesture = null,
                            isFast = true,
                        )
                    },
                    trailState = trailState.value,
                    gestureLibrary = { gestureLibrary.value.value },
                    dropLastGesturePoint = dropLastGesturePoint.value,
                    ignoreJumpsLongerThanPx = ignoreJumpsLongerThanPx.value,
                    flicksMustBeLongerThanSeconds = flicksMustBeLongerThanSeconds.value,
                )?.let { gesture ->
                    Trace.beginSection("Key.onClick")
                    val flick =
                        gesture.normalizeToFlick(
                            clockwiseCircleBehaviour = clockwiseCircleBehaviour.value,
                            counterClockwiseCircleBehaviour = counterClockwiseCircleBehaviour.value,
                            backAndForthSwipeBehaviour = backAndForthSwipeBehaviour.value,
                            longHoldBehaviour = longHoldBehaviour.value,
                        )
                    flick.resolveAction(key)
                        ?.let {
                            handleAction(it, gesture, isFast = false)
                            if (flick.duplicate) {
                                handleAction(it, gesture, isFast = false)
                            }
                        }
                    Trace.endSection()
                }
            }
        }
    } else {
        // No action handler defined => disable input
        Modifier
    }
    val shape = RoundedCornerShape((keyRoundness.value * 100).roundToInt())
    val outlineModifier = when {
        keyOutline.value > 0.05F -> Modifier.border(
            keyOutline.value.dp,
            keyboardTheme.keyIndicatorColour,
            shape = shape,
        )

        else -> Modifier
    }
    Box(
        modifier
            .testTag("key(${key.actions[Direction.CENTER]?.title})")
            .background(
                keyboardTheme.keySurfaceColour.copy(alpha = keyOpacity.value),
                shape = shape,
            )
            .height(keyHeight.dp)
            .then(outlineModifier)
            .then(onActionModifier),
    ) {
        KeyLabelGrid(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp),
            cornerRoundness = keyRoundness.value,
        ) {
            key.actions.forEach { (direction, action) ->
                key(direction) {
                    var actionModifier = Modifier
                        .direction(direction)
                        .scale(actionVisualScale.value)
                    actionModifier = when {
                        action.isModifier -> actionModifier.unrestrictedWidth()
                        else -> actionModifier
                    }
                    RenderActionVisual(
                        action,
                        keyboardState = keyboardState,
                        colour = keyboardTheme.keyIndicatorColour,
                        activeColour = keyboardTheme.activeKeyIndicatorColour,
                        tint = when {
                            action == highlightedAction -> ActionTint.Normal
                            // Dim all non-highlighted actions if one is active
                            highlightedAction != null -> ActionTint.Dim
                            else -> action.tint(keyboardState.modifiers)
                        },
                        layoutTextDirection = layoutTextDirection,
                        modifier = actionModifier,
                    )
                }
            }
        }
        KeyActionTakenIndicator(
            state = keyActionTakenState,
            shape = shape,
            colour = keyboardTheme.lastActionColour,
            surfaceColour = keyboardTheme.lastActionSurfaceColour,
            layoutTextDirection = layoutTextDirection,
        )
    }
}

@Composable
fun RenderActionVisual(
    action: Action,
    keyboardState: KeyboardState,
    colour: Color,
    activeColour: Color,
    layoutTextDirection: TextDirection,
    modifier: Modifier = Modifier,
    tint: ActionTint = action.tint(keyboardState.modifiers),
) {
    val usedColour = animateColorAsState(
        when (tint) {
            ActionTint.Normal -> colour
            ActionTint.Dim -> colour.copy(alpha = 0.4F)
            ActionTint.Active -> activeColour
            ActionTint.Symbol -> colour.copy(alpha = localAppSetting(AppSettings.symbolOpacity).value)
        },
        label = "key colour",
    )
    when (val actionVisual = action.visual(keyboardState)) {
        is ActionVisual.Label -> {
            BoxWithConstraints(modifier.padding(horizontal = 2.dp)) {
                val density = LocalDensity.current
                val textStyle = LocalTextStyle.current.merge(
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both,
                    ),
                    // Letter spacing makes text even smaller when space is at a premium,
                    // and throws off the autoscaling, too (since it doesn't scale with fontSize)
                    letterSpacing = 0.sp,
                    textDirection = when (actionVisual.directionOverride) {
                        TextDirection.LeftToRight -> androidx.compose.ui.text.style.TextDirection.Ltr
                        TextDirection.RightToLeft -> androidx.compose.ui.text.style.TextDirection.Rtl
                        else -> when (layoutTextDirection) {
                            TextDirection.LeftToRight -> androidx.compose.ui.text.style.TextDirection.Ltr
                            TextDirection.RightToLeft ->
                                when {
                                    localAppSetting { it.noReverseRtlBrackets }.value ->
                                        androidx.compose.ui.text.style.TextDirection.Content

                                    else ->
                                        androidx.compose.ui.text.style.TextDirection.Rtl
                                }
                        }
                    },
                )
                // Measure the actual size of the label first, so that we can then rescale it
                // to fit the constraints without needing two layout passes.
                val fontFamilyResolver = LocalFontFamilyResolver.current
                val paragraph =
                    remember(actionVisual.label, textStyle, density, fontFamilyResolver) {
                        Paragraph(
                            actionVisual.label,
                            textStyle,
                            Constraints(),
                            density,
                            fontFamilyResolver,
                        )
                    }
                val fontSize = with(density) {
                    textStyle.fontSize * min(
                        // HACK: It seems like sometimes the final result will be just a smidge
                        // wide to fit, so take away a bit to compensate.
                        (maxWidth.toPx() * 0.9F) / paragraph.maxIntrinsicWidth,
                        maxHeight.toPx() / paragraph.height,
                    )
                }
                Text(
                    text = actionVisual.label,
                    color = usedColour.value,
                    fontSize = fontSize,
                    style = textStyle,
                )
            }
        }

        is ActionVisual.Icon -> Icon(
            painter = painterResource(id = actionVisual.resource),
            contentDescription = null,
            tint = usedColour.value,
            modifier = modifier then actionVisual.modifier,
        )

        ActionVisual.None -> {}
    }
}

/**
 * Like [awaitEachGesture], but allows multiple gestures to run concurrently.
 *
 * The gesture handler must call readyForNext() when it's ready for the next gesture to begin.
 * It's the responsibility of the handlers to make sure that the gesture handlers don't conflict.
 * Typically, this means calling readyForNext() after all relevant down events have been collected,
 * and then ignoring all changes whose [PointerInputChange.id] don't match the down event's.
 */
private suspend fun PointerInputScope.awaitEachConcurrentGesture(f: suspend AwaitPointerEventScope.(readyForNext: () -> Unit) -> Unit) {
    coroutineScope {
        suspend fun startNext() {
            awaitPointerEventScope {
                f { this@coroutineScope.launch { startNext() } }
            }
        }
        // The first gesture handler must run directly in the parent job,
        // or it won't see the initial event that triggered the handler to be launched.
        startNext()
    }
}

/**
 * Waits for any *new* pointer to be pressed down.
 *
 * Compared to [awaitFirstDown], this function returns down events
 * even if another pointer is already down.
 */
private suspend fun AwaitPointerEventScope.awaitAnyDown(): PointerInputChange {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.fastFirstOrNull { it.changedToDown() }
        if (change != null) {
            return change
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitGesture(
    down: PointerInputChange,
    swipeThreshold: Dp,
    fastSwipeThreshold: Dp,
    longSwipeThreshold: Float,
    longHoldThresholdMillis: Float,
    circleJaggednessThreshold: Float,
    circleDiscontinuityThreshold: Float,
    circleAngleThreshold: Float,
    gestureRecognizer: GestureRecognizer,
    fastActions: Map<Direction, Action>,
    onFastAction: (Action) -> Boolean,
    trailState: PointerTrailState.TrailRegistry<*>.ForKey?,
    // GestureLibrary isn't available on all platforms, so only grab it lazily
    gestureLibrary: () -> GestureLibrary,
    dropLastGesturePoint: Boolean,
    ignoreJumpsLongerThanPx: Float,
    flicksMustBeLongerThanSeconds: Float,
): Gesture? {
    val gestureStartedAtNanos = System.nanoTime()
    val trail = trailState?.onDown()
    var isDragging = false
    var canBeFastAction = fastActions.isNotEmpty()
    var fastActionBegan = false
    var fastActionPerformed = false
    // Must be separate from fastActionPerformed, since not all fast actions have an associated type
    var fastActionType: FastActionType? = null
    val positions = mutableListOf<Offset>()
    var mostExtremePosFromDown = Offset(0F, 0F)
    var mostExtremeDistanceFromDownSquared = 0F
    var fastActionTraveled = Offset(0F, 0F)
    // cache squared slops to avoid having to take square roots
    val swipeSlopSquared = swipeThreshold.toPx().pow(2)
    val fastSwipeSlopSquared = fastSwipeThreshold.toPx().pow(2)
    val longSwipeSlopSquared = longSwipeThreshold.pow(2)
    while (true) {
        val event: PointerEvent =
            when {
                isDragging -> awaitPointerEvent()
                else -> {
                    // initial check: wait for touch slop (indicating a drag),
                    // release (indicating a tap), or timeout (indicating a long hold)
                    val event = withTimeoutOrNull(longHoldThresholdMillis.toLong()) {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                if (change.id != down.id) {
                                    continue
                                }

                                // Add pre-slop positions to trail, too
                                positions.add(change.position)
                                trail?.addPoint(change.position)

                                when {
                                    change.changedToUp() -> return@withTimeoutOrNull event

                                    (change.position - down.position).getDistanceSquared()
                                            > swipeSlopSquared -> {
                                        isDragging = true
                                        return@withTimeoutOrNull event
                                    }
                                }
                            }
                        }
                        // unreachable, but Kotlin typechecking doesn't recognize that the loop
                        // either diverges or returns
                        @Suppress("UNREACHABLE_CODE")
                        null
                    }
                    when (event) {
                        // withTimeoutOrNull returns null on timeout, indicating a long hold
                        null -> {
                            trail?.onUp()
                            return Gesture.Flick(
                                Direction.CENTER,
                                longHold = true,
                                longSwipe = false,
                                shift = false,
                                transientShift = false,
                                duplicate = false,
                            )
                        }

                        else -> event
                    }
                }
            }
        for (changeVal in event.changes) {
            // HACK: kotlin doesn't support for (var ... in ...)
            var change = changeVal
            if (change.id != down.id) {
                continue
            }
            if (change.isConsumed || change.changedToUp()) {
                trail?.onUp()
            }
            if (change.isConsumed) {
                return null
            }
            var ignoreCurrentChangePosition = false
            if (change.changedToDown()
                || change.positionChange().getDistance() > ignoreJumpsLongerThanPx
            ) {
                ignoreCurrentChangePosition = true
            }
            if (dropLastGesturePoint && change.changedToUp()) {
                ignoreCurrentChangePosition = true
            }
            if (ignoreCurrentChangePosition) {
                change = change.copy(currentPosition = positions.lastOrNull() ?: change.position)
            } else {
                positions.add(change.position)
                trail?.addPoint(change.position)
            }
            val posFromDown = change.position - down.position
            val distanceFromDownSquared = posFromDown.getDistanceSquared()
            if (distanceFromDownSquared > mostExtremeDistanceFromDownSquared) {
                mostExtremePosFromDown = posFromDown
                mostExtremeDistanceFromDownSquared = distanceFromDownSquared
            }
            if (change.changedToUpIgnoreConsumed()) {
                change.consume()
                // If fast action was performed then the user is presumably already happy with the
                // state when they release, so suppress the release action.
                if (fastActionPerformed) {
                    fastActionType
                        ?.let(Action::FastActionDone)
                        ?.let(onFastAction)
                    return null
                }
                if (!isDragging ||
                    System.nanoTime() - gestureStartedAtNanos <
                    flicksMustBeLongerThanSeconds * 10.toDouble().pow(9)
                ) {
                    return Gesture.Tap
                }
                when (gestureRecognizer) {
                    GestureRecognizer.Dollar1 -> {
                        val gesture = android.gesture.Gesture()
                            .also { g ->
                                g.addStroke(
                                    GestureStroke(
                                        positions.mapIndexedTo(ArrayList()) { i, pos ->
                                            GesturePoint(pos.x, pos.y, i.toLong())
                                        },
                                    ),
                                )
                            }
                        val predictions = gestureLibrary().recognize(gesture)
                        return Gesture.names[predictions?.firstOrNull()?.name]
                    }

                    GestureRecognizer.Default -> {
                        val circleDirection: CircleDirection? = shapeLooksLikeCircle(
                            positions,
                            jaggednessThreshold = circleJaggednessThreshold,
                            discontinuityThreshold = circleDiscontinuityThreshold,
                            angleThreshold = circleAngleThreshold,
                        )
                        val direction = when {
                            circleDirection != null -> Direction.CENTER
                            else -> mostExtremePosFromDown.direction()
                        }

                        return when {
                            circleDirection != null -> Gesture.Circle(circleDirection)
                            else -> {
                                // shift if swipe is more than halfway to returned from the starting position (U shape)
                                val shift =
                                    (posFromDown - mostExtremePosFromDown).getDistanceSquared() > mostExtremeDistanceFromDownSquared / 4
                                Gesture.Flick(
                                    direction = direction,
                                    longHold = false,
                                    longSwipe = (posFromDown / size).getDistanceSquared() > longSwipeSlopSquared,
                                    shift = shift,
                                    transientShift = shift,
                                    duplicate = false,
                                )
                            }
                        }
                    }
                }
            } else if (canBeFastAction) {
                val posChange = change.positionChange()
                fastActionTraveled += posChange
                val fastActionCountSquared =
                    fastActionTraveled.getDistanceSquared() / fastSwipeSlopSquared
                if (fastActionCountSquared >= 1) {
                    val fastActionCount = sqrt(fastActionCountSquared)
                    val direction = posChange.direction()
                    val fastAction = fastActions[direction]
                    if (fastAction != null) {
                        if (!fastActionBegan) {
                            onFastAction(Action.BeginFastAction)
                            fastActionBegan = true
                        }
                        if (onFastAction(fastAction)) {
                            fastActionPerformed = true
                            fastActionType = fastAction.fastActionType
                            fastActionTraveled -= fastActionTraveled / fastActionCount
                        }
                    } else {
                        canBeFastAction = fastActionPerformed
                    }
                }
            }
        }
    }
}


private fun shapeLooksLikeCircle(
    points: List<Offset>,
    jaggednessThreshold: Float,
    discontinuityThreshold: Float,
    angleThreshold: Float,
): CircleDirection? {
    if (points.size < 5) {
        // Not enough data for there to be any "jaggedness" to detect
        return null
    }
    val midPoint = Offset(
        x = points.averageOf { it.x },
        y = points.averageOf { it.y },
    )
    val radiuses = points.map { (it - midPoint).getDistanceSquared() }

    val averageRadius = radiuses.averageOf { it }
    // If the radius is too small -> too hard to tell
    if (averageRadius < 10) {
        return null
    }

    // If the shape is too jagged -> not a circle
    val jaggedness = radiuses.averageOf { (it - averageRadius).pow(2) } / averageRadius.pow(2)
    if (jaggedness > jaggednessThreshold) {
        return null
    }

    val angles = points
        .map { (it - midPoint).angle() }
        .zipWithNext { a, b -> (PI + (b - a)).mod(2 * PI) - PI }

    // If the angle is too small -> not a complete circle
    val totalAngle = angles.sum()
    if (totalAngle.absoluteValue < angleThreshold) {
        println("angle too small")
        return null
    }

    // If the rotation flips direction -> round? but not a circle stroke
    val sign = totalAngle.sign
    val epsilon = -0.05
    if (angles.any { it * sign < epsilon }) {
        println("flipped!")
        return null
    }

    // If there is too much of a gap in the angle -> probably not a circle
    if (angles.any { it.absoluteValue > discontinuityThreshold }) {
        println("discontinuity!")
        return null
    }

    return when {
        totalAngle > 0 -> CircleDirection.Clockwise
        else -> CircleDirection.CounterClockwise
    }
}

@Composable
@Preview
fun KeyPreview() {
    var lastAction by remember { mutableStateOf<Action?>(null) }
    FlickBoardParent {
        Column {
            Text(text = "Tapped: $lastAction")
            Row(Modifier.width(100.dp)) {
                Key(
                    KeyM(
                        actions = mapOf(
                            Direction.TOP_LEFT to Action.Text(character = "A"),
                            Direction.TOP to Action.Text(character = "B"),
                            Direction.TOP_RIGHT to Action.Text(character = "C"),
                            Direction.LEFT to Action.Text(character = "D"),
                            Direction.CENTER to Action.Text(character = "E"),
                            Direction.RIGHT to Action.Text(character = "F"),
                            Direction.BOTTOM_LEFT to Action.Text(character = "G"),
                            Direction.BOTTOM to Action.Text(character = "H"),
                            Direction.BOTTOM_RIGHT to Action.Text(character = "I"),
                        ),
                    ),
                    onAction = { action, _, _ ->
                        lastAction = action
                        true
                    },
                    fieldType = FieldType.Regular,
                    layoutTextDirection = TextDirection.LeftToRight,
                    modifier = Modifier.aspectRatio(1F),
                    keyboardState = KeyboardState.ShowAll,
                )
            }
        }
    }
}

