package com.example.ui.components

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** Arraste de itens de uma lista. As chaves dos itens não podem depender da posição. */
class ReorderState(
    private val list: LazyListState,
    private val isMovable: (key: Any) -> Boolean,
    /** Recebe as posições na lista inteira, contando os itens fixos do começo. */
    private val onMove: (from: Int, to: Int) -> Unit
) {
    var draggedKey by mutableStateOf<Any?>(null)
        private set

    /** Distância entre onde o item está na lista e onde o dedo o segura. */
    var offset by mutableFloatStateOf(0f)
        private set

    // Depois de uma troca, espera a lista se redesenhar antes de calcular a próxima
    private var expectedIndex: Int? = null

    fun start(key: Any) {
        draggedKey = key
        offset = 0f
        expectedIndex = null
    }

    fun stop() {
        draggedKey = null
        offset = 0f
    }

    fun dragBy(delta: Float) {
        offset += delta
        swapIfNeeded()
    }

    private fun dragged(): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo.find { it.key == draggedKey }

    private fun swapIfNeeded() {
        val item = dragged() ?: return
        if (expectedIndex != null && item.index != expectedIndex) return
        val center = item.offset + offset + item.size / 2f
        val target = list.layoutInfo.visibleItemsInfo.find {
            it.key != item.key && isMovable(it.key) &&
                // Passar do meio do vizinho evita vaivém quando as alturas são diferentes
                if (it.index > item.index) center > it.offset + it.size / 2f else center < it.offset + it.size / 2f
        }?.let { found ->
            // Um vizinho de cada vez
            val next = if (found.index > item.index) item.index + 1 else item.index - 1
            list.layoutInfo.visibleItemsInfo.find { it.index == next && isMovable(it.key) }
        } ?: return
        val newTop = if (target.index > item.index) target.offset + target.size - item.size else target.offset
        offset -= newTop - item.offset
        expectedIndex = target.index
        // Sem isto a lista acompanharia o primeiro item visível quando ele troca de lugar
        list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        onMove(item.index, target.index)
    }

    /** Rola a lista enquanto o item é segurado perto de uma das pontas. */
    suspend fun scrollAtEdges(edge: Float, step: Float) {
        while (true) {
            withFrameNanos { }
            val item = dragged() ?: continue
            val top = item.offset + offset
            val speed = when {
                top < list.layoutInfo.viewportStartOffset + edge -> -step
                top + item.size > list.layoutInfo.viewportEndOffset - edge -> step
                else -> continue
            }
            offset += list.scrollBy(speed)
            swapIfNeeded()
        }
    }
}

@Composable
fun rememberReorderState(list: LazyListState, isMovable: (Any) -> Boolean, onMove: (from: Int, to: Int) -> Unit): ReorderState {
    val move by rememberUpdatedState(onMove)
    val state = remember(list) { ReorderState(list, isMovable) { from, to -> move(from, to) } }
    val density = LocalDensity.current
    if (state.draggedKey != null) {
        LaunchedEffect(state) {
            with(density) { state.scrollAtEdges(edge = 24.dp.toPx(), step = 8.dp.toPx()) }
        }
    }
    return state
}

/** Alça que segura o item [key]. */
fun Modifier.dragHandle(state: ReorderState, key: Any): Modifier = pointerInput(state, key) {
    detectVerticalDragGestures(
        onDragStart = { state.start(key) },
        onDragEnd = { state.stop() },
        onDragCancel = { state.stop() }
    ) { change, delta ->
        change.consume()
        state.dragBy(delta)
    }
}
