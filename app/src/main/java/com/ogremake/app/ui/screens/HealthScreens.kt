package com.ogremake.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ogremake.app.model.HeartRateSnapshot
import com.ogremake.app.model.SleepStageType
import com.ogremake.app.model.SleepSummary
import com.ogremake.app.model.VitalsSnapshot
import com.ogremake.app.ui.theme.LocalOgThemeExtras

@Composable
fun VitalsScreen(
    heartRate: HeartRateSnapshot,
    sleepSummary: SleepSummary,
    vitals: VitalsSnapshot,
    onToggleHeartRate: (Boolean) -> Unit,
    onSetHrInterval: (Int) -> Unit,
    onRefreshHr: () -> Unit,
    onRefreshSleep: (Int) -> Unit,
    onToggleSpO2: (Boolean) -> Unit,
    onToggleBp: (Boolean) -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Heart Rate", "Sleep Ratio", "SpO2 & BP")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedSubTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedSubTab == idx,
                    onClick = { selectedSubTab = idx },
                    text = { Text(title, maxLines = 1) }
                )
            }
        }

        when (selectedSubTab) {
            0 -> HeartRateTab(
                heartRate = heartRate,
                onToggleHeartRate = onToggleHeartRate,
                onSetHrInterval = onSetHrInterval,
                onRefreshHr = onRefreshHr
            )
            1 -> SleepRatioTab(
                sleep = sleepSummary,
                onRefreshSleep = onRefreshSleep
            )
            else -> OxygenAndBpTab(
                vitals = vitals,
                onToggleSpO2 = onToggleSpO2,
                onToggleBp = onToggleBp
            )
        }
    }
}

@Composable
private fun HeartRateTab(
    heartRate: HeartRateSnapshot,
    onToggleHeartRate: (Boolean) -> Unit,
    onSetHrInterval: (Int) -> Unit,
    onRefreshHr: () -> Unit
) {
    val extras = LocalOgThemeExtras.current
    val pulseScale by rememberInfiniteTransition(label = "hr_pulse").animateFloat(
        initialValue = 1f,
        targetValue = if (heartRate.isMeasuring) 1.18f else 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "hr_scale"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(extras.heartColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Favorite,
                            null,
                            tint = extras.heartColor,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (heartRate.liveBpm > 0) "${heartRate.liveBpm} BPM" else "-- BPM",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = extras.heartColor
                    )
                    Text(
                        text = if (heartRate.isMeasuring) "Measuring live heart rate..." else "Tap measure to query watch PPG sensor",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onToggleHeartRate(!heartRate.isMeasuring) },
                            colors = ButtonDefaults.buttonColors(containerColor = extras.heartColor)
                        ) {
                            Icon(
                                if (heartRate.isMeasuring) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (heartRate.isMeasuring) "Stop" else "Measure Now")
                        }
                        FilledTonalButton(onClick = onRefreshHr) {
                            Icon(Icons.Rounded.Refresh, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Sync 24h")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("24-Hour Curve", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Min ${heartRate.minBpm} • Avg ${heartRate.avgBpm} • Max ${heartRate.maxBpm}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HeartRateLineChart(
                        points = heartRate.hourlyCurve,
                        lineColor = extras.heartColor,
                        gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Continuous Auto-Measure", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(-1 to "Off", 15 to "15 min", 30 to "30 min", 60 to "60 min").forEach { (mins, label) ->
                            FilterChip(
                                selected = heartRate.continuousIntervalMin == mins,
                                onClick = { onSetHrInterval(mins) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeartRateLineChart(
    points: List<Int>,
    lineColor: Color,
    gridColor: Color
) {
    val valid = points.filter { it > 0 }
    if (valid.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "No 24-hour heart rate points synced yet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
    ) {
        val minVal = (valid.min() - 10).coerceAtLeast(35).toFloat()
        val maxVal = (valid.max() + 10).coerceAtMost(210).toFloat()
        val span = (maxVal - minVal).coerceAtLeast(20f)

        for (step in 0..3) {
            val y = size.height * (step / 3f)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }

        val linePath = Path()
        val fillPath = Path()
        var started = false
        var lastX = 0f
        val count = points.size.coerceAtLeast(2)

        points.forEachIndexed { index, bpm ->
            if (bpm > 0) {
                val x = (index.toFloat() / (count - 1).coerceAtLeast(1)) * size.width
                val normY = ((bpm - minVal) / span).coerceIn(0f, 1f)
                val y = size.height - normY * size.height
                if (!started) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                    started = true
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                lastX = x
            }
        }
        if (started) {
            fillPath.lineTo(lastX, size.height)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.35f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
private fun SleepRatioTab(
    sleep: SleepSummary,
    onRefreshSleep: (Int) -> Unit
) {
    val extras = LocalOgThemeExtras.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bedtime, null, tint = extras.deepSleepColor)
                            Spacer(Modifier.width(8.dp))
                            Text("Sleep Ratio Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Score ${sleep.qualityScore}/100",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier.size(168.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 18.dp.toPx()
                            if (sleep.totalSleepMin <= 0) {
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke)
                                )
                            } else {
                                val slices = listOf(
                                    extras.deepSleepColor to sleep.deepRatio,
                                    extras.lightSleepColor to sleep.lightRatio,
                                    extras.remSleepColor to sleep.remRatio,
                                    extras.awakeSleepColor to sleep.awakeRatio
                                )
                                var startAngle = -90f
                                slices.forEach { (color, ratio) ->
                                    val sweep = ratio * 360f
                                    if (sweep > 0.5f) {
                                        drawArc(
                                            color = color,
                                            startAngle = startAngle,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            style = Stroke(width = stroke, cap = StrokeCap.Butt)
                                        )
                                        startAngle += sweep
                                    }
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val h = sleep.totalSleepMin / 60
                            val m = sleep.totalSleepMin % 60
                            Text(
                                text = if (sleep.totalSleepMin > 0) "${h}h ${m}m" else "--",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Total Sleep",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(onClick = { onRefreshSleep(0) }) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Today")
                        }
                        FilledTonalButton(onClick = { onRefreshSleep(1) }) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Yesterday")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Stage Ratios", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SleepRatioRow("Deep Sleep", sleep.deepMin, sleep.deepRatio, "Ideal 18–25%", extras.deepSleepColor)
                    SleepRatioRow("Light Sleep", sleep.lightMin, sleep.lightRatio, "Ideal 45–55%", extras.lightSleepColor)
                    SleepRatioRow("REM Sleep", sleep.remMin, sleep.remRatio, "Ideal 18–25%", extras.remSleepColor)
                    SleepRatioRow("Awake", sleep.awakeMin, sleep.awakeRatio, "Ideal < 8%", extras.awakeSleepColor)
                }
            }
        }

        if (sleep.segments.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Sleep Stage Timeline", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            sleep.segments.forEach { seg ->
                                val color = when (seg.stage) {
                                    SleepStageType.DEEP -> extras.deepSleepColor
                                    SleepStageType.LIGHT -> extras.lightSleepColor
                                    SleepStageType.REM -> extras.remSleepColor
                                    SleepStageType.AWAKE -> extras.awakeSleepColor
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(seg.durationMin.toFloat().coerceAtLeast(1f))
                                        .fillMaxSize()
                                        .background(color)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val first = sleep.segments.first()
                            val last = sleep.segments.last()
                            Text(
                                formatMinOfDay(first.startMinuteOfDay),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                formatMinOfDay(last.endMinuteOfDay),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepRatioRow(
    label: String,
    minutes: Int,
    ratio: Float,
    idealHint: String,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("$label • ${minutes / 60}h ${minutes % 60}m", fontWeight = FontWeight.Medium)
            Text("${(ratio * 100).toInt()}% ($idealHint)", style = MaterialTheme.typography.labelMedium, color = color)
        }
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun OxygenAndBpTab(
    vitals: VitalsSnapshot,
    onToggleSpO2: (Boolean) -> Unit,
    onToggleBp: (Boolean) -> Unit
) {
    val extras = LocalOgThemeExtras.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bloodtype, null, tint = extras.spo2Color)
                            Spacer(Modifier.width(8.dp))
                            Text("Blood Oxygen (SpO2)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = if (vitals.spo2Percent > 0) "${vitals.spo2Percent}%" else "--%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = extras.spo2Color
                        )
                    }
                    Button(
                        onClick = { onToggleSpO2(!vitals.isMeasuringSpo2) },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.spo2Color)
                    ) {
                        Text(if (vitals.isMeasuringSpo2) "Stop SpO2" else "Measure SpO2")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Blood Pressure", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (vitals.systolic > 0) "${vitals.systolic}/${vitals.diastolic} mmHg" else "--/-- mmHg",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = extras.bpColor
                        )
                    }
                    Button(
                        onClick = { onToggleBp(!vitals.isMeasuringBp) },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.bpColor)
                    ) {
                        Text(if (vitals.isMeasuringBp) "Stop BP" else "Measure Blood Pressure")
                    }
                }
            }
        }
    }
}

private fun formatMinOfDay(minuteOfDay: Int): String {
    val norm = ((minuteOfDay % 1440) + 1440) % 1440
    return "%02d:%02d".format(norm / 60, norm % 60)
}
