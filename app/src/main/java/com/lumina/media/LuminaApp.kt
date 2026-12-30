package com.lumina.media

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import com.lumina.media.data.export.ExportJobManager
import com.lumina.media.data.player.AudioPlayerController
import com.lumina.media.data.repo.FileExplorerRepository
import com.lumina.media.data.repo.MediaRepository
import com.lumina.media.data.repo.PreferencesRepository
import com.lumina.media.data.repo.TrashRepository

class LuminaApp : Application(), SingletonImageLoader.Factory {

    lateinit var mediaRepository: MediaRepository
        private set
    lateinit var fileRepository: FileExplorerRepository
        private set
    lateinit var trashRepository: TrashRepository
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var audioPlayer: AudioPlayerController
        private set
    lateinit var exportJobs: ExportJobManager
        private set

    override fun onCreate() {
        super.onCreate()
        mediaRepository = MediaRepository(this)
        fileRepository = FileExplorerRepository()
        trashRepository = TrashRepository(this)
        preferencesRepository = PreferencesRepository(this)
        audioPlayer = AudioPlayerController(this)
        exportJobs = ExportJobManager()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.30)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_media_cache"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .crossfade(160)
            .build()
    }

    override fun onTerminate() {
        audioPlayer.release()
        super.onTerminate()
    }
}
