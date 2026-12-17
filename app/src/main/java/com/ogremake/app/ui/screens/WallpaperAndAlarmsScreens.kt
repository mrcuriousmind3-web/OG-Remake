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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ogremake.app.ble.WallpaperEncoder
import com.ogremake.app.model.CloudWatchFaceItem
import com.ogremake.app.model.WatchAlarm
import com.ogremake.app.model.WatchFaceLayout
import com.ogremake.app.service.OgPreGalleryPreset
import com.ogremake.app.service.OgPresetAssetLoader
import com.ogremake.app.service.WatchFaceStoreFetcher
import com.ogremake.app.ui.faces.AnimatedFaceStyle
import com.ogremake.app.ui.faces.AnimatedWatchFaceBackground
import com.ogremake.app.ui.faces.rememberGalleryAnimationPhase
import com.ogremake.app.ui.faces.renderFaceStyleToBitmap
import com.ogremake.app.ui.theme.OgGlassCard
import com.ogremake.app.ui.theme.OgGlassPill
import kotlinx.coroutines.launch

private sealed class ActivePreviewSource {
    data class Animated(val style: AnimatedFaceStyle) : ActivePreviewSource()
    data class CustomBitmap(val title: String, val bitmap: Bitmap, val md5: String = "") : ActivePreviewSource()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WallpaperStudioScreen(
    layout: WatchFaceLayout,
    uploadProgress: Float?,
    uploadStatus: String,
    onBack: (() -> Unit)? = null,
    onSelectBuiltInFace: (Int) -> Unit,
    onUploadWallpaper: (Bitmap, WatchFaceLayout) -> Unit,
    onApplyLayoutOnly: (WatchFaceLayout, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val animPhase = rememberGalleryAnimationPhase()

    var draftLayout by remember(layout) { mutableStateOf(layout) }
    var activeSource by remember {
        mutableStateOf<ActivePreviewSource>(ActivePreviewSource.Animated(AnimatedFaceStyle.GRAVITY_VORTEX))
    }
    var galleryTab by remember { mutableIntStateOf(0) } // 0 = Animated, 1 = OG Pre-Gallery, 2 = Cloud Store

    val preGalleryPresets = remember { OgPresetAssetLoader.loadPreGalleryPresets(context) }
    val animatedFaces = remember { AnimatedFaceStyle.entries.filter { it.isAnimated } }
    val staticOriginalFaces = remember { AnimatedFaceStyle.entries.filter { !it.isAnimated } }

    var cloudFaces by remember { mutableStateOf<List<CloudWatchFaceItem>>(emptyList()) }
    var cloudLoading by remember { mutableStateOf(false) }
    var cloudError by remember { mutableStateOf("") }
    val cloudBitmaps = remember { mutableStateMapOf<Int, Bitmap>() }

    fun loadCloudStore() {
        cloudLoading = true
        cloudError = ""
        scope.launch {
            val res = WatchFaceStoreFetcher.fetchStoreFaces(layout.supportTpls)
            res.onSuccess { list ->
                cloudFaces = list
                cloudLoading = false
                list.take(16).forEach { item ->
                    if (!cloudBitmaps.containsKey(item.id)) {
                        launch {
                            WatchFaceStoreFetcher.downloadBitmap(item.previewUrl).onSuccess { bmp ->
                                cloudBitmaps[item.id] = bmp
                            }
                        }
                    }
                }
            }.onFailure { err ->
                cloudLoading = false
                cloudError = err.message ?: "Unable to reach Crrepa store"
            }
        }
    }

    LaunchedEffect(galleryTab) {
        if (galleryTab == 2 && cloudFaces.isEmpty() && !cloudLoading) {
            loadCloudStore()
        }
    }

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
                    val scaled = WallpaperEncoder.cropAndScale(bmp, draftLayout.width, draftLayout.height)
                    activeSource = ActivePreviewSource.CustomBitmap("Custom Photo", scaled)
                }
            }
        }
    }

    // All 9 authentic OG Space watch face text colors
    val ogTextColors = listOf(
        Color.White,
        Color(0xFF111827),
        Color(0xFF67A7F7),
        Color(0xFF7FE797),
        Color(0xFF7FE7DF),
        Color(0xFFF78F4F),
        Color(0xFFB787E7),
        Color(0xFFF76F7F),
        Color(0xFFF7D717)
    )

    val widgetOptions = listOf(
        0 to "Off",
        1 to "Date",
        2 to "Sleep",
        3 to "Heart Rate",
        4 to "Steps"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        if (onBack != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    "Watch Face Gallery & Studio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live Interactive Watch Bezel Preview & Upload Actions
            item {
                OgGlassCard(accentTint = MaterialTheme.colorScheme.primary) {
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
                            Column {
                                Text("OG Gravity Face Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                val srcTitle = when (val s = activeSource) {
                                    is ActivePreviewSource.Animated -> "${s.style.title} (${if (s.style.isAnimated) "Live Animated" else "Preset"})"
                                    is ActivePreviewSource.CustomBitmap -> s.title
                                }
                                Text(
                                    srcTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                "${draftLayout.width}×${draftLayout.height}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Rounded-square watch bezel
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(width = 186.dp, height = 218.dp)
                                    .clip(RoundedCornerShape(34.dp))
                                    .background(Color(0xFF0A0F1A))
                                    .border(6.dp, Color(0xFF2D3952), RoundedCornerShape(34.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                when (val src = activeSource) {
                                    is ActivePreviewSource.Animated -> {
                                        AnimatedWatchFaceBackground(
                                            style = src.style,
                                            phase = animPhase,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    is ActivePreviewSource.CustomBitmap -> {
                                        Image(
                                            bitmap = src.bitmap.asImageBitmap(),
                                            contentDescription = src.title,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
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
                                            color = clockColor.copy(alpha = 0.90f),
                                            fontSize = 11.sp,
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
                                            color = clockColor.copy(alpha = 0.90f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .padding(start = 2.dp)
                                    .size(width = 7.dp, height = 34.dp)
                                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                    .background(Color(0xFF475569))
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { imagePicker.launch("image/*") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Wallpaper, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Album", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val bmp = when (val src = activeSource) {
                                        is ActivePreviewSource.CustomBitmap -> src.bitmap
                                        is ActivePreviewSource.Animated -> renderFaceStyleToBitmap(
                                            style = src.style,
                                            width = draftLayout.width,
                                            height = draftLayout.height,
                                            phase = animPhase
                                        )
                                    }
                                    onUploadWallpaper(bmp, draftLayout)
                                },
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Icon(Icons.Rounded.Upload, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Push to Watch", maxLines = 1)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val md5 = (activeSource as? ActivePreviewSource.CustomBitmap)?.md5?.ifEmpty { "0".repeat(32) } ?: "0".repeat(32)
                                onApplyLayoutOnly(draftLayout, md5)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Apply Clock Layout & Colors Only (0x38)")
                        }

                        val prog = uploadProgress
                        if (prog != null) {
                            LinearProgressIndicator(
                                progress = { prog },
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

            // 2. Face Gallery Tabs (Animated / OG Space Pre-Gallery / Cloud Store)
            item {
                OgGlassCard(accentTint = MaterialTheme.colorScheme.secondary) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Face Gallery", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            if (galleryTab == 2) {
                                IconButton(onClick = { loadCloudStore() }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Cloud")
                                }
                            }
                        }

                        TabRow(
                            selectedTabIndex = galleryTab,
                            containerColor = Color.Transparent
                        ) {
                            Tab(selected = galleryTab == 0, onClick = { galleryTab = 0 }, text = { Text("Animated (${animatedFaces.size})", maxLines = 1) })
                            Tab(selected = galleryTab == 1, onClick = { galleryTab = 1 }, text = { Text("OG Presets (${preGalleryPresets.size + staticOriginalFaces.size})", maxLines = 1) })
                            Tab(selected = galleryTab == 2, onClick = { galleryTab = 2 }, text = { Text("Cloud Store", maxLines = 1) })
                        }
                    }
                }
            }

            // Gallery Content Rows (2-column grid cleanly chunked into LazyColumn items)
            when (galleryTab) {
                0 -> {
                    val rows = animatedFaces.chunked(2)
                    items(rows) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { face ->
                                val selected = (activeSource as? ActivePreviewSource.Animated)?.style == face
                                OgGlassCard(
                                    modifier = Modifier.weight(1f),
                                    accentTint = Color(face.primaryHex),
                                    onClick = { activeSource = ActivePreviewSource.Animated(face) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(240f / 280f)
                                                .clip(RoundedCornerShape(22.dp))
                                                .border(
                                                    width = if (selected) 2.5.dp else 1.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f),
                                                    shape = RoundedCornerShape(22.dp)
                                                )
                                        ) {
                                            AnimatedWatchFaceBackground(style = face, phase = animPhase)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.SpaceBetween,
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                                                    OgGlassPill(tint = Color(face.primaryHex)) {
                                                        Text(
                                                            "LIVE",
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.White,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Text("12:04", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                                Text(face.subtitle, color = Color.White.copy(alpha = 0.78f), fontSize = 10.sp)
                                            }
                                        }
                                        Text(
                                            face.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                1 -> {
                    val presetCards = preGalleryPresets.map<OgPreGalleryPreset, @Composable (Modifier) -> Unit> { preset ->
                        { mod ->
                            val curTitle = (activeSource as? ActivePreviewSource.CustomBitmap)?.title
                            val selected = curTitle == preset.title
                            OgGlassCard(
                                modifier = mod,
                                accentTint = MaterialTheme.colorScheme.primary,
                                onClick = {
                                    activeSource = ActivePreviewSource.CustomBitmap(preset.title, preset.bitmap, preset.md5)
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(240f / 280f)
                                            .clip(RoundedCornerShape(22.dp))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(22.dp)
                                            )
                                    ) {
                                        Image(
                                            bitmap = preset.bitmap.asImageBitmap(),
                                            contentDescription = preset.title,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(10.dp),
                                            contentAlignment = Alignment.TopCenter
                                        ) {
                                            Text("12:04", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Text(
                                        preset.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("OG Space Preset", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } + staticOriginalFaces.map<AnimatedFaceStyle, @Composable (Modifier) -> Unit> { face ->
                        { mod ->
                            val selected = (activeSource as? ActivePreviewSource.Animated)?.style == face
                            OgGlassCard(
                                modifier = mod,
                                accentTint = Color(face.primaryHex),
                                onClick = { activeSource = ActivePreviewSource.Animated(face) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(240f / 280f)
                                            .clip(RoundedCornerShape(22.dp))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(22.dp)
                                            )
                                    ) {
                                        AnimatedWatchFaceBackground(style = face, phase = 0f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(10.dp),
                                            contentAlignment = Alignment.TopCenter
                                        ) {
                                            Text("12:04", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Text(face.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("OG Remake Preset", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    val chunked = presetCards.chunked(2)
                    items(chunked) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair[0](Modifier.weight(1f))
                            if (pair.size > 1) {
                                pair[1](Modifier.weight(1f))
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                else -> {
                    if (cloudLoading) {
                        item {
                            OgGlassCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("Loading Crrepa Pre-Face Store...")
                                }
                            }
                        }
                    } else if (cloudError.isNotEmpty()) {
                        item {
                            OgGlassCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Cloud gallery offline: $cloudError", style = MaterialTheme.typography.bodySmall)
                                    Button(onClick = { loadCloudStore() }) {
                                        Icon(Icons.Rounded.CloudDownload, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Retry Store")
                                    }
                                }
                            }
                        }
                    } else {
                        val rows = cloudFaces.chunked(2)
                        items(rows) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { item ->
                                    val bmp = cloudBitmaps[item.id]
                                    OgGlassCard(
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            if (bmp != null) {
                                                activeSource = ActivePreviewSource.CustomBitmap("Store #${item.id}", bmp)
                                            } else {
                                                scope.launch {
                                                    WatchFaceStoreFetcher.downloadBitmap(item.previewUrl).onSuccess { downloaded ->
                                                        cloudBitmaps[item.id] = downloaded
                                                        activeSource = ActivePreviewSource.CustomBitmap("Store #${item.id}", downloaded)
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(240f / 280f)
                                                    .clip(RoundedCornerShape(22.dp))
                                                    .background(Color(0xFF0A0F1A)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp.asImageBitmap(),
                                                        contentDescription = "Store Face ${item.id}",
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                } else {
                                                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                                                }
                                            }
                                            Text("Store #${item.id}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                            Text("Template ${item.tplId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 3. OG Space Clock, Widgets & 9-Color Customizer
            item {
                OgGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Time, Widgets & Text Color", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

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

                        Text("Above Time", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            widgetOptions.forEach { (id, label) ->
                                FilterChip(
                                    selected = draftLayout.topContent == id,
                                    onClick = { draftLayout = draftLayout.copy(topContent = id) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Text("Below Time", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            widgetOptions.forEach { (id, label) ->
                                FilterChip(
                                    selected = draftLayout.bottomContent == id,
                                    onClick = { draftLayout = draftLayout.copy(bottomContent = id) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Text("Text Color (OG Space Palette)", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ogTextColors.forEach { color ->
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
                                            tint = if (color == Color.White || color == Color(0xFFF7D717)) Color.Black else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Built-In On-Watch Faces (CMD 0x19)
            item {
                OgGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Built-In Watch Faces (0x19)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..6).forEach { faceIdx ->
                                FilterChip(
                                    selected = layout.activeFaceIndex == faceIdx,
                                    onClick = { onSelectBuiltInFace(faceIdx) },
                                    label = { Text("Dial $faceIdx") }
                                )
                            }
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
    onBack: (() -> Unit)? = null,
    onSaveAlarm: (WatchAlarm) -> Unit,
    onDeleteAlarm: (Int) -> Unit
) {
    var editingAlarm by remember { mutableStateOf<WatchAlarm?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (onBack != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Watch Alarms", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }

        Scaffold(
            containerColor = Color.Transparent,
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
                        OgGlassCard {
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
