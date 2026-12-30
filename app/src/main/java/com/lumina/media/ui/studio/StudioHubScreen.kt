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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumina.media.core.ui.GlassCard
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
 * YouExplore Monochrome Studio Hub — Swiss B&W minimalism, zero ads, one-hand reach layout.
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
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                Text("Studio", style = MaterialTheme.typography.displaySmall)
                Text(
                    "Auto collage, multi-trim, denoise & stabilize",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Crisp B&W Hero Dual Cards (Auto Collage inverted white, Photo Edit obsidian outline!)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroStudioCard(
                    title = "Auto Collage",
                    subtitle = "Zero-crop perfect fit",
                    icon = Icons.Rounded.AutoAwesomeMosaic,
                    inverted = true,
                    onClick = { onLaunchCollage(CollageMode.AUTO_PERFECT_FIT) },
                    modifier = Modifier.weight(1f)
                )
                HeroStudioCard(
                    title = "Photo Edit",
                    subtitle = "Filters, crop & draw",
                    icon = Icons.Rounded.AutoAwesome,
                    inverted = false,
                    onClick = onLaunchPhotoEdit,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                QuickCollagePill(Icons.Rounded.AutoAwesomeMosaic, "Perfect Fit") { onLaunchCollage(CollageMode.AUTO_PERFECT_FIT) }
                QuickCollagePill(Icons.Rounded.Dashboard, "Magazine") { onLaunchCollage(CollageMode.AUTO_EDITORIAL) }
                QuickCollagePill(Icons.Rounded.ViewStream, "Stitch") { onLaunchCollage(CollageMode.STITCH_VERTICAL) }
                QuickCollagePill(Icons.Rounded.PhotoLibrary, "Freestyle") { onLaunchCollage(CollageMode.FREESTYLE) }
            }
        }

        // Video Studio Grid
        item {
            GlassCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Videocam, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("VIDEO", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.height(10.dp))
                    ToolGrid(
                        items = listOf(
                            ToolSpec(Icons.Rounded.ContentCut, "Multi-Trim", "PRO", StudioToolAction.VIDEO_TRIM),
                            ToolSpec(Icons.Rounded.RemoveCircleOutline, "Omit", "CUT", StudioToolAction.VIDEO_OMIT),
                            ToolSpec(Icons.Rounded.AutoFixHigh, "Stabilize", "2P", StudioToolAction.VIDEO_STABILIZE),
                            ToolSpec(Icons.Rounded.NoiseAware, "Denoise", "DSP", StudioToolAction.VIDEO_DENOISE),
                            ToolSpec(Icons.Rounded.LibraryMusic, "To Audio", null, StudioToolAction.VIDEO_TO_AUDIO),
                            ToolSpec(Icons.AutoMirrored.Rounded.VolumeOff, "Mute", null, StudioToolAction.VIDEO_MUTE),
                            ToolSpec(Icons.AutoMirrored.Rounded.MergeType, "Join", null, StudioToolAction.VIDEO_JOIN),
                            ToolSpec(Icons.AutoMirrored.Rounded.CallSplit, "Split", null, StudioToolAction.VIDEO_SPLIT),
                            ToolSpec(Icons.Rounded.Speed, "Speed", null, StudioToolAction.VIDEO_SPEED),
                            ToolSpec(Icons.AutoMirrored.Rounded.VolumeUp, "Volume", null, StudioToolAction.VIDEO_VOLUME),
                            ToolSpec(Icons.Rounded.Crop, "Resize", null, StudioToolAction.VIDEO_RESIZE),
                            ToolSpec(Icons.Rounded.GifBox, "GIF", null, StudioToolAction.VIDEO_GIF),
                            ToolSpec(Icons.AutoMirrored.Rounded.RotateRight, "Rotate", null, StudioToolAction.VIDEO_ROTATE),
                            ToolSpec(Icons.Rounded.Flip, "Mirror", null, StudioToolAction.VIDEO_MIRROR),
                            ToolSpec(Icons.Rounded.TextFields, "Watermark", null, StudioToolAction.VIDEO_WATERMARK),
                            ToolSpec(Icons.Rounded.VideoFile, "Frame", null, StudioToolAction.VIDEO_FRAME),
                            ToolSpec(Icons.Rounded.Palette, "Color", null, StudioToolAction.VIDEO_COLOR)
                        ),
                        onClick = onToolSelected
                    )
                }
            }
        }

        // Audio Studio Grid
        item {
            GlassCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AUDIO", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.height(10.dp))
                    ToolGrid(
                        items = listOf(
                            ToolSpec(Icons.Rounded.ContentCut, "Multi-Trim", "PRO", StudioToolAction.AUDIO_CUT),
                            ToolSpec(Icons.Rounded.RemoveCircleOutline, "Omit", "CUT", StudioToolAction.AUDIO_OMIT),
                            ToolSpec(Icons.Rounded.NoiseAware, "Denoise", "DSP", StudioToolAction.AUDIO_DENOISE),
                            ToolSpec(Icons.AutoMirrored.Rounded.MergeType, "Join", null, StudioToolAction.AUDIO_JOIN),
                            ToolSpec(Icons.AutoMirrored.Rounded.CallSplit, "Split", null, StudioToolAction.AUDIO_SPLIT),
                            ToolSpec(Icons.AutoMirrored.Rounded.VolumeUp, "Volume", null, StudioToolAction.AUDIO_VOLUME),
                            ToolSpec(Icons.Rounded.Speed, "Speed", null, StudioToolAction.AUDIO_SPEED),
                            ToolSpec(Icons.Rounded.Replay, "Reverse", null, StudioToolAction.AUDIO_REVERSE),
                            ToolSpec(Icons.Rounded.SwapHoriz, "Convert", null, StudioToolAction.AUDIO_CONVERT)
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
    inverted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (inverted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (inverted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
    val subFg = if (inverted) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
    val iconBg = if (inverted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
    val iconTint = if (inverted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(0.8.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 22.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(52.dp).clip(CircleShape).background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = fg)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subFg)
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
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class ToolSpec(
    val icon: ImageVector,
    val label: String,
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
                        badge = spec.badge,
                        onClick = { onClick(spec.action) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
