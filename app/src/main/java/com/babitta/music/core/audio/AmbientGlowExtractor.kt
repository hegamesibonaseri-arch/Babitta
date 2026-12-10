package com.babitta.music.core.audio

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.babitta.music.core.ui.theme.BabittaPalette
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AmbientGlowExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val imageLoader by lazy { ImageLoader(context) }

    suspend fun extractGlowColor(artworkUri: String?): Color = withContext(ioDispatcher) {
        if (artworkUri.isNullOrBlank()) return@withContext BabittaPalette.BrushedGold

        runCatching {
            val request = ImageRequest.Builder(context)
                .data(artworkUri)
                .size(128) // Small decode is fast and sufficient for Palette sampling
                .allowHardware(false) // Palette requires a software Bitmap
                .build()

            val result = imageLoader.execute(request)
            if (result !is SuccessResult) return@withContext BabittaPalette.BrushedGold

            val bitmap: Bitmap = result.image.toBitmap()
            val palette = Palette.from(bitmap).generate()
            val colorInt = palette.getVibrantColor(
                palette.getMutedColor(
                    palette.getDominantColor(0)
                )
            )
            if (colorInt != 0) Color(colorInt) else BabittaPalette.BrushedGold
        }.getOrDefault(BabittaPalette.BrushedGold)
    }
}
