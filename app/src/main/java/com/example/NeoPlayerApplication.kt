package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.disk.DiskCache
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.Options
import com.example.data.RealWaveformExtractor
import com.example.util.HardwareProfile
import okio.Buffer
import java.io.File

/**
 * Custom Application configuring hardware-adaptive Coil artwork caching (RAM-scaled memory cache,
 * RGB_565 thumbnails on <=4GB RAM devices), embedded ID3v2/FLAC cover art fallback, and active
 * onTrimMemory() cache reclamation to protect background audio playback from OEM memory killers.
 */
class NeoPlayerApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        com.example.util.WalkmanCrashReporter.install(this)
        HardwareProfile.init(this)
        com.example.data.WalkmanHttpClient.init(this)
        com.example.audio.WalkmanSfxEngine.init(this)
    }

    override fun newImageLoader(): ImageLoader {
        HardwareProfile.init(this)
        val hw = HardwareProfile.current
        val diskBytes = if (hw.isLowRamDevice) 24L * 1024L * 1024L else 48L * 1024L * 1024L

        return ImageLoader.Builder(this)
            .okHttpClient { com.example.data.WalkmanHttpClient.client() }
            .components {
                add(EmbeddedAudioArtFetcher.Factory(this@NeoPlayerApplication))
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(hw.coilMemoryPercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "neo_artwork_cache"))
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .bitmapConfig(if (hw.preferRgb565Thumbnails) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
            .allowHardware(!hw.isLowRamDevice)
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                runCatching { Coil.imageLoader(this).memoryCache?.clear() }
                RealWaveformExtractor.trimMemoryCache()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                runCatching {
                    val cache = Coil.imageLoader(this).memoryCache ?: return@runCatching
                    if (cache.size > cache.maxSize / 2) {
                        cache.trimMemory(level)
                    }
                }
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { Coil.imageLoader(this).memoryCache?.clear() }
        RealWaveformExtractor.trimMemoryCache()
    }

    private class EmbeddedAudioArtFetcher(
        private val context: Context,
        private val audioUri: Uri,
        private val options: Options
    ) : Fetcher {
        override suspend fun fetch(): FetchResult? {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(context, audioUri)
                val picture = retriever.embeddedPicture ?: return null
                val buffer = Buffer().write(picture)
                SourceResult(
                    source = ImageSource(source = buffer, context = options.context),
                    mimeType = null,
                    dataSource = DataSource.DISK
                )
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        class Factory(private val context: Context) : Fetcher.Factory<Uri> {
            override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
                if (data.scheme != "embedded_art") return null
                val rawTarget = data.toString().removePrefix("embedded_art://")
                val decoded = Uri.decode(rawTarget).takeIf { it.isNotBlank() } ?: return null
                return EmbeddedAudioArtFetcher(context, decoded.toUri(), options)
            }
        }
    }
}
