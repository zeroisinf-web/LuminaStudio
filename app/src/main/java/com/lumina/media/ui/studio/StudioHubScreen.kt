package com.lumina.media.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumina.media.core.theme.AmberAccent
import com.lumina.media.core.theme.CyanAccent
import com.lumina.media.core.theme.EmeraldAccent
import com.lumina.media.core.theme.IndigoPrimary
import com.lumina.media.core.theme.PurpleAccent
import com.lumina.media.core.theme.RoseAccent
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.GradientIconBadge
import com.lumina.media.core.ui.StudioActionTile
import com.lumina.media.engine.collage.CollageMode

enum class StudioToolAction {
    VIDEO_TRIM,
    VIDEO_OMIT,
    VIDEO_STABILIZE,
    VIDEO_DENOISE,
    VIDEO_TO_AUDIO,
    VIDEO_MUTE,
    VIDEO_JOIN,
    VIDEO_SPLIT,
    VIDEO_SPEED,
    VIDEO_VOLUME,
    VIDEO_RESIZE,
    VIDEO_GIF,
    VIDEO_ROTATE,
    VIDEO_MIRROR,
    VIDEO_WATERMARK,
    VIDEO_FRAME,
    VIDEO_COLOR,
    AUDIO_CUT,
    AUDIO_OMIT,
    AUDIO_DENOISE,
    AUDIO_JOIN,
    AUDIO_SPLIT,
    AUDIO_VOLUME,
    AUDIO_SPEED,
    AUDIO_REVERSE,
    AUDIO_CONVERT
}

/**
 * Unified Studio Hub — merges InCollage's clean dark hero cards with Timbre's crisp Audio/Video
 * tool grids, zero ads, pure OLED minimalism.
 */
@Composable
fun StudioHubScreen(
    onLaunchCollage: (CollageMode) -> Unit,
    onLaunchPhotoEdit: () -> Unit,
    onToolSelected: (StudioToolAction) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column {
                Text("Studio", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Pro collage, photo, video & audio tools",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // InCollage-inspired Hero Dual Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HeroStudioCard(
                    title = "Auto Collage",
                    subtitle = "Perfect-fit zero crop",
                    icon = Icons.Rounded.AutoAwesomeMosaic,
                    colors = listOf(IndigoPrimary, PurpleAccent),
                    onClick = { onLaunchCollage(CollageMode.AUTO_PERFECT_FIT) },
                    modifier = Modifier.weight(1f)
                )
                HeroStudioCard(
                    title = "Photo Edit",
                    subtitle = "Filters, crop & draw",
                    icon = Icons.Rounded.AutoAwesome,
                    colors = listOf(RoseAccent, Color(0xFFEC4899)),
                    onClick = onLaunchPhotoEdit,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick collage mode strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                QuickCollagePill(Icons.Rounded.AutoAwesomeMosaic, "Perfect Fit") {
                    onLaunchCollage(CollageMode.AUTO_PERFECT_FIT)
                }
                QuickCollagePill(Icons.Rounded.Dashboard, "Magazine") {
                    onLaunchCollage(CollageMode.AUTO_EDITORIAL)
                }
                QuickCollagePill(Icons.Rounded.ViewStream, "Stitch") {
                    onLaunchCollage(CollageMode.STITCH_VERTICAL)
                }
                QuickCollagePill(Icons.Rounded.PhotoLibrary, "Freestyle") {
                    onLaunchCollage(CollageMode.FREESTYLE)
                }
            }
        }

        // Video Studio Grid (Timbre inspired, massively upgraded!)
        item {
            GlassCard(cornerRadius = 24.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Videocam, null, tint = CyanAccent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Video Studio", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.height(10.dp))
                    ToolGrid(
                        items = listOf(
                            ToolSpec(Icons.Rounded.ContentCut, "Trim", CyanAccent, null, StudioToolAction.VIDEO_TRIM),
                            ToolSpec(Icons.Rounded.RemoveCircleOutline, "Omit", RoseAccent, "MULTI", StudioToolAction.VIDEO_OMIT),
                            ToolSpec(Icons.Rounded.AutoFixHigh, "Stabilize", EmeraldAccent, "2-PASS", StudioToolAction.VIDEO_STABILIZE),
                            ToolSpec(Icons.Rounded.NoiseAware, "Denoise", IndigoPrimary, "STFT", StudioToolAction.VIDEO_DENOISE),
                            ToolSpec(Icons.Rounded.LibraryMusic, "To Audio", PurpleAccent, null, StudioToolAction.VIDEO_TO_AUDIO),
                            ToolSpec(Icons.Rounded.VolumeOff, "Mute", AmberAccent, null, StudioToolAction.VIDEO_MUTE),
                            ToolSpec(Icons.Rounded.MergeType, "Join", CyanAccent, null, StudioToolAction.VIDEO_JOIN),
                            ToolSpec(Icons.Rounded.CallSplit, "Split", IndigoPrimary, null, StudioToolAction.VIDEO_SPLIT),
                            ToolSpec(Icons.Rounded.Speed, "Speed", EmeraldAccent, null, StudioToolAction.VIDEO_SPEED),
                            ToolSpec(Icons.Rounded.VolumeUp, "Volume", PurpleAccent, null, StudioToolAction.VIDEO_VOLUME),
                            ToolSpec(Icons.Rounded.Crop, "Resize", AmberAccent, null, StudioToolAction.VIDEO_RESIZE),
                            ToolSpec(Icons.Rounded.GifBox, "Make GIF", RoseAccent, null, StudioToolAction.VIDEO_GIF),
                            ToolSpec(Icons.Rounded.RotateRight, "Rotate", CyanAccent, null, StudioToolAction.VIDEO_ROTATE),
                            ToolSpec(Icons.Rounded.Flip, "Mirror", IndigoPrimary, null, StudioToolAction.VIDEO_MIRROR),
                            ToolSpec(Icons.Rounded.TextFields, "Watermark", PurpleAccent, null, StudioToolAction.VIDEO_WATERMARK),
                            ToolSpec(Icons.Rounded.VideoFile, "Frame", EmeraldAccent, null, StudioToolAction.VIDEO_FRAME),
                            ToolSpec(Icons.Rounded.Palette, "Color", AmberAccent, null, StudioToolAction.VIDEO_COLOR)
                        ),
                        onClick = onToolSelected
                    )
                }
            }
        }

        // Audio Studio Grid
        item {
            GlassCard(cornerRadius = 24.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, null, tint = PurpleAccent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Audio Studio", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.height(10.dp))
                    ToolGrid(
                        items = listOf(
                            ToolSpec(Icons.Rounded.ContentCut, "Cut", PurpleAccent, null, StudioToolAction.AUDIO_CUT),
                            ToolSpec(Icons.Rounded.RemoveCircleOutline, "Omit", RoseAccent, "MULTI", StudioToolAction.AUDIO_OMIT),
                            ToolSpec(Icons.Rounded.NoiseAware, "Denoise", CyanAccent, "STFT", StudioToolAction.AUDIO_DENOISE),
                            ToolSpec(Icons.Rounded.MergeType, "Join", IndigoPrimary, null, StudioToolAction.AUDIO_JOIN),
                            ToolSpec(Icons.Rounded.CallSplit, "Split", EmeraldAccent, null, StudioToolAction.AUDIO_SPLIT),
                            ToolSpec(Icons.Rounded.VolumeUp, "Volume", AmberAccent, null, StudioToolAction.AUDIO_VOLUME),
                            ToolSpec(Icons.Rounded.Speed, "Speed", CyanAccent, null, StudioToolAction.AUDIO_SPEED),
                            ToolSpec(Icons.Rounded.Replay, "Reverse", RoseAccent, null, StudioToolAction.AUDIO_REVERSE),
                            ToolSpec(Icons.Rounded.SwapHoriz, "Convert", PurpleAccent, null, StudioToolAction.AUDIO_CONVERT)
                        ),
                        onClick = onToolSelected
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStudioCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.first().copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            )
            .border(0.75.dp, colors.first().copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 24.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GradientIconBadge(icon = icon, colors = colors, size = 60.dp, iconSize = 28.dp)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickCollagePill(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class ToolSpec(
    val icon: ImageVector,
    val label: String,
    val accent: Color,
    val badge: String?,
    val action: StudioToolAction
)

@Composable
private fun ToolGrid(items: List<ToolSpec>, onClick: (StudioToolAction) -> Unit) {
    val rows = items.chunked(4)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEach { spec ->
                    StudioActionTile(
                        icon = spec.icon,
                        label = spec.label,
                        accent = spec.accent,
                        badge = spec.badge,
                        onClick = { onClick(spec.action) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
