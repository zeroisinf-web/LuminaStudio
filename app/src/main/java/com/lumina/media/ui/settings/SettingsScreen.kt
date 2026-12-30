package com.lumina.media.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.PermissionHelper
import com.lumina.media.core.ui.ThumbIconButton
import com.lumina.media.data.repo.UserPrefs

@Composable
fun SettingsScreen(
    prefs: UserPrefs,
    onToggleDark: (Boolean) -> Unit,
    onToggleDynamic: (Boolean) -> Unit,
    onToggleHidden: (Boolean) -> Unit,
    onToggleHighQuality: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    androidx.activity.compose.BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Text("Settings", style = MaterialTheme.typography.displaySmall)
            Text("YouExplore v2.0 · Monochrome Edition", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("THEME", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SettingToggle("Black OLED Mode", "Pure #000000 canvas · inverted white ink", prefs.darkTheme, onToggleDark)
            }
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("EXPLORER & STUDIO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SettingToggle("Show Hidden Files", "Display dotfiles inside local folders", prefs.showHiddenFiles, onToggleHidden)
                SettingToggle("Max Quality Export", "Export collages & edits at up to 2K/4K", prefs.highQualityExport, onToggleHighQuality)
                if (!PermissionHelper.hasAllFilesAccess()) {
                    Button(
                        onClick = { PermissionHelper.openAllFilesSettings(context) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Grant All Files Access") }
                }
            }
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("YouExplore v2.0", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "100% offline · zero ads · zero tracking. Built with Jetpack Compose, Media3 Transformer, STFT Wiener Denoise, 2-Pass Video Stabilization & Auto Perfect-Fit DP Collage Packing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.weight(1f))
        // One-hand bottom Back pill
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            ThumbIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, size = 48.dp)
        }
    }
}

@Composable
private fun SettingToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
