package com.ogremake.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ogremake.app.ble.WallpaperEncoder
import com.ogremake.app.model.WatchAlarm
import com.ogremake.app.model.WatchFaceLayout

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WallpaperStudioScreen(
    layout: WatchFaceLayout,
    uploadProgress: Float?,
    uploadStatus: String,
    onSelectBuiltInFace: (Int) -> Unit,
    onUploadWallpaper: (Bitmap, WatchFaceLayout) -> Unit,
    onApplyLayoutOnly: (WatchFaceLayout) -> Unit
) {
    val context = LocalContext.current
    var draftLayout by remember(layout) { mutableStateOf(layout) }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = true
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }
                if (bmp != null) {
                    selectedBitmap = WallpaperEncoder.cropAndScale(bmp, draftLayout.width, draftLayout.height)
                }
            }
        }
    }

    val colorPalette = listOf(
        Color.White,
        Color(0xFF00E5C3),
        Color(0xFFFF476F),
        Color(0xFFFFD166),
        Color(0xFF38BDF8),
        Color(0xFFA855F7),
        Color(0xFF111827)
    )

    val widgetOptions = listOf(
        0 to "Off",
        1 to "Date",
        2 to "Sleep",
        3 to "Heart Rate",
        4 to "Steps"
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
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("OG Gravity Face Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${draftLayout.width}×${draftLayout.height} • ${draftLayout.compression.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Watch bezel live preview
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(width = 186.dp, height = 218.dp)
                                .clip(RoundedCornerShape(32.dp))
                                .background(Color(0xFF0E131F))
                                .border(6.dp, Color(0xFF283247), RoundedCornerShape(32.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = selectedBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Watch Wallpaper Preview",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                                    Color(0xFF090D18)
                                                )
                                            )
                                        )
                                )
                            }

                            val clockColor = Color(draftLayout.textColorArgb)
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 22.dp),
                                verticalArrangement = if (draftLayout.timePosition == 0) Arrangement.Top else Arrangement.Bottom,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (draftLayout.topContent != 0) {
                                    Text(
                                        text = widgetPreviewText(draftLayout.topContent),
                                        color = clockColor.copy(alpha = 0.88f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = "12:04",
                                    color = clockColor,
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (draftLayout.bottomContent != 0) {
                                    Text(
                                        text = widgetPreviewText(draftLayout.bottomContent),
                                        color = clockColor.copy(alpha = 0.88f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        // Side crown
                        Box(
                            modifier = Modifier
                                .padding(start = 2.dp)
                                .size(width = 7.dp, height = 34.dp)
                                .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                .background(Color(0xFF3E4A63))
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { imagePicker.launch("image/*") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Wallpaper, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Photo")
                        }
                        Button(
                            onClick = {
                                val bmp = selectedBitmap
                                if (bmp != null) {
                                    onUploadWallpaper(bmp, draftLayout)
                                } else {
                                    onApplyLayoutOnly(draftLayout)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (selectedBitmap != null) "Upload Face" else "Save Layout")
                        }
                    }

                    if (uploadProgress != null) {
                        LinearProgressIndicator(
                            progress = { uploadProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                    if (uploadStatus.isNotEmpty()) {
                        Text(
                            uploadStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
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
                    Text("Clock & Widget Customization", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Text("Time Position", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = draftLayout.timePosition == 0,
                            onClick = { draftLayout = draftLayout.copy(timePosition = 0) },
                            label = { Text("Top") }
                        )
                        FilterChip(
                            selected = draftLayout.timePosition == 1,
                            onClick = { draftLayout = draftLayout.copy(timePosition = 1) },
                            label = { Text("Bottom") }
                        )
                    }

                    Text("Top Widget", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        widgetOptions.forEach { (id, label) ->
                            FilterChip(
                                selected = draftLayout.topContent == id,
                                onClick = { draftLayout = draftLayout.copy(topContent = id) },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Bottom Widget", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        widgetOptions.forEach { (id, label) ->
                            FilterChip(
                                selected = draftLayout.bottomContent == id,
                                onClick = { draftLayout = draftLayout.copy(bottomContent = id) },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Clock Text Color (RGB565)", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        colorPalette.forEach { color ->
                            val argb = color.toArgb()
                            val selected = draftLayout.textColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable { draftLayout = draftLayout.copy(textColorArgb = argb) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        null,
                                        tint = if (color == Color.White) Color.Black else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Built-In Watch Faces", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..6).forEach { faceIdx ->
                            FilterChip(
                                selected = layout.activeFaceIndex == faceIdx,
                                onClick = { onSelectBuiltInFace(faceIdx) },
                                label = { Text("Face $faceIdx") }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun widgetPreviewText(code: Int): String = when (code) {
    1 -> "THU DEC 17"
    2 -> "SLEEP 7h 24m"
    3 -> "♥ 74 BPM"
    4 -> "6,420 STEPS"
    else -> ""
}

@Composable
fun AlarmsScreen(
    alarms: List<WatchAlarm>,
    onSaveAlarm: (WatchAlarm) -> Unit,
    onDeleteAlarm: (Int) -> Unit
) {
    var editingAlarm by remember { mutableStateOf<WatchAlarm?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val nextId = (0..7).firstOrNull { id -> alarms.none { it.id == id } } ?: 0
                    editingAlarm = WatchAlarm(
                        id = nextId,
                        enabled = true,
                        hour = 7,
                        minute = 30,
                        repeatMask = 0x7F,
                        label = "Alarm ${nextId + 1}"
                    )
                }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Alarm")
            }
        }
    ) { padding ->
        if (alarms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Rounded.Alarm,
                        null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("No alarms configured", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tap + to add a watch alarm synced via 0xB9 / 0x11",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(alarms, key = { it.id }) { alarm ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "%02d:%02d".format(alarm.hour, alarm.minute),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = alarm.repeatLabel(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { editingAlarm = alarm }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                                }
                                IconButton(onClick = { onDeleteAlarm(alarm.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                                }
                                Switch(
                                    checked = alarm.enabled,
                                    onCheckedChange = { checked ->
                                        onSaveAlarm(alarm.copy(enabled = checked))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val current = editingAlarm
    if (current != null) {
        AlarmEditorDialog(
            initial = current,
            onDismiss = { editingAlarm = null },
            onConfirm = { saved ->
                onSaveAlarm(saved)
                editingAlarm = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmEditorDialog(
    initial: WatchAlarm,
    onDismiss: () -> Unit,
    onConfirm: (WatchAlarm) -> Unit
) {
    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }
    var mask by remember { mutableIntStateOf(initial.repeatMask) }
    val days = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Watch Alarm") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Hour", style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { hour = (hour + 23) % 24 }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("-") }
                            Text("%02d".format(hour), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 10.dp), fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = { hour = (hour + 1) % 24 }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("+") }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Min", style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { minute = (minute + 59) % 60 }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("-") }
                            Text("%02d".format(minute), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 10.dp), fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = { minute = (minute + 1) % 60 }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("+") }
                        }
                    }
                }

                Text("Repeat Days (leave empty for Once)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    days.forEachIndexed { idx, name ->
                        val active = (mask and (1 shl idx)) != 0
                        FilterChip(
                            selected = active,
                            onClick = { mask = mask xor (1 shl idx) },
                            label = { Text(name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(initial.copy(hour = hour, minute = minute, repeatMask = mask))
            }) { Text("Save to Watch") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
