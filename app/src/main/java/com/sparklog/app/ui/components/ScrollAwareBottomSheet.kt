package com.sparklog.app.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.sparklog.app.ui.theme.LocalSparkColors

/**
 * Pure state machine governing scroll-first dismissal for bottom sheets:
 * - If content is NOT at the top (scrollOffset > 0) when a gesture starts, all downward drag
 *   and fling residuals in that gesture are consumed so the list scrolls to top and stops cleanly
 *   without pulling the sheet down.
 * - If content starts at top (scrollOffset == 0) and is scrolled down mid-gesture (scrollOffset > 0),
 *   reversing upward in the same gesture also stops cleanly at the top.
 * - Only when the content is ALREADY at the top (scrollOffset == 0) at gesture start does a
 *   downward pull pass through to dismiss the sheet smoothly.
 */
class BottomSheetScrollGate(
    private val currentScrollOffset: () -> Int
) {
    private var pointerActive: Boolean = false
    private var allowDismissForCurrentGesture: Boolean = true

    fun onGestureStart() {
        pointerActive = true
        allowDismissForCurrentGesture = currentScrollOffset() == 0
    }

    fun onScrollObserved() {
        if (currentScrollOffset() > 0) {
            allowDismissForCurrentGesture = false
        }
    }

    fun onGestureEnd() {
        // Keep allowDismissForCurrentGesture intact until next gesture start
        // so the immediate post-UP fling inherits the same gate decision.
        pointerActive = false
    }

    fun shouldPassDownwardToSheet(): Boolean {
        if (currentScrollOffset() > 0) {
            allowDismissForCurrentGesture = false
            return false
        }
        return allowDismissForCurrentGesture
    }

    fun consumePostScrollDownward(availableY: Float): Float {
        onScrollObserved()
        if (availableY > 0f && !shouldPassDownwardToSheet()) {
            return availableY
        }
        return 0f
    }

    fun consumePostFlingDownward(availableY: Float): Float {
        onScrollObserved()
        if (availableY > 0f && !shouldPassDownwardToSheet()) {
            return availableY
        }
        return 0f
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrollAwareModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val gate = remember(scrollState) { BottomSheetScrollGate { scrollState.value } }

    val nestedConnection = remember(gate) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                gate.onScrollObserved()
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val blockedY = gate.consumePostScrollDownward(available.y)
                return if (blockedY > 0f) Offset(0f, blockedY) else Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val blockedY = gate.consumePostFlingDownward(available.y)
                return if (blockedY > 0f) Velocity(0f, blockedY) else Velocity.Zero
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = Color.Black.copy(alpha = 0.36f),
        // Render handle inside the scroll-gated column so every touch obeys the scroll-to-top rule
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(gate) {
                    awaitPointerEventScope {
                        var wasDown = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val anyDown = event.changes.any { it.pressed }
                            if (anyDown && !wasDown) {
                                gate.onGestureStart()
                            } else if (!anyDown && wasDown) {
                                gate.onGestureEnd()
                            }
                            wasDown = anyDown
                        }
                    }
                }
                .nestedScroll(nestedConnection)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(LocalSparkColors.current.inkMuted.copy(alpha = 0.45f))
                )
            }
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}
