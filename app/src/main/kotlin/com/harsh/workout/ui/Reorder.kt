package com.harsh.workout.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex

/**
 * A short list that is reordered by dragging a handle. [row] receives the modifier to put on
 * its handle.
 */
@Composable
fun <T> ReorderColumn(
    items: List<T>,
    id: (T) -> Any,
    spacing: Dp,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    row: @Composable (index: Int, item: T, handle: Modifier) -> Unit,
) {
    var dragging by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { HashMap<Any, Int>() }
    val currentIds by rememberUpdatedState(items.map(id))
    val move by rememberUpdatedState(onMove)
    val gap = with(LocalDensity.current) { spacing.toPx() }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        items.forEachIndexed { index, item ->
            val itemId = id(item)
            key(itemId) {
                val handle = Modifier.pointerInput(itemId) {
                    var order = emptyList<Any>()
                    detectDragGestures(
                        onDragStart = {
                            dragging = itemId
                            offset = 0f
                            order = currentIds
                        },
                        onDragEnd = { dragging = null },
                        onDragCancel = { dragging = null },
                        onDrag = { change, amount ->
                            change.consume()
                            offset += amount.y
                            // Track the order locally: several events can arrive before recomposition.
                            var at = order.indexOf(itemId)
                            while (at >= 0) {
                                val step = if (offset > 0) 1 else -1
                                val neighbour = order.getOrNull(at + step) ?: break
                                val distance = (heights[neighbour] ?: 0) + gap
                                if (kotlin.math.abs(offset) <= distance / 2) break
                                move(at, at + step)
                                order = order.toMutableList().apply { add(at + step, removeAt(at)) }
                                offset -= step * distance
                                at += step
                            }
                        },
                    )
                }
                Box(
                    Modifier
                        .zIndex(if (dragging == itemId) 1f else 0f)
                        .graphicsLayer { translationY = if (dragging == itemId) offset else 0f }
                        .onSizeChanged { heights[itemId] = it.height },
                ) { row(index, item, handle) }
            }
        }
    }
}
