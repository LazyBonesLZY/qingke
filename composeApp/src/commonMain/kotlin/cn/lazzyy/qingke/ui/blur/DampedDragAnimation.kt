// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package cn.lazzyy.qingke.ui.blur

// Adapted from Kyant0/AndroidLiquidGlass — https://github.com/Kyant0/AndroidLiquidGlass (Apache 2.0).

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.util.fastFirstOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** 拖动时只写位置，交给 graphicsLayer 读取。弹簧只在按下、松手与外部切页时启动。 */
internal class DampedDragAnimation(
    private val scope: CoroutineScope,
    initialIndex: Int,
) {
    private val position = Animatable(initialIndex.toFloat(), 0.001f)
    private val press = Animatable(0f, 0.001f)
    private val rebound = Animatable(0f)
    private val motion = spring(1f, 1000f, 0.001f)
    private var dragPosition by mutableFloatStateOf(Float.NaN)
    private var dragDistance by mutableFloatStateOf(0f)

    val value: Float get() = if (dragPosition.isNaN()) position.value else dragPosition
    val pressProgress: Float get() = press.value
    val offset: Float get() = dragDistance + rebound.value

    fun start(index: Int) {
        val targetValue = index.toFloat()
        scope.launch(start = CoroutineStart.UNDISPATCHED) { press.animateTo(1f, motion) }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { position.animateTo(targetValue, motion) }
    }

    fun dragTo(fractionalIndex: Float, pixels: Float) {
        dragPosition = fractionalIndex
        dragDistance += pixels
    }

    fun settle(index: Int) {
        val targetValue = index.toFloat()
        if (!dragPosition.isNaN()) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                rebound.snapTo(offset)
                dragDistance = 0f
                rebound.animateTo(0f, spring(1f, 300f, 0.5f))
            }
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (!dragPosition.isNaN()) {
                position.snapTo(dragPosition)
                dragPosition = Float.NaN
            }
            if (position.targetValue != targetValue) position.animateTo(targetValue, motion)
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { press.animateTo(0f, motion) }
    }
}

internal suspend fun PointerInputScope.inspectDragGestures(
    onDragStart: (down: PointerInputChange) -> Unit = {},
    onDragEnd: (change: PointerInputChange) -> Unit = {},
    onDragCancel: () -> Unit = {},
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) {
    awaitEachGesture {
        val initialDown = awaitFirstDown(false, PointerEventPass.Initial)
        val down = awaitFirstDown(false)
        onDragStart(down)
        val upEvent = drag(
            pointerId = initialDown.id,
            onDrag = { onDrag(it, it.positionChange()) },
        )
        if (upEvent == null) {
            onDragCancel()
        } else {
            onDragEnd(upEvent)
        }
    }
}

private suspend inline fun AwaitPointerEventScope.drag(
    pointerId: PointerId,
    onDrag: (PointerInputChange) -> Unit,
): PointerInputChange? {
    val isPointerUp = currentEvent.changes.fastFirstOrNull { it.id == pointerId }?.pressed != true
    if (isPointerUp) return null
    var pointer = pointerId
    while (true) {
        val change = awaitDragOrUp(pointer) ?: return null
        if (change.isConsumed) return null
        if (change.changedToUpIgnoreConsumed()) return change
        onDrag(change)
        pointer = change.id
    }
}

private suspend inline fun AwaitPointerEventScope.awaitDragOrUp(
    pointerId: PointerId,
): PointerInputChange? {
    var pointer = pointerId
    while (true) {
        val event = awaitPointerEvent()
        val dragEvent = event.changes.fastFirstOrNull { it.id == pointer } ?: return null
        if (dragEvent.changedToUpIgnoreConsumed()) {
            val otherDown = event.changes.fastFirstOrNull { it.pressed }
            if (otherDown == null) {
                return dragEvent
            } else {
                pointer = otherDown.id
            }
        } else {
            val hasDragged = dragEvent.previousPosition != dragEvent.position
            if (hasDragged) return dragEvent
        }
    }
}
