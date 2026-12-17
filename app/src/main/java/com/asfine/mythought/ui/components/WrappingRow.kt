package com.asfine.mythought.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp

/** Content-sized wrapping for chips, using stable layout APIs and relative RTL placement. */
@Composable
fun WrappingRow(
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 8.dp,
    verticalGap: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gapX = horizontalGap.roundToPx()
        val gapY = verticalGap.roundToPx()
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val positions = mutableListOf<Pair<Int, Int>>()
        var x = 0
        var y = 0
        var rowHeight = 0
        var usedWidth = 0
        placeables.forEach { item ->
            if ((x > 0) && ((x + item.width) > constraints.maxWidth)) {
                x = 0
                y += rowHeight + gapY
                rowHeight = 0
            }
            positions += x to y
            usedWidth = maxOf(usedWidth, x + item.width)
            rowHeight = maxOf(rowHeight, item.height)
            x += item.width + gapX
        }
        val width = constraints.constrainWidth(
            if (constraints.hasBoundedWidth) constraints.maxWidth else usedWidth,
        )
        val height = constraints.constrainHeight(y + rowHeight)
        layout(width, height) {
            placeables.forEachIndexed { index, item ->
                val (left, top) = positions[index]
                item.placeRelative(left, top)
            }
        }
    }
}
