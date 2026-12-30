package com.lumina.media.ui.studio

import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lumina.media.core.theme.CyanAccent
import com.lumina.media.core.theme.RoseAccent
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.ImageUtils
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.engine.photo.DrawStroke
import com.lumina.media.engine.photo.PhotoAdjustments
import com.lumina.media.engine.photo.PhotoEditorEngine
import com.lumina.media.engine.photo.PhotoFilter
import com.lumina.media.engine.photo.TextAnnotation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PhotoEditorScreen(
    uri: Uri,
    onBack: () -> Unit,
    onExported: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourcePreview by remember { mutableStateOf<Bitmap?>(null) }
    var editedPreview by remember { mutableStateOf<Bitmap?>(null) }
    var adjustments by remember { mutableStateOf(PhotoAdjustments()) }
    var strokes by remember { mutableStateOf<List<DrawStroke>>(emptyList()) }
    var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var annotations by remember { mutableStateOf<List<TextAnnotation>>(emptyList()) }
    var brushColor by remember { mutableStateOf(0xFF22D3EE.toInt()) }
    var tab by remember { mutableIntStateOf(0) } // 0 Filter, 1 Adjust, 2 Crop, 3 Markup
    var showOriginal by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showTextDialog by remember { mutableStateOf(false) }
    var previewSize by remember { mutableStateOf(IntSize(1, 1)) }

    LaunchedEffect(uri) {
        sourcePreview = ImageUtils.decodeSampledBitmap(context, uri, 1280)
    }

    LaunchedEffect(sourcePreview, adjustments, strokes, annotations) {
        val src = sourcePreview ?: return@LaunchedEffect
        editedPreview = withContext(Dispatchers.Default) {
            PhotoEditorEngine.renderEditedBitmap(src, adjustments, strokes, annotations)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF08080B))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White) }
                Text("Edit Photo", style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showOriginal = !showOriginal }) {
                    Icon(Icons.Rounded.Compare, "Compare", tint = if (showOriginal) CyanAccent else Color.White)
                }
                Button(
                    onClick = {
                        if (saving) return@Button
                        saving = true
                        scope.launch {
                            val full = ImageUtils.decodeSampledBitmap(context, uri, 3200)
                            val rendered = full?.let {
                                val r = withContext(Dispatchers.Default) {
                                    PhotoEditorEngine.renderEditedBitmap(it, adjustments, strokes, annotations)
                                }
                                if (it !== r) it.recycle()
                                r
                            }
                            if (rendered != null) {
                                val saved = MediaSaver.saveBitmapToGallery(
                                    context,
                                    rendered,
                                    "LuminaEdit_${Formatters.fileStamp()}",
                                    subFolder = "Lumina"
                                )
                                rendered.recycle()
                                saving = false
                                if (saved != null) {
                                    Toast.makeText(context, "Saved to Pictures/Lumina!", Toast.LENGTH_SHORT).show()
                                    onExported(saved)
                                }
                            } else {
                                saving = false
                                Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = CircleShape
                ) {
                    if (saving) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    else {
                        Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                }
            }
        }

        // Preview canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = if (showOriginal) sourcePreview else (editedPreview ?: sourcePreview)
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { previewSize = it }
                        .pointerInput(tab, brushColor) {
                            if (tab == 3) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        activePoints = listOf((offset.x / previewSize.width) to (offset.y / previewSize.height))
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val pt = (change.position.x / previewSize.width).coerceIn(0f, 1f) to
                                            (change.position.y / previewSize.height).coerceIn(0f, 1f)
                                        activePoints = activePoints + pt
                                        strokes = strokes.dropLastWhile { false }
                                    },
                                    onDragEnd = {
                                        if (activePoints.size >= 2) {
                                            strokes = strokes + DrawStroke(activePoints, brushColor, 0.012f)
                                        }
                                        activePoints = emptyList()
                                    }
                                )
                            } else {
                                detectTapGestures(onLongPress = { showOriginal = true }, onTap = { showOriginal = false })
                            }
                        }
                )
                if (activePoints.size >= 2) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        val path = androidx.compose.ui.graphics.Path()
                        activePoints.forEachIndexed { idx, (px, py) ->
                            val x = px * size.width
                            val y = py * size.height
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = Color(brushColor),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 10f,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                join = androidx.compose.ui.graphics.StrokeJoin.Round
                            )
                        )
                    }
                }
            } else {
                CircularProgressIndicator(color = CyanAccent)
            }
            if (showOriginal) {
                Text(
                    "ORIGINAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Bottom controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(top = 10.dp, bottom = 14.dp)
        ) {
            when (tab) {
                0 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PhotoFilter.entries.forEach { f ->
                            FilterChipPill(
                                label = f.label,
                                selected = adjustments.filter == f,
                                onClick = { adjustments = adjustments.copy(filter = f) }
                            )
                        }
                    }
                }
                1 -> {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        AdjustSlider("Brightness", adjustments.brightness, -1f..1f) { adjustments = adjustments.copy(brightness = it) }
                        AdjustSlider("Contrast", adjustments.contrast, -1f..1f) { adjustments = adjustments.copy(contrast = it) }
                        AdjustSlider("Saturation", adjustments.saturation, -1f..1f) { adjustments = adjustments.copy(saturation = it) }
                        AdjustSlider("Warmth", adjustments.warmth, -1f..1f) { adjustments = adjustments.copy(warmth = it) }
                        AdjustSlider("Vignette", adjustments.vignette, 0f..1f) { adjustments = adjustments.copy(vignette = it) }
                    }
                }
                2 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("Free" to null, "1:1" to 1f, "4:5" to 0.8f, "3:4" to 0.75f, "9:16" to (9f / 16f), "16:9" to (16f / 9f)).forEach { (lbl, r) ->
                            FilterChipPill(lbl, adjustments.cropRatio == r, { adjustments = adjustments.copy(cropRatio = r) })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { adjustments = adjustments.copy(rotateQuarter = (adjustments.rotateQuarter + 1) % 4) }) {
                            Icon(Icons.Rounded.RotateRight, "Rotate", tint = Color.White)
                        }
                        IconButton(onClick = { adjustments = adjustments.copy(flipH = !adjustments.flipH) }) {
                            Icon(Icons.Rounded.Flip, "Flip H", tint = Color.White)
                        }
                        Text("Tilt ${adjustments.straightenDeg.toInt()}°", style = MaterialTheme.typography.labelSmall, color = CyanAccent)
                        Slider(
                            value = adjustments.straightenDeg,
                            onValueChange = { adjustments = adjustments.copy(straightenDeg = it) },
                            valueRange = -15f..15f,
                            modifier = Modifier.width(140.dp)
                        )
                    }
                }
                3 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(0xFF22D3EE.toInt(), 0xFFFF5C8A.toInt(), 0xFFF59E0B.toInt(), 0xFFFFFFFF.toInt(), 0xFF7B73FF.toInt()).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(if (brushColor == c) 2.5.dp else 0.dp, Color.White, CircleShape)
                                    .clickable { brushColor = c }
                            )
                        }
                        IconButton(onClick = { if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) }) {
                            Icon(Icons.Rounded.Undo, "Undo", tint = Color.White)
                        }
                        IconButton(onClick = { showTextDialog = true }) {
                            Icon(Icons.Rounded.TextFields, "Add text", tint = CyanAccent)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SegmentedPillBar(
                options = listOf("Filters", "Adjust", "Crop", "Markup"),
                selectedIndex = tab,
                onSelect = { tab = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
        }
    }

    if (showTextDialog) {
        var txt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Add Text") },
            text = { OutlinedTextField(value = txt, onValueChange = { txt = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (txt.isNotBlank()) annotations = annotations + TextAnnotation(txt.trim(), colorInt = AColor.WHITE)
                    showTextDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showTextDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdjustSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(34.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.width(74.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text("${(value * 100).toInt()}", style = MaterialTheme.typography.labelSmall, color = CyanAccent, modifier = Modifier.width(34.dp))
    }
}
