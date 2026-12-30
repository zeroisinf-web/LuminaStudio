package com.lumina.media.ui.settings

import android.os.Build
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lumina.media.core.theme.CyanAccent
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.PermissionHelper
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Back") }
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Appearance", style = MaterialTheme.typography.titleSmall, color = CyanAccent)
                SettingToggle("OLED Dark Theme", "True obsidian contrast for battery & speed", prefs.darkTheme, onToggleDark)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingToggle("Material You Accents", "Adapt controls to wallpaper colors", prefs.dynamicColors, onToggleDynamic)
                }
            }
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Explorer & Studio", style = MaterialTheme.typography.titleSmall, color = CyanAccent)
                SettingToggle("Show Hidden Files", "Display dotfiles inside Explorer", prefs.showHiddenFiles, onToggleHidden)
                SettingToggle("Max Quality Export", "Export collages & edits up to 2K/4K", prefs.highQualityExport, onToggleHighQuality)
                if (!PermissionHelper.hasAllFilesAccess()) {
                    Button(
                        onClick = { PermissionHelper.openAllFilesSettings(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grant All Files Access")
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        GlassCard(cornerRadius = 20.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Lumina Studio v1.0", style = MaterialTheme.typography.titleSmall)
                Text(
                    "100% offline, zero ads, zero telemetry. Powered by Jetpack Compose, Media3 Transformer, STFT Wiener Denoise, 2-Pass Video Stabilization & Auto Perfect-Fit DP Collage Packing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
