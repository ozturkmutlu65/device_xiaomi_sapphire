/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * An open ring with a number in it.
 *
 * @param part How much of the ring is filled
 */
@Composable
fun Gauge(title: String, value: String, unit: String, part: Float, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(part.coerceIn(0f, 1f), label = "gauge")
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(6.dp),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val width = 9.dp.toPx()
                val stroke = Stroke(width, cap = StrokeCap.Round)
                val corner = Offset(width / 2, width / 2)
                val ring = Size(size.width - width, size.height - width)
                drawArc(colors.surfaceContainerHighest, 135f, 270f, false, corner, ring, style = stroke)
                if (shown > 0.01f) {
                    drawArc(colors.primary, 135f, 270f * shown, false, corner, ring, style = stroke)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * How a frequency went over the last minute.
 *
 * @param values From 0 to 1, the latest is the last
 * @param room How many values fit
 */
@Composable
fun History(values: List<Float>, room: Int, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(110.dp)) {
        for (i in 0..4) {
            val y = size.height * i / 4
            drawLine(grid.copy(alpha = 0.4f), Offset(0f, y), Offset(size.width, y))
        }
        if (values.size < 2) return@Canvas
        val step = size.width / (room - 1)
        val start = size.width - step * (values.size - 1)
        val line = Path()
        values.forEachIndexed { i, value ->
            val x = start + step * i
            val y = size.height * (1 - value.coerceIn(0f, 1f))
            if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(start, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0f))))
        drawPath(line, color, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round))
    }
}
