package com.lumina.media.data.export

import android.net.Uri
import com.lumina.media.data.model.ExportJob
import com.lumina.media.data.model.ExportStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

class ExportJobManager {

    private val _jobs = MutableStateFlow<List<ExportJob>>(emptyList())
    val jobs: StateFlow<List<ExportJob>> = _jobs.asStateFlow()

    fun startJob(title: String, subtitle: String = "", indeterminate: Boolean = false): String {
        val id = UUID.randomUUID().toString()
        val job = ExportJob(
            id = id,
            title = title,
            subtitle = subtitle,
            progress = 0f,
            isIndeterminate = indeterminate,
            status = ExportStatus.RUNNING
        )
        _jobs.update { listOf(job) + it.take(15) }
        return id
    }

    fun updateProgress(id: String, progress: Float, subtitle: String? = null) {
        _jobs.update { list ->
            list.map { job ->
                if (job.id == id) {
                    job.copy(
                        progress = progress.coerceIn(0f, 1f),
                        isIndeterminate = false,
                        subtitle = subtitle ?: job.subtitle
                    )
                } else job
            }
        }
    }

    fun completeJob(id: String, outputPath: String? = null, outputUri: Uri? = null, subtitle: String = "Saved to gallery") {
        _jobs.update { list ->
            list.map { job ->
                if (job.id == id) {
                    job.copy(
                        progress = 1f,
                        isIndeterminate = false,
                        status = ExportStatus.COMPLETED,
                        outputPath = outputPath,
                        outputUri = outputUri,
                        subtitle = subtitle
                    )
                } else job
            }
        }
    }

    fun failJob(id: String, error: String) {
        _jobs.update { list ->
            list.map { job ->
                if (job.id == id) {
                    job.copy(
                        isIndeterminate = false,
                        status = ExportStatus.FAILED,
                        errorMessage = error,
                        subtitle = error
                    )
                } else job
            }
        }
    }

    fun dismiss(id: String) {
        _jobs.update { list -> list.filterNot { it.id == id } }
    }
}
