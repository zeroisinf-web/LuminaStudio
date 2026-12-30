package com.lumina.media.ui.studio

import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.lumina.media.core.theme.CyanAccent
import com.lumina.media.core.theme.EmeraldAccent
import com.lumina.media.core.theme.IndigoPrimary
import com.lumina.media.core.theme.RoseAccent
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.ImageUtils
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.engine.collage.AspectPreset
import com.lumina.media.engine.collage.AutoCollageEngine
import com.lumina.media.engine.collage.CollageMode
import com.lumina.media.engine.collage.CollagePhotoTransform
import com.lumina.media.engine.collage.CollageRenderConfig
import com.lumina.media.engine.collage.CollageTextLayer
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun CollageEditorScreen(
    initialUris: List<Uri>,
    initialMode: CollageMode = CollageMode.AUTO_PERFECT_FIT,
    onBack: () -> Unit,
    onExported: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var uris by remember { mutableStateOf(initialUris) }
    var ratios by remember { mutableStateOf<List<Float>>(initialUris.map { 1f }) }
    var mode by remember { mutableStateOf(initialMode) }
    var aspectPreset by remember { mutableStateOf(AspectPreset.AUTO) }
    var variant by remember { mutableIntStateOf(0) }
    var layout by remember { mutableStateOf(AutoCollageEngine.solve(ratios, mode, aspectPreset.ratio, variant)) }

    var spacingDp by remember { mutableFloatStateOf(5f) }
    var paddingDp by remember { mutableFloatStateOf(6f) }
    var radiusDp by remember { mutableFloatStateOf(12f) }
    var bgColor by remember { mutableStateOf(0xFF0C0C10.toInt()) }
    var gradientPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var useBlurBg by remember { mutableStateOf(false) }
    var extractedPalette by remember { mutableStateOf<List<Int>>(emptyList()) }

    var transforms by remember { mutableStateOf<Map<Int, CollagePhotoTransform>>(emptyMap()) }
    var textLayers by remember { mutableStateOf<List<CollageTextLayer>>(emptyList()) }
    var selectedCellIdx by remember { mutableStateOf<Int?>(null) }
    var swapMode by remember { mutableStateOf(false) }
    var bottomTab by remember { mutableIntStateOf(0) } // 0 Layout, 1 Frame, 2 BG, 3 Text
    var showTextDialog by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    val addPhotosLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { picked ->
        if (picked.isNotEmpty()) {
            uris = (uris + picked).distinct().take(20)
        }
    }

    // Read real photo aspect ratios & adaptive palette off main thread
    LaunchedEffect(uris) {
        if (uris.isEmpty()) return@LaunchedEffect
        val loaded = uris.map { ImageUtils.readAspectRatio(context, it) }
        ratios = loaded
        layout = AutoCollageEngine.solve(loaded, mode, aspectPreset.ratio, variant)
        ImageUtils.decodeSampledBitmap(context, uris.first(), 160)?.let { bmp ->
            extractedPalette = ImageUtils.extractDominantPalette(bmp)
            bmp.recycle()
        }
    }

    // Re-solve instantly when mode / aspect / variant changes
    LaunchedEffect(mode, aspectPreset, variant) {
        layout = AutoCollageEngine.solve(ratios, mode, aspectPreset.ratio, variant)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF08080B))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White)
                }
                Column {
                    Text(
                        "Auto Collage",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    // Live Perfect-Fit Score indicator!
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = EmeraldAccent, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${layout.fitScorePercent}% Perfect Fit · ${layout.modeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldAccent
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { addPhotosLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, "Add", tint = Color.White)
                }
                Button(
                    onClick = {
                        if (exporting || uris.isEmpty()) return@Button
                        exporting = true
                        scope.launch {
                            val pxScale = 2048f / 360f
                            val cfg = CollageRenderConfig(
                                widthPx = 2048,
                                spacingPx = spacingDp * pxScale,
                                outerPaddingPx = paddingDp * pxScale,
                                cornerRadiusPx = radiusDp * pxScale,
                                backgroundColor = bgColor,
                                gradientColors = gradientPair,
                                useBlurredFirstPhoto = useBlurBg,
                                transforms = transforms,
                                textLayers = textLayers
                            )
                            val bmp = AutoCollageEngine.renderToBitmap(context, uris, layout, cfg)
                            if (bmp != null) {
                                val saved = MediaSaver.saveBitmapToGallery(
                                    context,
                                    bmp,
                                    "LuminaCollage_${Formatters.fileStamp()}",
                                    subFolder = "Lumina",
                                    format = Bitmap.CompressFormat.JPEG,
                                    quality = 95
                                )
                                bmp.recycle()
                                exporting = false
                                if (saved != null) {
                                    Toast.makeText(context, "Saved 2K collage to Pictures/Lumina!", Toast.LENGTH_SHORT).show()
                                    onExported(saved)
                                } else {
                                    Toast.makeText(context, "Save failed", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                exporting = false
                                Toast.makeText(context, "Could not render collage", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = CircleShape
                ) {
                    if (exporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save 2K")
                    }
                }
            }
        }

        // Main Interactive Canvas Preview
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (uris.isEmpty()) {
                Button(
                    onClick = { addPhotosLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = CircleShape
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pick Photos (2–20)")
                }
            } else {
                val canvasR = layout.canvasAspectRatio.coerceIn(0.35f, 2.8f)
                val bgBrush = when {
                    gradientPair != null -> Brush.linearGradient(
                        listOf(Color(gradientPair!!.first), Color(gradientPair!!.second))
                    )
                    else -> Brush.linearGradient(listOf(Color(bgColor), Color(bgColor)))
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .aspectRatio(canvasR)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgBrush)
                        .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                ) {
                    val totalW = with(density) { maxWidth.toPx() }
                    val totalH = with(density) { maxHeight.toPx() }
                    val padPx = with(density) { paddingDp.dp.toPx() }
                    val halfGapPx = with(density) { (spacingDp / 2f).dp.toPx() }
                    val innerW = (totalW - padPx * 2f).coerceAtLeast(1f)
                    val innerH = (totalH - padPx * 2f).coerceAtLeast(1f)

                    if (useBlurBg && uris.isNotEmpty()) {
                        AsyncImage(
                            model = uris.first(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = 0.32f; scaleX = 1.15f; scaleY = 1.15f }
                        )
                    }

                    layout.cells.sortedBy { it.zIndex }.forEachIndexed { renderIdx, cell ->
                        val actualIdx = layout.cells.indexOf(cell)
                        val uri = uris.getOrNull(cell.photoIndex) ?: return@forEachIndexed
                        val tx = transforms[cell.photoIndex] ?: CollagePhotoTransform()
                        val isSel = selectedCellIdx == actualIdx

                        val leftPx = padPx + cell.left * innerW + if (cell.left > 0.001f) halfGapPx else 0f
                        val topPx = padPx + cell.top * innerH + if (cell.top > 0.001f) halfGapPx else 0f
                        val rightPx = padPx + cell.right * innerW - if (cell.right < 0.999f) halfGapPx else 0f
                        val bottomPx = padPx + cell.bottom * innerH - if (cell.bottom < 0.999f) halfGapPx else 0f
                        val wDp = with(density) { (rightPx - leftPx).coerceAtLeast(1f).toDp() }
                        val hDp = with(density) { (bottomPx - topPx).coerceAtLeast(1f).toDp() }

                        Box(
                            modifier = Modifier
                                .zIndex(cell.zIndex.toFloat() + if (isSel) 50f else 0f)
                                .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                                .size(wDp, hDp)
                                .graphicsLayer { rotationZ = cell.rotationDeg }
                                .clip(RoundedCornerShape(radiusDp.dp))
                                .background(Color(0xFF1A1A22))
                                .then(
                                    if (isSel) Modifier.border(
                                        2.5.dp,
                                        if (swapMode) RoseAccent else CyanAccent,
                                        RoundedCornerShape(radiusDp.dp)
                                    ) else Modifier
                                )
                                .clickable {
                                    if (swapMode && selectedCellIdx != null && selectedCellIdx != actualIdx) {
                                        layout = AutoCollageEngine.swapPhotos(layout, selectedCellIdx!!, actualIdx)
                                        swapMode = false
                                        selectedCellIdx = actualIdx
                                    } else {
                                        selectedCellIdx = if (isSel) null else actualIdx
                                        swapMode = false
                                    }
                                }
                                .pointerInput(isSel, cell.photoIndex) {
                                    if (isSel) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val cur = transforms[cell.photoIndex] ?: CollagePhotoTransform()
                                            transforms = transforms + (cell.photoIndex to cur.copy(
                                                zoom = (cur.zoom * zoom).coerceIn(0.75f, 4f),
                                                panX = (cur.panX + pan.x / 200f).coerceIn(-1f, 1f),
                                                panY = (cur.panY + pan.y / 200f).coerceIn(-1f, 1f)
                                            ))
                                        }
                                    }
                                }
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(uri).size(900).build(),
                                contentDescription = null,
                                contentScale = if (tx.fitInside) ContentScale.Fit else ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = tx.zoom * (if (tx.flipH) -1f else 1f)
                                        scaleY = tx.zoom
                                        rotationZ = tx.rotateQuarter * 90f
                                        translationX = tx.panX * 90f
                                        translationY = tx.panY * 90f
                                    }
                            )
                        }
                    }

                    // Text overlays preview
                    textLayers.forEach { layer ->
                        Text(
                            text = layer.text,
                            color = Color(layer.colorInt),
                            fontSize = layer.sizeSp.sp * 0.72f,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset { IntOffset(((layer.xNorm - 0.5f) * totalW).roundToInt(), (layer.yNorm * totalH).roundToInt()) }
                        )
                    }
                }
            }
        }

        // Selected Photo Inline Quick Actions
        val selCell = selectedCellIdx?.let { layout.cells.getOrNull(it) }
        if (selCell != null) {
            val idx = selCell.photoIndex
            val cur = transforms[idx] ?: CollagePhotoTransform()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { swapMode = !swapMode }) {
                    Icon(Icons.Rounded.SwapHoriz, "Swap", tint = if (swapMode) RoseAccent else CyanAccent)
                }
                IconButton(onClick = {
                    transforms = transforms + (idx to cur.copy(fitInside = !cur.fitInside))
                }) {
                    Icon(Icons.Rounded.FitScreen, "Fit/Fill", tint = if (cur.fitInside) EmeraldAccent else Color.White)
                }
                IconButton(onClick = {
                    transforms = transforms + (idx to cur.copy(rotateQuarter = (cur.rotateQuarter + 1) % 4))
                }) {
                    Icon(Icons.Rounded.RotateRight, "Rotate", tint = Color.White)
                }
                IconButton(onClick = {
                    transforms = transforms + (idx to cur.copy(flipH = !cur.flipH))
                }) {
                    Icon(Icons.Rounded.Flip, "Flip", tint = Color.White)
                }
                if (uris.size > 2) {
                    IconButton(onClick = {
                        uris = uris.filterIndexed { i, _ -> i != idx }
                        selectedCellIdx = null
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, "Remove", tint = RoseAccent)
                    }
                }
            }
        }

        // Bottom Studio Controls Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(top = 10.dp, bottom = 14.dp)
        ) {
            when (bottomTab) {
                0 -> {
                    // Layout modes + Shuffle + Aspect ratios
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = EmeraldAccent.copy(alpha = 0.2f),
                            shape = CircleShape,
                            modifier = Modifier.clickable { variant++ }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, tint = EmeraldAccent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Shuffle", style = MaterialTheme.typography.labelLarge, color = EmeraldAccent)
                            }
                        }
                        CollageMode.entries.forEach { m ->
                            FilterChipPill(
                                label = m.label,
                                selected = mode == m,
                                onClick = { mode = m; variant = 0 }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AspectPreset.entries.forEach { preset ->
                            FilterChipPill(
                                label = preset.label,
                                selected = aspectPreset == preset,
                                onClick = { aspectPreset = preset }
                            )
                        }
                    }
                }

                1 -> {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        SliderRow("Gap", spacingDp, 0f..24f) { spacingDp = it }
                        SliderRow("Border", paddingDp, 0f..32f) { paddingDp = it }
                        SliderRow("Corners", radiusDp, 0f..32f) { radiusDp = it }
                    }
                }

                2 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChipPill(
                            label = "Blur BG",
                            selected = useBlurBg,
                            leadingIcon = Icons.Rounded.BlurOn,
                            onClick = { useBlurBg = !useBlurBg }
                        )
                        val solids = (listOf(
                            0xFF0C0C10.toInt(),
                            0xFFFFFFFF.toInt(),
                            0xFF1E1E2E.toInt(),
                            0xFFF6F1EB.toInt()
                        ) + extractedPalette).distinct()
                        solids.forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(
                                        if (!useBlurBg && gradientPair == null && bgColor == c) 2.5.dp else 1.dp,
                                        if (!useBlurBg && gradientPair == null && bgColor == c) CyanAccent else Color.White.copy(alpha = 0.2f),
                                        CircleShape
                                    )
                                    .clickable { useBlurBg = false; gradientPair = null; bgColor = c }
                            )
                        }
                        val grads = listOf(
                            0xFF6C63FF.toInt() to 0xFF22D3EE.toInt(),
                            0xFFFF5C8A.toInt() to 0xFFF59E0B.toInt(),
                            0xFF0F172A.toInt() to 0xFF334155.toInt(),
                            0xFF10B981.toInt() to 0xFF06B6D4.toInt()
                        )
                        grads.forEach { pair ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Color(pair.first), Color(pair.second))))
                                    .border(
                                        if (gradientPair == pair) 2.5.dp else 0.dp,
                                        CyanAccent,
                                        CircleShape
                                    )
                                    .clickable { useBlurBg = false; gradientPair = pair }
                            )
                        }
                    }
                }

                3 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(onClick = { showTextDialog = true }, shape = CircleShape) {
                            Icon(Icons.Rounded.TextFields, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Caption")
                        }
                        if (textLayers.isNotEmpty()) {
                            TextButton(onClick = { textLayers = textLayers.dropLast(1) }) {
                                Text("Remove Last", color = RoseAccent)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            SegmentedPillBar(
                options = listOf("Layout", "Frame", "BG", "Text"),
                selectedIndex = bottomTab,
                onSelect = { bottomTab = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
        }
    }

    if (showTextDialog) {
        var txt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Add Text Overlay") },
            text = { OutlinedTextField(value = txt, onValueChange = { txt = it }, placeholder = { Text("Weekend Memories") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (txt.isNotBlank()) {
                        textLayers = textLayers + CollageTextLayer(UUID.randomUUID().toString(), txt.trim(), yNorm = 0.85f, colorInt = AColor.WHITE)
                    }
                    showTextDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showTextDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(64.dp), color = Color.White)
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text("${value.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = CyanAccent, modifier = Modifier.width(28.dp))
    }
}
