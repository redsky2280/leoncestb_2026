package com.example.leoncestb

import android.graphics.BitmapFactory
import java.security.MessageDigest
import java.io.File
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Downloads and caches artwork. Keeps up to 150 images in memory. */
internal object ThumbCache {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val cache = LruCache<String, ImageBitmap>(150)

    // Posters are also kept in the app's data folder, so they survive leaving a portal or restarting the app.
    // Only Clear data or uninstalling removes them.
    private var folder: File? = null

    fun attach(context: Context) {
        if (folder == null) folder = File(context.filesDir, "posters").apply { mkdirs() }
    }

    private fun fileFor(url: String): File? = folder?.let { File(it, sha1(url) + ".img") }

    private fun sha1(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    fun get(url: String): ImageBitmap? = cache.get(url)

    fun load(url: String): ImageBitmap? {
        cache.get(url)?.let { return it }
        // Saved in the data folder from an earlier visit: no download.
        fileFor(url)?.takeIf { it.exists() }?.let { saved ->
            BitmapFactory.decodeFile(saved.path)?.let { decoded ->
                val image = decoded.asImageBitmap()
                cache.put(url, image)
                return image
            }
        }
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (QtEmbedded; U; Linux; C)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body?.bytes() ?: return null
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                val image = bitmap.asImageBitmap()
                cache.put(url, image)
                fileFor(url)?.let { target -> runCatching { target.writeBytes(bytes) } }
                image
            }
        } catch (e: Exception) {
            null
        }
    }
}

/** Shows a poster or logo from a URL. Shows the fallback text if there is no image. */
@Composable
fun RemoteThumb(
    url: String,
    fallback: String,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(url) {
        mutableStateOf<ImageBitmap?>(if (url.isBlank()) null else ThumbCache.get(url))
    }

    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(url) {
        if (url.isNotBlank() && bitmap == null) {
            ThumbCache.attach(appContext)
            bitmap = withContext(Dispatchers.IO) { ThumbCache.load(url) }
        }
    }

    Box(
        modifier = modifier.background(Color(0xFF1B2A44)),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = fallback,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                fallback,
                color = Color(0xFF8C9BB2),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 3,
                modifier = Modifier.padding(6.dp)
            )
        }
    }
}
