package com.lumina.media.ui.studio

import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Flip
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.lumina.media.core.ui.FilterChipPill
import com.lumina.media.core.ui.SegmentedPillBar
import com.lumina.media.core.ui.ThumbIconButton
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.ImageUtils
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.engine.collage.AspectPreset
import com.lumina.media.engine.collage.AutoCollageEngine
import com.lumina.media.engine.collage.AutoCollageEngine.CollageBoundary
import com.lumina.media.engine.collage.CollageExportQuality
import com.lumina.media.engine.collage.CollageLayout
import com.lumina.media.engine.collage.CollageMode
import com.lumina.media.engine.collage.CollagePhotoTransform
import com.lumina.media.engine.collage.CollageRenderConfig
import com.lumina.media.engine.collage.CollageTextLayer
import kotlinx.coroutines.delay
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
    val haptic = LocalHapticFeedback.current

    var uris by remember { mutableStateOf(initialUris) }
    var photoDims by remember { mutableStateOf<List<Pair<Int, Int>>>(initialUris.map { 1080 to 1080 }) }
    var ratios by remember { mutableStateOf<List<Float>>(initialUris.map { 1f }) }
    var mode by remember { mutableStateOf(initialMode) }
    var aspectPreset by remember { mutableStateOf(AspectPreset.AUTO) }
    var exportQuality by remember { mutableStateOf(CollageExportQuality.ORIGINAL) }
    var exportPng by remember { mutableStateOf(false) }
    var variant by remember { mutableIntStateOf(0) }
    var layout by remember { mutableStateOf(AutoCollageEngine.solve(ratios, mode, aspectPreset.ratio, variant)) }
    var undoStack by remember { mutableStateOf<List<CollageLayout>>(emptyList()) }

    var spacingDp by remember { mutableFloatStateOf(4f) }
    var paddingDp by remember { mutableFloatStateOf(6f) }
    var radiusDp by remember { mutableFloatStateOf(10f) }
    var bgColor by remember { mutableStateOf(0xFF000000.toInt()) }
    var gradientPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var useBlurBg by remember { mutableStateOf(false) }
    var extractedPalette by remember { mutableStateOf<List<Int>>(emptyList()) }

    var transforms by remember { mutableStateOf<Map<Int, CollagePhotoTransform>>(emptyMap()) }
    var textLayers by remember { mutableStateOf<List<CollageTextLayer>>(emptyList()) }
    var selectedCellIdx by remember { mutableStateOf<Int?>(null) }
    var swapMode by remember { mutableStateOf(false) }
    var bottomTab by remember { mutableIntStateOf(0) }
    var showTextDialog by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var activeBoundaryId by remember { mutableStateOf<String?>(null) }
    var fitHintText by remember { mutableStateOf<String?>(null) }

    val currentLayout by rememberUpdatedState(layout)
    val currentRatios by rememberUpdatedState(ratios)
    val currentSelectedIdx by rememberUpdatedState(selectedCellIdx)
    val currentSwapMode by rememberUpdatedState(swapMode)
    val currentTransforms by rememberUpdatedState(transforms)
    val currentUndoStack by rememberUpdatedState(undoStack)

    LaunchedEffect(fitHintText) {
        if (fitHintText != null) {
            delay(1200L)
            fitHintText = null
        }
    }

    val addPhotosLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { picked -> if (picked.isNotEmpty()) uris = (uris + picked).distinct().take(20) }

    LaunchedEffect(uris) {
        if (uris.isEmpty()) return@LaunchedEffect
        val loadedDims = uris.map { ImageUtils.readDimensions(context, it) }
        photoDims = loadedDims
        val loadedRatios = loadedDims.map { (w, h) ->
            if (w > 0 && h > 0) (w.toFloat() / h.toFloat()).coerceIn(0.05f, 20f) else 1f
        }
        ratios = loadedRatios
        layout = AutoCollageEngine.solve(loadedRatios, mode, aspectPreset.ratio, variant)
        ImageUtils.decodeSampledBitmap(context, uris.first(), 160)?.let { bmp ->
            extractedPalette = ImageUtils.extractDominantPalette(bmp)
            bmp.recycle()
        }
    }

    LaunchedEffect(mode, aspectPreset, variant) {
        layout = AutoCollageEngine.solve(ratios, mode, aspectPreset.ratio, variant)
    }

    val targetDims = remember(photoDims, layout, mode, exportQuality) {
        AutoCollageEngine.computeCanvasDimensions(photoDims, layout, mode, exportQuality)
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
        val selCellForHeader = selectedCellIdx?.let { layout.cells.getOrNull(it) }
        val selTxForHeader = selCellForHeader?.let { transforms[it.photoIndex] ?: CollagePhotoTransform() }

        // Minimal read-only Fit Score + live true pixel dimensions readout
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    if (swapMode) "TAP ANOTHER PHOTO" else "AUTO COLLAGE",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (selTxForHeader != null) {
                        "${targetDims.first} × ${targetDims.second} px · ${if (selTxForHeader.fitInside) "FIT" else "FILL"} · Double-tap"
                    } else {
                        "${targetDims.first} × ${targetDims.second} px · Double-tap fit · Drag seams"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA3A3A3),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(color = Color.White.copy(alpha = 0.14f), shape = CircleShape) {
                Text(
                    "${layout.fitScorePercent}% FIT",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Main Interactive Canvas
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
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
                val isStitchV = mode == CollageMode.STITCH_VERTICAL
                val isStitchH = mode == CollageMode.STITCH_HORIZONTAL
                val canvasR = if (isStitchV || isStitchH) {
                    layout.canvasAspectRatio.coerceIn(0.02f, 50f)
                } else {
                    layout.canvasAspectRatio.coerceIn(0.35f, 2.8f)
                }
                val bgBrush = when {
                    gradientPair != null -> Brush.linearGradient(listOf(Color(gradientPair!!.first), Color(gradientPair!!.second)))
                    else -> Brush.linearGradient(listOf(Color(bgColor), Color(bgColor)))
                }
                val canvasMod = when {
                    isStitchV -> Modifier
                        .fillMaxWidth()
                        .aspectRatio(canvasR)
                    isStitchH -> Modifier
                        .height(260.dp)
                        .aspectRatio(canvasR)
                    else -> Modifier.aspectRatio(canvasR)
                }
                val scrollWrapperMod = when {
                    isStitchV -> Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    isStitchH -> Modifier.fillMaxSize().horizontalScroll(rememberScrollState())
                    else -> Modifier.fillMaxSize()
                }
                Box(modifier = scrollWrapperMod, contentAlignment = Alignment.Center) {
                BoxWithConstraints(
                    modifier = canvasMod
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgBrush)
                        .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                ) {
                    val totalW = with(density) { maxWidth.toPx() }
                    val totalH = with(density) { maxHeight.toPx() }
                    val padPx = with(density) { paddingDp.dp.toPx() }
                    val halfGapPx = with(density) { (spacingDp / 2f).dp.toPx() }
                    val innerW = (totalW - padPx * 2f).coerceAtLeast(1f)
                    val innerH = (totalH - padPx * 2f).coerceAtLeast(1f)

                    if (useBlurBg && uris.isNotEmpty()) {
                        AsyncImage(
                            model = uris.first(), contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.28f; scaleX = 1.15f; scaleY = 1.15f }
                        )
                    }

                    layout.cells.sortedBy { it.zIndex }.forEach { cell ->
                        val actualIdx = layout.cells.indexOf(cell)
                        val uri = uris.getOrNull(cell.photoIndex) ?: return@forEach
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
                                .background(Color(0xFF141414))
                                .then(
                                    if (isSel) Modifier.border(
                                        if (swapMode) 3.dp else 2.dp,
                                        Color.White,
                                        RoundedCornerShape(radiusDp.dp)
                                    ) else Modifier
                                )
                                .pointerInput(actualIdx, cell.photoIndex) {
                                    detectTapGestures(
                                        onTap = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val sel = currentSelectedIdx
                                            if (currentSwapMode && sel != null && sel != actualIdx) {
                                                undoStack = currentUndoStack + currentLayout
                                                layout = AutoCollageEngine.swapPhotos(currentLayout, sel, actualIdx)
                                                swapMode = false
                                                selectedCellIdx = actualIdx
                                            } else {
                                                selectedCellIdx = if (sel == actualIdx) null else actualIdx
                                                swapMode = false
                                            }
                                        },
                                        onDoubleTap = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val cur = currentTransforms[cell.photoIndex] ?: CollagePhotoTransform()
                                            val nextFit = !cur.fitInside
                                            transforms = currentTransforms + (
                                                cell.photoIndex to if (nextFit) {
                                                    cur.copy(fitInside = true, zoom = 1f, panX = 0f, panY = 0f)
                                                } else {
                                                    cur.copy(fitInside = false)
                                                }
                                            )
                                            selectedCellIdx = actualIdx
                                            swapMode = false
                                            fitHintText = if (nextFit) "FIT · FULL PHOTO" else "FILL · CROP"
                                        }
                                    )
                                }
                                .pointerInput(isSel, cell.photoIndex) {
                                    if (isSel) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val cur = currentTransforms[cell.photoIndex] ?: CollagePhotoTransform()
                                            transforms = currentTransforms + (cell.photoIndex to cur.copy(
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
                                modifier = Modifier.fillMaxSize().graphicsLayer {
                                    scaleX = tx.zoom * (if (tx.flipH) -1f else 1f)
                                    scaleY = tx.zoom
                                    rotationZ = tx.rotateQuarter * 90f
                                    translationX = tx.panX * 90f
                                    translationY = tx.panY * 90f
                                }
                            )
                        }
                    }

                    // Draggable internal seam handles for resizing neighboring collage photos live
                    val boundaries = remember(layout, swapMode) {
                        if (swapMode) emptyList() else AutoCollageEngine.findInternalBoundaries(layout)
                    }
                    boundaries.forEach { b ->
                        key(b.id) {
                            val latestBoundary by rememberUpdatedState(b)
                            val isActive = activeBoundaryId == b.id
                            if (b.isVertical) {
                                val seamX = padPx + b.position * innerW
                                val yStart = padPx + b.spanStart * innerH
                                val yEnd = padPx + b.spanEnd * innerH
                                val spanH = (yEnd - yStart).coerceAtLeast(1f)
                                val hitWidthDp = 28.dp
                                val hitWidthPx = with(density) { hitWidthDp.toPx() }
                                val spanHDp = with(density) { spanH.toDp() }
                                val pillH = (if (isActive) 44.dp else 28.dp).coerceAtMost((spanHDp * 0.72f).coerceAtLeast(14.dp))
                                Box(
                                    modifier = Modifier
                                        .zIndex(if (isActive) 130f else 110f)
                                        .offset { IntOffset((seamX - hitWidthPx / 2f).roundToInt(), yStart.roundToInt()) }
                                        .size(hitWidthDp, spanHDp)
                                        .pointerInput(b.id, innerW) {
                                            var startLayout: CollageLayout? = null
                                            var startBoundary: CollageBoundary? = null
                                            var totalDeltaNorm = 0f
                                            detectHorizontalDragGestures(
                                                onDragStart = {
                                                    startLayout = currentLayout
                                                    startBoundary = latestBoundary
                                                    totalDeltaNorm = 0f
                                                    activeBoundaryId = b.id
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDragEnd = {
                                                    val snap = startLayout
                                                    if (snap != null && snap != currentLayout) {
                                                        undoStack = currentUndoStack + snap
                                                    }
                                                    activeBoundaryId = null
                                                    startLayout = null
                                                    startBoundary = null
                                                },
                                                onDragCancel = {
                                                    activeBoundaryId = null
                                                    startLayout = null
                                                    startBoundary = null
                                                },
                                                onHorizontalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val snap = startLayout ?: return@detectHorizontalDragGestures
                                                    val sb = startBoundary ?: return@detectHorizontalDragGestures
                                                    totalDeltaNorm += dragAmount / innerW
                                                    layout = AutoCollageEngine.dragBoundary(snap, sb, totalDeltaNorm, currentRatios)
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isActive) {
                                        Box(modifier = Modifier.width(2.dp).height(spanHDp).background(Color.White.copy(alpha = 0.85f)))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(if (isActive) 6.dp else 4.dp)
                                            .height(pillH)
                                            .clip(CircleShape)
                                            .background(if (isActive) Color.White else Color.White.copy(alpha = 0.78f))
                                            .border(0.8.dp, Color.Black.copy(alpha = 0.7f), CircleShape)
                                    )
                                }
                            } else {
                                val seamY = padPx + b.position * innerH
                                val xStart = padPx + b.spanStart * innerW
                                val xEnd = padPx + b.spanEnd * innerW
                                val spanW = (xEnd - xStart).coerceAtLeast(1f)
                                val hitHeightDp = 28.dp
                                val hitHeightPx = with(density) { hitHeightDp.toPx() }
                                val spanWDp = with(density) { spanW.toDp() }
                                val pillW = (if (isActive) 44.dp else 28.dp).coerceAtMost((spanWDp * 0.72f).coerceAtLeast(14.dp))
                                Box(
                                    modifier = Modifier
                                        .zIndex(if (isActive) 130f else 110f)
                                        .offset { IntOffset(xStart.roundToInt(), (seamY - hitHeightPx / 2f).roundToInt()) }
                                        .size(spanWDp, hitHeightDp)
                                        .pointerInput(b.id, innerH) {
                                            var startLayout: CollageLayout? = null
                                            var startBoundary: CollageBoundary? = null
                                            var totalDeltaNorm = 0f
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    startLayout = currentLayout
                                                    startBoundary = latestBoundary
                                                    totalDeltaNorm = 0f
                                                    activeBoundaryId = b.id
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDragEnd = {
                                                    val snap = startLayout
                                                    if (snap != null && snap != currentLayout) {
                                                        undoStack = currentUndoStack + snap
                                                    }
                                                    activeBoundaryId = null
                                                    startLayout = null
                                                    startBoundary = null
                                                },
                                                onDragCancel = {
                                                    activeBoundaryId = null
                                                    startLayout = null
                                                    startBoundary = null
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val snap = startLayout ?: return@detectVerticalDragGestures
                                                    val sb = startBoundary ?: return@detectVerticalDragGestures
                                                    totalDeltaNorm += dragAmount / innerH
                                                    layout = AutoCollageEngine.dragBoundary(snap, sb, totalDeltaNorm, currentRatios)
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isActive) {
                                        Box(modifier = Modifier.width(spanWDp).height(2.dp).background(Color.White.copy(alpha = 0.85f)))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(pillW)
                                            .height(if (isActive) 6.dp else 4.dp)
                                            .clip(CircleShape)
                                            .background(if (isActive) Color.White else Color.White.copy(alpha = 0.78f))
                                            .border(0.8.dp, Color.Black.copy(alpha = 0.7f), CircleShape)
                                    )
                                }
                            }
                        }
                    }

                    textLayers.forEach { layer ->
                        Text(
                            text = layer.text,
                            color = Color(layer.colorInt),
                            fontSize = layer.sizeSp.sp * 0.72f,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .zIndex(140f)
                                .align(Alignment.TopCenter)
                                .offset { IntOffset(((layer.xNorm - 0.5f) * totalW).roundToInt(), (layer.yNorm * totalH).roundToInt()) }
                        )
                    }
                }
                }
            }

            // Transient Fit / Fill double-tap feedback badge
            androidx.compose.animation.AnimatedVisibility(
                visible = fitHintText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
            ) {
                Surface(
                    color = Color.White,
                    contentColor = Color.Black,
                    shape = CircleShape
                ) {
                    Text(
                        text = fitHintText.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Selected Photo Inline Actions (bottom thumb zone!)
        val selCell = selectedCellIdx?.let { layout.cells.getOrNull(it) }
        if (selCell != null) {
            val idx = selCell.photoIndex
            val cur = transforms[idx] ?: CollagePhotoTransform()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1A1A))
                    .border(0.8.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { swapMode = !swapMode }) {
                    Icon(Icons.Rounded.SwapHoriz, "Swap", tint = if (swapMode) Color.White else Color.Gray)
                }
                IconButton(onClick = {
                    val nextFit = !cur.fitInside
                    transforms = transforms + (
                        idx to if (nextFit) cur.copy(fitInside = true, zoom = 1f, panX = 0f, panY = 0f) else cur.copy(fitInside = false)
                    )
                    fitHintText = if (nextFit) "FIT · FULL PHOTO" else "FILL · CROP"
                }) {
                    Icon(Icons.Rounded.FitScreen, "Fit/Fill", tint = if (cur.fitInside) Color.White else Color.Gray)
                }
                IconButton(onClick = { transforms = transforms + (idx to cur.copy(rotateQuarter = (cur.rotateQuarter + 1) % 4)) }) {
                    Icon(Icons.AutoMirrored.Rounded.RotateRight, "Rotate", tint = Color.White)
                }
                IconButton(onClick = { transforms = transforms + (idx to cur.copy(flipH = !cur.flipH)) }) {
                    Icon(Icons.Rounded.Flip, "Flip", tint = Color.White)
                }
                if (uris.size > 2) {
                    IconButton(onClick = { uris = uris.filterIndexed { i, _ -> i != idx }; selectedCellIdx = null }) {
                        Icon(Icons.Rounded.DeleteOutline, "Remove", tint = Color(0xFFB3B3B3))
                    }
                }
            }
        }

        // One-hand Bottom Studio Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B0B0B))
                .border(0.8.dp, Color.White.copy(alpha = 0.1f))
                .padding(top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (bottomTab) {
                0 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChipPill("Shuffle", false, {
                            undoStack = undoStack + layout; variant++
                        }, Icons.Rounded.Shuffle)
                        CollageMode.entries.forEach { m ->
                            FilterChipPill(m.label, mode == m, { undoStack = undoStack + layout; mode = m; variant = 0 })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AspectPreset.entries.forEach { preset ->
                            FilterChipPill(preset.label, aspectPreset == preset, { aspectPreset = preset })
                        }
                    }
                }
                1 -> Column(modifier = Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CollageExportQuality.entries.forEach { q ->
                            FilterChipPill(q.label, exportQuality == q, { exportQuality = q })
                        }
                        FilterChipPill(if (exportPng) "PNG Lossless" else "JPG 98%", exportPng, { exportPng = !exportPng })
                    }
                    SliderRow("Gap", spacingDp, 0f..24f) { spacingDp = it }
                    SliderRow("Border", paddingDp, 0f..32f) { paddingDp = it }
                    SliderRow("Corners", radiusDp, 0f..32f) { radiusDp = it }
                }
                2 -> Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChipPill("Blur BG", useBlurBg, { useBlurBg = !useBlurBg }, Icons.Rounded.BlurOn)
                    val solids = (listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF1A1A1A.toInt(), 0xFF737373.toInt()) + extractedPalette).distinct()
                    solids.forEach { c ->
                        Box(
                            modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                                .border(if (!useBlurBg && gradientPair == null && bgColor == c) 2.5.dp else 1.dp, Color.White, CircleShape)
                                .clickable { useBlurBg = false; gradientPair = null; bgColor = c }
                        )
                    }
                }
                3 -> Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { showTextDialog = true }, shape = CircleShape) {
                        Icon(Icons.Rounded.TextFields, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Caption")
                    }
                    if (textLayers.isNotEmpty()) TextButton(onClick = { textLayers = textLayers.dropLast(1) }) { Text("Remove Last") }
                }
            }

            SegmentedPillBar(
                options = listOf("Layout", "Frame", "BG", "Text"),
                selectedIndex = bottomTab,
                onSelect = { bottomTab = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            )

            // Bottom Thumb Action Bar: Back · Add · Undo · Save Original / 4K / 2K
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThumbIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, size = 44.dp)
                ThumbIconButton(Icons.Rounded.AddPhotoAlternate, "Add", {
                    addPhotosLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, size = 44.dp)
                if (undoStack.isNotEmpty()) {
                    ThumbIconButton(Icons.AutoMirrored.Rounded.Undo, "Undo", {
                        layout = undoStack.last()
                        undoStack = undoStack.dropLast(1)
                    }, size = 44.dp)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (exporting || uris.isEmpty()) return@Button
                        exporting = true
                        scope.launch {
                            val cfg = CollageRenderConfig(
                                quality = exportQuality,
                                mode = mode,
                                spacingDp = spacingDp,
                                outerPaddingDp = paddingDp,
                                cornerRadiusDp = radiusDp,
                                backgroundColor = bgColor,
                                gradientColors = gradientPair,
                                useBlurredFirstPhoto = useBlurBg,
                                transforms = transforms,
                                textLayers = textLayers
                            )
                            val bmp = AutoCollageEngine.renderToBitmap(context, uris, layout, cfg)
                            if (bmp != null) {
                                val outDims = "${bmp.width}×${bmp.height}"
                                val fmt = if (exportPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                                val saved = MediaSaver.saveBitmapNearOriginal(
                                    context = context,
                                    bitmap = bmp,
                                    originalUri = uris.first(),
                                    format = fmt,
                                    quality = if (exportPng) 100 else 98,
                                    suffix = "_collage_${Formatters.fileStamp()}"
                                )
                                bmp.recycle(); exporting = false
                                if (saved != null) {
                                    val loc = MediaSaver.resolveSourceLocation(context, uris.first(), "image/jpeg")
                                    Toast.makeText(context, "Saved $outDims px to ${loc.folderLabel}", Toast.LENGTH_LONG).show()
                                    onExported(saved)
                                }
                            } else {
                                exporting = false
                                Toast.makeText(context, "Render failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.height(44.dp)
                ) {
                    if (exporting) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else {
                        Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save ${if (exportQuality == CollageExportQuality.ORIGINAL) "Orig" else exportQuality.label}")
                    }
                }
            }
        }
    }

    if (showTextDialog) {
        var txt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Add Caption") },
            text = { OutlinedTextField(value = txt, onValueChange = { txt = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (txt.isNotBlank()) textLayers = textLayers + CollageTextLayer(UUID.randomUUID().toString(), txt.trim(), yNorm = 0.85f, colorInt = AColor.WHITE)
                    showTextDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showTextDialog = false }) { Text("Cancel") } }
        )
    }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(34.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.width(60.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text("${value.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(26.dp))
    }
}
