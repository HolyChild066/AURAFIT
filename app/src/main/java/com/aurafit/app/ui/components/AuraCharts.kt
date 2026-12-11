package com.aurafit.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSurfaceContainerHighest
import com.aurafit.app.ui.theme.AuraTertiary
import java.time.LocalDate

@Composable
fun AuraLineChart(
    points: List<Pair<String, Float>>,
    modifier: Modifier = Modifier,
    lineColor: Color = AuraPrimary
) {
    if (points.isEmpty()) {
        Text(
            text = "Log sessions to see progression trends.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val minVal = points.minOf { it.second }
    val maxVal = points.maxOf { it.second }
    val range = (maxVal - minVal).takeIf { it > 0.01f } ?: 1f

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val padH = 16f
            val padV = 16f
            val w = size.width - padH * 2
            val h = size.height - padV * 2

            // Horizontal guide lines
            for (i in 0..2) {
                val y = padV + h * (i / 2f)
                drawLine(
                    color = AuraOutlineVariant.copy(alpha = 0.35f),
                    start = Offset(padH, y),
                    end = Offset(size.width - padH, y),
                    strokeWidth = 1.5f
                )
            }

            val coords = points.mapIndexed { idx, (_, v) ->
                val x = if (points.size == 1) size.width / 2f else padH + w * (idx.toFloat() / (points.size - 1))
                val norm = (v - minVal) / range
                val y = padV + h * (1f - norm)
                Offset(x, y)
            }

            if (coords.size > 1) {
                val path = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        lineTo(coords[i].x, coords[i].y)
                    }
                }
                drawPath(path = path, color = lineColor, style = Stroke(width = 6f, cap = StrokeCap.Round))
            }

            coords.forEach { pt ->
                drawCircle(color = lineColor, radius = 8f, center = pt)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().first,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Min ${"%.1f".format(minVal)} · Max ${"%.1f".format(maxVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = lineColor
            )
            Text(
                text = points.last().first,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AuraBarChart(
    bars: List<Pair<String, Float>>,
    modifier: Modifier = Modifier,
    barColor: Color = AuraTertiary,
    highlightLastBar: Boolean = false
) {
    if (bars.isEmpty()) {
        Text(
            text = "No weekly activity yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val maxVal = bars.maxOf { it.second }.coerceAtLeast(1f)
    val revealProgress = remember { Animatable(0f) }
    LaunchedEffect(bars) {
        revealProgress.snapTo(0f)
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val count = bars.size
            val gap = 14f
            val barWidth = ((size.width - gap * (count + 1)) / count).coerceAtLeast(10f)
            bars.forEachIndexed { idx, (_, value) ->
                val ratio = (value / maxVal).coerceIn(0f, 1f) * revealProgress.value
                val barHeight = (size.height * ratio).coerceAtLeast(if (value > 0f) 10f else 4f)
                val x = gap + idx * (barWidth + gap)
                val y = size.height - barHeight
                val isLast = idx == bars.lastIndex
                val fillColor = when {
                    value <= 0f -> AuraSurfaceContainerHighest
                    highlightLastBar && isLast -> AuraPrimary
                    highlightLastBar -> barColor.copy(alpha = 0.72f)
                    else -> barColor
                }
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            bars.forEach { (label, _) ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ConsistencyHeatmap(
    activityByDate: Map<LocalDate, Int>,
    weeks: Int = 12,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    val startMonday = today.minusDays((today.dayOfWeek.value - 1).toLong()).minusWeeks((weeks - 1).toLong())

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val gap = 6f
            val cols = weeks
            val rows = 7
            val cellW = ((size.width - gap * (cols - 1)) / cols).coerceAtLeast(6f)
            val cellH = ((size.height - gap * (rows - 1)) / rows).coerceAtLeast(6f)
            val cellSize = minOf(cellW, cellH)
            val startX = (size.width - (cols * cellSize + (cols - 1) * gap)) / 2f

            for (col in 0 until cols) {
                for (row in 0 until rows) {
                    val date = startMonday.plusDays((col * 7 + row).toLong())
                    val count = activityByDate[date] ?: 0
                    val color = when {
                        date.isAfter(today) -> AuraSurfaceContainerHighest.copy(alpha = 0.25f)
                        count == 0 -> AuraSurfaceContainerHighest
                        count == 1 -> AuraPrimary.copy(alpha = 0.55f)
                        else -> AuraPrimary
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(startX + col * (cellSize + gap), row * (cellSize + gap)),
                        size = Size(cellSize, cellSize),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Last $weeks weeks",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Active days: ${activityByDate.size}",
                style = MaterialTheme.typography.labelSmall,
                color = AuraPrimary
            )
        }
    }
}
