package dev.red74.prismplayer.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * The Milky Way photo (ESO/S. Brunier, CC BY 4.0) used as the material behind every page. Decoded once per process at
 * half size (960x540 is plenty under a dark veil and costs about 2 MB instead of 8), so moving between pages never
 * decodes it again on the TV stick. Null if the image cannot be read: the page then keeps its plain colour.
 */
object PageMateria {
    @Volatile private var cached: ImageBitmap? = null
    @Volatile private var failed = false

    fun sky(context: Context): ImageBitmap? {
        cached?.let { return it }
        if (failed) return null
        return synchronized(this) {
            cached ?: try {
                val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeResource(context.resources, dev.red74.prismplayer.R.drawable.galaxy_bg, options)
                    ?.asImageBitmap()
                    ?.also { cached = it }
                    .also { if (it == null) failed = true }
            } catch (e: Exception) {
                failed = true
                null
            }
        }
    }
}
