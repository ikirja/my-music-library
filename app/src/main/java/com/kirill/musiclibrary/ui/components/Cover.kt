package com.kirill.musiclibrary.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kirill.musiclibrary.data.CoverStore
import com.kirill.musiclibrary.domain.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Provides the [CoverStore] to the composition; set once in `MainActivity`. */
val LocalCoverStore = staticCompositionLocalOf<CoverStore> {
    error("CoverStore not provided")
}

/** Small in-memory bitmap cache keyed by asset path + decode size. */
private object CoverCache {
    private val cache = LruCache<String, ImageBitmap>(24)
    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, value: ImageBitmap) {
        cache.put(key, value)
    }
}

private fun decodeSampled(bytes: ByteArray, targetPx: Int): ImageBitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (longest / sample > targetPx * 2) sample *= 2
    val decode = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decode)?.asImageBitmap()
} catch (_: Exception) {
    null
}

/**
 * Displays an album cover from the local cache or the remote catalogue (via [CoverStore]),
 * falling back to the deterministic gradient + initials placeholder when no art exists or the
 * asset cannot be loaded.
 */
@Composable
fun AssetCover(
    coverAsset: String?,
    title: String,
    modifier: Modifier = Modifier,
    targetPx: Int = 512,
    contentDescription: String? = null,
) {
    if (coverAsset.isNullOrBlank()) {
        CoverPlaceholder(title, modifier, contentDescription)
        return
    }
    val coverStore = LocalCoverStore.current
    val key = "$coverAsset@$targetPx"
    var bitmap by remember(key) { mutableStateOf(CoverCache.get(key)) }
    LaunchedEffect(key) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                coverStore.loadBytes(coverAsset)
                    ?.let { decodeSampled(it, targetPx) }
                    ?.also { CoverCache.put(key, it) }
            }
        }
    }
    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    } else {
        CoverPlaceholder(title, modifier, contentDescription)
    }
}

/** Deterministic gradient + initials, matching LIBRARY.html `hue()`/`initials()`. */
@Composable
fun CoverPlaceholder(
    title: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val hue = Format.hue(title)
    val top = Color.hsv(hue.toFloat(), 0.55f, 0.72f)
    val bottom = Color.hsv(((hue + 70) % 360).toFloat(), 0.55f, 0.52f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(top, bottom))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = Format.initials(title),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}
