package com.example.moose.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.example.moose.ui.viewmodel.AppUsageStat

@Composable
fun UsageStatRow(
    stat: AppUsageStat,
    maxUsageMs: Long,
    modifier: Modifier = Modifier,
    showAppLabel: Boolean = true
) {
    val barColor = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        if (showAppLabel) {
            Text(
                text = stat.label,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatMetricCard(
                label = "Last 24h",
                primaryValue = formatDurationValue(stat.last24hMs),
                primaryUnit = "min",
                secondaryValue = stat.last24hLaunches.toString(),
                secondaryUnit = "opens",
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                label = "Today",
                primaryValue = formatDurationValue(stat.todayMs),
                primaryUnit = "min",
                secondaryValue = stat.todayLaunches.toString(),
                secondaryUnit = "opens",
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                label = "7d avg",
                primaryValue = formatDurationValue(stat.avg7dMs),
                primaryUnit = "min",
                secondaryValue = formatAvgLaunches(stat.avg7dLaunches),
                secondaryUnit = "opens",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val fraction = (stat.todayMs.toFloat() / maxUsageMs.toFloat()).coerceIn(0f, 1f)
            val barWidth = size.width * fraction
            if (barWidth > 0f) {
                drawRoundRect(
                    color = barColor,
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            }
        }
    }
}

/**
 * Extended row shown in the Stats screen that renders all three measurement methods so the user
 * can compare them and decide which one best matches reality for their device.
 */
@Composable
fun UsageStatRowMultiMethod(
    stat: AppUsageStat,
    maxUsageMs: Long,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Text(text = stat.label, style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(6.dp))

        // ── Method A ─────────────────────────────────────────────────────────
        MethodHeader(
            label = "A – Aggregate (queryAndAggregateUsageStats)",
            tooltip = "Android's internal counter; may lag by several minutes"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatMetricCard(
                label = "Last 24h",
                primaryValue = formatDurationValue(stat.last24hMs),
                primaryUnit = "min",
                secondaryValue = stat.last24hLaunches.toString(),
                secondaryUnit = "opens",
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                label = "Today",
                primaryValue = formatDurationValue(stat.todayMs),
                primaryUnit = "min",
                secondaryValue = stat.todayLaunches.toString(),
                secondaryUnit = "opens",
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                label = "7d avg",
                primaryValue = formatDurationValue(stat.avg7dMs),
                primaryUnit = "min",
                secondaryValue = formatAvgLaunches(stat.avg7dLaunches),
                secondaryUnit = "opens",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ── Method B ─────────────────────────────────────────────────────────
        MethodHeader(
            label = "B – Event stream (queryEvents)",
            tooltip = "Sums FG→BG intervals; includes current open session; ≤7 days history"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatMetricCard(
                label = "Last 24h",
                primaryValue = formatDurationValue(stat.last24hMs),
                primaryUnit = "min",
                secondaryValue = "–",
                secondaryUnit = "opens",
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                label = "Today",
                primaryValue = formatDurationValue(stat.todayMs),
                primaryUnit = "min",
                secondaryValue = "–",
                secondaryUnit = "opens",
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ── Method C ─────────────────────────────────────────────────────────
        MethodHeader(
            label = "C – Daily bucket (queryUsageStats INTERVAL_DAILY)",
            tooltip = "OS-maintained daily counter; matches Android Settings screen"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatMetricCard(
                label = "Today",
                primaryValue = formatDurationValue(stat.todayMsIntervalDaily),
                primaryUnit = "min",
                secondaryValue = "–",
                secondaryUnit = "opens",
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.weight(2f))
        }

        Spacer(modifier = Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val fraction = (stat.todayMs.toFloat() / maxUsageMs.toFloat()).coerceIn(0f, 1f)
            val barWidth = size.width * fraction
            if (barWidth > 0f) {
                drawRoundRect(
                    color = barColor,
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun MethodHeader(label: String, tooltip: String) {
    Column(modifier = Modifier.padding(bottom = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = tooltip,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatMetricCard(
    label: String,
    primaryValue: String,
    primaryUnit: String,
    secondaryValue: String,
    secondaryUnit: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricValue(
                    value = primaryValue,
                    unit = primaryUnit,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .size(width = 1.dp, height = 40.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                MetricValue(
                    value = secondaryValue,
                    unit = secondaryUnit,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricValue(
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

fun formatAvgLaunches(avg: Float): String =
    if (avg == 0f) "0" else String.format("%.1f", avg)

private fun formatDurationValue(ms: Long): String {
    val totalMinutes = ms / 60_000L
    return if (totalMinutes == 0L && ms > 0L) "<1" else totalMinutes.toString()
}

fun formatDuration(ms: Long): String {
    val totalMinutes = ms / 60_000L
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        totalMinutes > 0 -> "${minutes}m"
        else -> "< 1m"
    }
}