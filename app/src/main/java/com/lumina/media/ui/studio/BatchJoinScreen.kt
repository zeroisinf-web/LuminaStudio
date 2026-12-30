package com.lumina.media.ui.studio

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumina.media.core.ui.EmptyStateView
import com.lumina.media.core.ui.GlassCard
import com.lumina.media.core.ui.ThumbIconButton
import com.lumina.media.core.util.Formatters
import com.lumina.media.core.util.MediaSaver
import com.lumina.media.data.export.ExportJobManager
import com.lumina.media.engine.dsp.AudioToolsEngine
import com.lumina.media.engine.video.VideoToolsEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun BatchJoinScreen(
    isVideo: Boolean,
    exportJobs: ExportJobManager,
    appScope: CoroutineScope,
    initialUris: List<Uri> = emptyList(),
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var uris by remember(initialUris) { mutableStateOf(initialUris) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(15)) { picked ->
        if (picked.isNotEmpty()) uris = (uris + picked).distinct()
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { picked ->
        if (picked.isNotEmpty()) uris = (uris + picked).distinct()
    }

    androidx.activity.compose.BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(if (isVideo) "Join Videos" else "Join Audio", style = MaterialTheme.typography.displaySmall)
            Text("${uris.size} clips queued", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (uris.isEmpty()) {
            EmptyStateView(
                icon = Icons.AutoMirrored.Rounded.MergeType,
                title = "Select 2+ ${if (isVideo) "Videos" else "Tracks"}",
                subtitle = "Order your clips seamlessly and merge into one file.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(uris) { idx, uri ->
                    GlassCard(cornerRadius = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("#${idx + 1}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(32.dp))
                            Text(uri.lastPathSegment ?: "Clip", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            IconButton(enabled = idx > 0, onClick = {
                                val m = uris.toMutableList(); val it = m.removeAt(idx); m.add(idx - 1, it); uris = m
                            }) { Icon(Icons.Rounded.ArrowUpward, "Up", modifier = Modifier.size(18.dp)) }
                            IconButton(enabled = idx < uris.lastIndex, onClick = {
                                val m = uris.toMutableList(); val it = m.removeAt(idx); m.add(idx + 1, it); uris = m
                            }) { Icon(Icons.Rounded.ArrowDownward, "Down", modifier = Modifier.size(18.dp)) }
                            IconButton(onClick = { uris = uris.filterIndexed { i, _ -> i != idx } }) {
                                Icon(Icons.Rounded.DeleteOutline, "Remove", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // One-hand bottom dock: Back · Add · Merge
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ThumbIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, size = 46.dp)
            ThumbIconButton(Icons.Rounded.Add, "Add Files", {
                if (isVideo) videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                else audioPicker.launch(arrayOf("audio/*"))
            }, size = 46.dp)
            Spacer(Modifier.weight(1f))
            Button(
                enabled = uris.size >= 2,
                shape = CircleShape,
                modifier = Modifier.height(46.dp),
                onClick = {
                    val jobId = exportJobs.startJob(if (isVideo) "Joining ${uris.size} videos" else "Joining ${uris.size} tracks", "Starting…")
                    Toast.makeText(context, "Merging in background…", Toast.LENGTH_SHORT).show()
                    val snapshot = uris.toList()
                    onBack()
                    appScope.launch(Dispatchers.IO) {
                        val ext = if (isVideo) "mp4" else "m4a"
                        val mime = if (isVideo) "video/mp4" else "audio/mp4"
                        val out = File(context.cacheDir, "YouExplore_Joined_${Formatters.fileStamp()}.$ext")
                        val res = if (isVideo) VideoToolsEngine.joinVideos(context, snapshot, out) { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                        else AudioToolsEngine.joinAudioFiles(context, snapshot, out) { p, msg -> exportJobs.updateProgress(jobId, p, msg) }
                        res.onSuccess { file ->
                            val saved = MediaSaver.saveFileToMediaStore(context, file, file.name, mime, "YouExplore")
                            file.delete()
                            exportJobs.completeJob(jobId, outputUri = saved, subtitle = "Merged file saved")
                        }.onFailure { err -> exportJobs.failJob(jobId, err.message ?: "Join failed") }
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.MergeType, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Merge (${uris.size})")
            }
        }
    }
}
