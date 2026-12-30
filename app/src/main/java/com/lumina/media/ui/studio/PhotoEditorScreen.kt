package com.lumina.media.ui.studio

import android.graphics.Color as AColor
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.ui.ThumbIconButton
import com.lumina.media.core.util.ExportSaveMode
import com.lumina.media.core.util.ImageUtils
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.core.util.OverwriteResult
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
    onRequestWritePermission: (Uri, () -> Unit) -> Unit = { _, onOk -> onOk() },
    onBack: () -> Unit,
    onExported: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourcePreview by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var editedPreview by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var adjustments by remember { mutableStateOf(PhotoAdjustments()) }
    var strokes by remember { mutableStateOf<List<DrawStroke>>(emptyList()) }
    var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var annotations by remember { mutableStateOf<List<TextAnnotation>>(emptyList()) }
    var brushColor by remember { mutableStateOf(0xFFFFFFFF.toInt()) }
    var tab by remember { mutableIntStateOf(0) }
    var showOriginal by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showTextDialog by remember { mutableStateOf(false) }
    var showSaveSheet by remember { mutableStateOf(false) }
    var previewSize by remember { mutableStateOf(IntSize(1, 1)) }
    val sourceLoc = remember(uri) { MediaSaver.resolveSourceLocation(context, uri, "image/jpeg") }

    LaunchedEffect(uri) { sourcePreview = ImageUtils.decodeSampledBitmap(context, uri, 1280) }
    LaunchedEffect(sourcePreview, adjustments, strokes, annotations) {
        val src = sourcePreview ?: return@LaunchedEffect
        editedPreview = withContext(Dispatchers.Default) {
            PhotoEditorEngine.renderEditedBitmap(src, adjustments, strokes, annotations)
        }
    }

    androidx.activity.compose.BackHandler(onBack = onBack)

    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Black,
        contentColor = Color.White
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(14.dp),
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
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val path = Path()
                        activePoints.forEachIndexed { idx, (px, py) ->
                            val x = px * size.width; val y = py * size.height
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path, color = Color(brushColor),
                            style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            } else {
                CircularProgressIndicator(color = Color.White)
            }
            if (showOriginal) {
                Text(
                    "ORIGINAL", style = MaterialTheme.typography.labelSmall, color = Color.Black,
                    modifier = Modifier.align(Alignment.TopCenter).clip(CircleShape).background(Color.White).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // One-hand Bottom Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B0B0B))
                .border(0.8.dp, Color.White.copy(alpha = 0.1f))
                .padding(top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (tab) {
                0 -> Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PhotoFilter.entries.forEach { f ->
                        FilterChipPill(f.label, adjustments.filter == f, { adjustments = adjustments.copy(filter = f) })
                    }
                }
                1 -> Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                    AdjustSlider("Brightness", adjustments.brightness, -1f..1f) { adjustments = adjustments.copy(brightness = it) }
                    AdjustSlider("Contrast", adjustments.contrast, -1f..1f) { adjustments = adjustments.copy(contrast = it) }
                    AdjustSlider("Saturation", adjustments.saturation, -1f..1f) { adjustments = adjustments.copy(saturation = it) }
                    AdjustSlider("Warmth", adjustments.warmth, -1f..1f) { adjustments = adjustments.copy(warmth = it) }
                    AdjustSlider("Vignette", adjustments.vignette, 0f..1f) { adjustments = adjustments.copy(vignette = it) }
                }
                2 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Free" to null, "1:1" to 1f, "4:5" to 0.8f, "3:4" to 0.75f, "9:16" to (9f / 16f), "16:9" to (16f / 9f)).forEach { (lbl, r) ->
                            FilterChipPill(lbl, adjustments.cropRatio == r, { adjustments = adjustments.copy(cropRatio = r) })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { adjustments = adjustments.copy(rotateQuarter = (adjustments.rotateQuarter + 1) % 4) }) {
                            Icon(Icons.AutoMirrored.Rounded.RotateRight, "Rotate", tint = Color.White)
                        }
                        IconButton(onClick = { adjustments = adjustments.copy(flipH = !adjustments.flipH) }) {
                            Icon(Icons.Rounded.Flip, "Flip H", tint = Color.White)
                        }
                        Text("${adjustments.straightenDeg.toInt()}°", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        Slider(value = adjustments.straightenDeg, onValueChange = { adjustments = adjustments.copy(straightenDeg = it) }, valueRange = -15f..15f, modifier = Modifier.width(140.dp))
                    }
                }
                3 -> Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFF737373.toInt(), 0xFFD4D4D4.toInt()).forEach { c ->
                        Box(
                            modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                                .border(if (brushColor == c) 2.5.dp else 1.dp, Color.White, CircleShape)
                                .clickable { brushColor = c }
                        )
                    }
                    IconButton(onClick = { if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, "Undo", tint = Color.White)
                    }
                    IconButton(onClick = { showTextDialog = true }) {
                        Icon(Icons.Rounded.TextFields, "Add text", tint = Color.White)
                    }
                }
            }

            SegmentedPillBar(
                options = listOf("Filters", "Adjust", "Crop", "Markup"),
                selectedIndex = tab,
                onSelect = { tab = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            )

            // Bottom Thumb Action Bar: Back · Compare · Save
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThumbIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, size = 44.dp)
                ThumbIconButton(Icons.Rounded.Compare, "Compare", { showOriginal = !showOriginal }, active = showOriginal, size = 44.dp)
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { if (!saving) showSaveSheet = true },
                    shape = CircleShape,
                    modifier = Modifier.height(44.dp)
                ) {
                    if (saving) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else {
                        Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            }
        }
    }

    if (showSaveSheet) {
        fun performSave(mode: ExportSaveMode) {
            if (saving) return
            showSaveSheet = false
            saving = true
            scope.launch {
                val full = ImageUtils.decodeSampledBitmap(context, uri, 3200)
                val rendered = full?.let {
                    val r = withContext(Dispatchers.Default) { PhotoEditorEngine.renderEditedBitmap(it, adjustments, strokes, annotations) }
                    if (it !== r) it.recycle()
                    r
                }
                if (rendered == null) {
                    saving = false
                    Toast.makeText(context, "Save failed", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                if (mode == ExportSaveMode.OVERWRITE_ORIGINAL) {
                    val res = MediaSaver.overwriteOriginalBitmap(context, uri, rendered)
                    rendered.recycle()
                    saving = false
                    when (res) {
                        OverwriteResult.SUCCESS -> {
                            Toast.makeText(context, "Original photo replaced", Toast.LENGTH_SHORT).show()
                            onExported(uri)
                        }
                        OverwriteResult.NEEDS_WRITE_PERMISSION -> {
                            Toast.makeText(context, "Grant write access and try again", Toast.LENGTH_SHORT).show()
                        }
                        OverwriteResult.FAILED -> {
                            Toast.makeText(context, "Could not overwrite original", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    val saved = MediaSaver.saveBitmapNearOriginal(context, rendered, uri, quality = 96)
                    rendered.recycle()
                    saving = false
                    if (saved != null) {
                        Toast.makeText(context, "Saved copy to ${sourceLoc.folderLabel}", Toast.LENGTH_SHORT).show()
                        onExported(saved)
                    } else {
                        Toast.makeText(context, "Save failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showSaveSheet = false },
            containerColor = Color(0xFF141414),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Save Edited Photo", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text("Original folder: ${sourceLoc.folderLabel}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFA3A3A3))
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                Button(
                    onClick = { performSave(ExportSaveMode.COPY_NEAR_ORIGINAL) },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Save as Copy (Next to Original)", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (sourceLoc.canDirectOverwrite || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) {
                            performSave(ExportSaveMode.OVERWRITE_ORIGINAL)
                        } else {
                            onRequestWritePermission(uri) { performSave(ExportSaveMode.OVERWRITE_ORIGINAL) }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Overwrite Original", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                Text(
                    "Overwrite replaces ${sourceLoc.displayName} permanently.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF8C8C8C)
                )
            }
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
}

@Composable
private fun AdjustSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(34.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.width(74.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text("${(value * 100).toInt()}", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(34.dp))
    }
}
