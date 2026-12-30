package com.lumina.media.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/** Provides the active GPU backdrop-blur HazeState from the screen root to floating Liquid Glass surfaces. */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * REAL ColorOS 17 / iOS 26 Liquid Glass modifier:
 *  - Live GPU `RenderEffect` backdrop blur of whatever scrolls behind it (via Haze 1.1.1 on Android 12+)
 *  - Frosted micro-grain (`noiseFactor = 0.055f`)
 *  - Translucent tint + curved top specular reflection + diagonal Fresnel rim stroke
 *  - Graceful high-craft translucent frosted fallback on Android 8–11
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    hazeState: HazeState? = LocalHazeState.current,
    blurRadius: Dp = 26.dp,
    tintColor: Color? = null,
    isDark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.45f,
    useBackdropBlur: Boolean = true
): Modifier {
    val resolvedTint = tintColor ?: if (isDark) {
        Color(0xFF141414).copy(alpha = 0.46f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.62f)
    }
    val fallbackTint = if (isDark) {
        Color(0xFF181818).copy(alpha = 0.84f)
    } else {
        Color(0xFFF7F7F7).copy(alpha = 0.88f)
    }
    val rimBrush = Brush.linearGradient(
        colors = if (isDark) listOf(
            Color.White.copy(alpha = 0.50f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.28f)
        ) else listOf(
            Color.White,
            Color.Black.copy(alpha = 0.12f),
            Color.Black.copy(alpha = 0.06f),
            Color.White.copy(alpha = 0.85f)
        )
    )
    val sheenBrush = Brush.verticalGradient(
        colors = if (isDark) listOf(
            Color.White.copy(alpha = 0.16f),
            Color.White.copy(alpha = 0.02f),
            Color.Black.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.06f)
        ) else listOf(
            Color.White.copy(alpha = 0.55f),
            Color.White.copy(alpha = 0.08f),
            Color.Black.copy(alpha = 0.03f),
            Color.White.copy(alpha = 0.30f)
        )
    )
    val baseMod = this.clip(shape)
    val blurMod = if (useBackdropBlur && hazeState != null) {
        baseMod.hazeChild(
            state = hazeState,
            shape = shape,
            style = HazeStyle(
                backgroundColor = if (isDark) Color(0xFF0A0A0A) else Color(0xFFF4F4F4),
                tint = HazeTint(resolvedTint),
                blurRadius = blurRadius,
                noiseFactor = 0.055f,
                fallbackTint = HazeTint(fallbackTint)
            )
        )
    } else {
        baseMod.background(if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.82f))
    }
    return blurMod
        .background(sheenBrush)
        .border(1.dp, rimBrush, shape)
        .drawWithContent {
            drawContent()
            // Subtle inner top caustic highlight catching overhead light like curved glass
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (isDark) 0.42f else 0.90f),
                        Color.Transparent
                    )
                ),
                start = Offset(size.width * 0.12f, 1.2f),
                end = Offset(size.width * 0.88f, 1.2f),
                strokeWidth = 1.6f
            )
        }
}

/**
 * Monochrome Liquid Glass Card (safe both over real Haze backdrops AND inside scrolling lists).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    blurBackdrop: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    val isDark = containerColor.luminance() < 0.45f
    val autoContentColor = if (isDark) Color.White else Color.Black

    Box(
        modifier = modifier
            .liquidGlass(
                shape = shape,
                tintColor = if (blurBackdrop) containerColor.copy(alpha = if (isDark) 0.52f else 0.68f) else null,
                isDark = isDark,
                useBackdropBlur = blurBackdrop
            )
            .then(clickMod)
    ) {
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides autoContentColor
        ) {
            content()
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

/** Razor-clean monochrome Liquid Glass segmented pill bar with optional real GPU backdrop blur. */
@Composable
fun SegmentedPillBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    blurBackdrop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = CircleShape
    Row(
        modifier = modifier
            .liquidGlass(shape = shape, useBackdropBlur = blurBackdrop)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else Color.Transparent
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(idx)
                    }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/** Monochrome Liquid Glass chip pill — frosted sheen idle, crisp inverted solid when active. */
@Composable
fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    blurBackdrop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val chipMod = if (selected) {
        modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .border(0.9.dp, MaterialTheme.colorScheme.primary, CircleShape)
    } else {
        modifier.liquidGlass(shape = CircleShape, useBackdropBlur = blurBackdrop, blurRadius = 20.dp)
    }
    Row(
        modifier = chipMod
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1
        )
    }
}

/** One-hand Liquid Glass circular icon pill button. */
@Composable
fun ThumbIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    size: Dp = 44.dp,
    blurBackdrop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
    val btnMod = if (active) {
        modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
    } else {
        modifier
            .size(size)
            .liquidGlass(shape = CircleShape, useBackdropBlur = blurBackdrop, blurRadius = 20.dp)
    }
    Box(
        modifier = btnMod.clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = fg, modifier = Modifier.size(20.dp))
    }
}

/** Crisp monochrome animated storage ring. */
@Composable
fun SegmentedStorageRing(
    usedFraction: Float,
    segments: List<Pair<Float, Color>>,
    centerPrimary: String,
    centerSecondary: String,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 10.dp
) {
    val animatedUsed by animateFloatAsState(
        targetValue = usedFraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 120f),
        label = "storageRing"
    )
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 2f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )

            var startAngle = -90f
            val totalSweep = animatedUsed * 360f
            val rawTotal = segments.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.0001f)
            segments.forEach { (fraction, color) ->
                if (fraction > 0.001f) {
                    val sweep = (fraction / rawTotal) * totalSweep
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2.5f).coerceAtLeast(1.5f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerPrimary,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = centerSecondary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 9.5.sp
            )
        }
    }
}

/** Crisp monochrome Studio action tile. */
@Composable
fun StudioActionTile(
    icon: ImageVector,
    label: String,
    accent: Color = MaterialTheme.colorScheme.onBackground,
    badge: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (badge != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Monochrome inverted icon circle badge. */
@Composable
fun GradientIconBadge(
    icon: ImageVector,
    colors: List<Color> = emptyList(),
    size: Dp = 54.dp,
    iconSize: Dp = 26.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(0.8.dp, MaterialTheme.colorScheme.outline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAction,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(actionLabel)
            }
        }
    }
}
