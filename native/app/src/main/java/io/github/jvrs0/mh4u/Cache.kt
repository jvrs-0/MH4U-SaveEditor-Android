package io.github.jvrs0.mh4u

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** File aset cukup dibaca sekali, supaya pindah menu tidak tersendat. */
object Cache {
    private val text = HashMap<String, List<String>>()
    private val images = HashMap<String, ImageBitmap?>()

    fun lines(a: AssetManager, path: String) =
        text.getOrPut(path) { a.open(path).bufferedReader().use { it.readLines() } }

    fun image(a: AssetManager, path: String): ImageBitmap? {
        if (path !in images) images[path] =
            runCatching { a.open(path).use { BitmapFactory.decodeStream(it).asImageBitmap() } }.getOrNull()
        return images[path]
    }
}
