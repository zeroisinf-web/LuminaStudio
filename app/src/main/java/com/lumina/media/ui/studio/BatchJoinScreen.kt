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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MergeType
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumina.media.core.theme.CyanAccent
import com.lumina.media.core.theme.RoseAccent
import com.lumina.media.core.ui.EmptyStateView
import com.lumina.media.core.ui.GlassCard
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
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(15)
    ) { picked -> if (picked.isNotEmpty()) uris = (uris + picked).distinct() }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { picked -> if (picked.isNotEmpty()) uris = (uris + picked).distinct() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Back") }
                Text(if (isVideo) "Join Videos" else "Join Audio", style = MaterialTheme.typography.titleLarge)
            }
            Button(
                enabled = uris.size >= 2,
                shape = CircleShape,
                onClick = {
                    val jobId = exportJobs.startJob(
                        if (isVideo) "Joining ${uris.size} videos" else "Joining ${uris.size} tracks",
                        "Starting…"
                    )
                    Toast.makeText(context, "Merging in background…", Toast.LENGTH_SHORT).show()
                    val snapshot = uris.toList()
                    onBack()
                    appScope.launch(Dispatchers.IO) {
                        val ext = if (isVideo) "mp4" else "m4a"
                        val mime = if (isVideo) "video/mp4" else "audio/mp4"
                        val out = File(context.cacheDir, "LuminaJoined_${Formatters.fileStamp()}.$ext")
                        val res = if (isVideo) {
                            VideoToolsEngine.joinVideos(context, snapshot, out) { p, msg ->
                                exportJobs.updateProgress(jobId, p, msg)
                            }
                        } else {
                            AudioToolsEngine.joinAudioFiles(context, snapshot, out) { p, msg ->
                                exportJobs.updateProgress(jobId, p, msg)
                            }
                        }
                        res.onSuccess { file ->
                            val saved = MediaSaver.saveFileToMediaStore(context, file, file.name, mime, "Lumina")
                            file.delete()
                            exportJobs.completeJob(jobId, outputUri = saved, subtitle = "Merged file saved!")
                        }.onFailure { err ->
                            exportJobs.failJob(jobId, err.message ?: "Join failed")
                        }
                    }
                }
            ) {
                Icon(Icons.Rounded.MergeType, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Merge (${uris.size})")
            }
        }

        if (uris.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.MergeType,
                title = "Select 2+ ${if (isVideo) "Videos" else "Audio Files"}",
                subtitle = "Order your clips seamlessly and merge them into a single lossless-ready file.",
                actionLabel = "Add Files",
                onAction = {
                    if (isVideo) videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    else audioPicker.launch(arrayOf("audio/*"))
                },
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
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("#${idx + 1}", style = MaterialTheme.typography.titleSmall, color = CyanAccent, modifier = Modifier.width(32.dp))
                            Text(uri.lastPathSegment ?: "Clip", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            IconButton(enabled = idx > 0, onClick = {
                                val m = uris.toMutableList()
                                val item = m.removeAt(idx)
                                m.add(idx - 1, item)
                                uris = m
                            }) { Icon(Icons.Rounded.ArrowUpward, "Up", modifier = Modifier.size(18.dp)) }
                            IconButton(enabled = idx < uris.lastIndex, onClick = {
                                val m = uris.toMutableList()
                                val item = m.removeAt(idx)
                                m.add(idx + 1, item)
                                uris = m
                            }) { Icon(Icons.Rounded.ArrowDownward, "Down", modifier = Modifier.size(18.dp)) }
                            IconButton(onClick = { uris = uris.filterIndexed { i, _ -> i != idx } }) {
                                Icon(Icons.Rounded.DeleteOutline, "Remove", tint = RoseAccent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (isVideo) videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            else audioPicker.launch(arrayOf("audio/*"))
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add More Clips")
                    }
                }
            }
        }
    }
}
