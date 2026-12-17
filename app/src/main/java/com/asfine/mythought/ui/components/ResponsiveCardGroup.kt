package com.asfine.mythought.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Reflow cards using the space available to this component, including enlarged text. */
@Composable
fun ResponsiveCardGroup(
    count: Int,
    maxColumns: Int = 2,
    minItemWidth: Dp = 144.dp,
    content: @Composable (Int, Modifier) -> Unit
) {
    val textScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((this.maxWidth + 12.dp) / (minItemWidth * textScale + 12.dp))
            .toInt().coerceIn(1, maxColumns)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            (0 until count).chunked(columns).forEach { indices ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    indices.forEach { index -> content(index, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(columns - indices.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
