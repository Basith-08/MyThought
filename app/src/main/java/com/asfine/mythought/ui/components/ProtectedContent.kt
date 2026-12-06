package com.asfine.mythought.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics

/** Keep editor/navigation state alive while hiding content and blocking access when locked. */
@Composable
fun ProtectedContent(
    isUnlocked: Boolean,
    lockedContent: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val focusManager = LocalFocusManager.current
    LaunchedEffect(isUnlocked) {
        if (!isUnlocked) focusManager.clearFocus(force = true)
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .alpha(if (isUnlocked) 1f else 0f)
                .then(if (isUnlocked) Modifier else Modifier.clearAndSetSemantics {})
        ) { content() }
        if (!isUnlocked) {
            Surface(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach {
                            if (!it.isConsumed) it.consume()
                        }
                    }
                }
            }) { lockedContent() }
        }
    }
}
