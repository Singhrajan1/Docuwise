package com.docuwise.app.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * On-demand thread-safe PDF page loader with memory-bounded LRU cache.
 * Avoids loading all pages into memory at once to prevent OOM on large documents.
 */
class PdfPageLoader(
    private val filePath: String,
    maxCacheBitmaps: Int = 10,
    private val targetWidth: Int = 1080
) : AutoCloseable {
    private var pfd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private val mutex = Mutex()
    private val lruCache = LruCache<Int, Bitmap>(maxCacheBitmaps)

    var pageCount by mutableIntStateOf(0)
        private set
    var isInitialized by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val file = File(filePath)
                if (!file.exists()) {
                    errorMessage = "File not found"
                    return@withContext false
                }
                pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd!!)
                pageCount = renderer!!.pageCount
                isInitialized = true
                true
            } catch (t: Throwable) {
                errorMessage = t.localizedMessage ?: "Failed to open PDF"
                false
            }
        }
    }

    fun getCached(pageIndex: Int): Bitmap? {
        return lruCache.get(pageIndex)
    }

    suspend fun loadPage(pageIndex: Int): Bitmap? = withContext(Dispatchers.IO) {
        // Fast path: cached in memory
        lruCache.get(pageIndex)?.let { return@withContext it }

        mutex.withLock {
            // Check cache again after acquiring lock
            lruCache.get(pageIndex)?.let { return@withContext it }

            val rend = renderer ?: return@withContext null
            if (pageIndex < 0 || pageIndex >= rend.pageCount) return@withContext null

            try {
                rend.openPage(pageIndex).use { page ->
                    val aspect = page.height.toFloat() / page.width.toFloat()
                    val width = targetWidth.coerceAtMost(page.width * 2)
                    val height = (width * aspect).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    lruCache.put(pageIndex, bitmap)
                    bitmap
                }
            } catch (t: Throwable) {
                if (t is OutOfMemoryError) {
                    lruCache.evictAll()
                    System.gc()
                }
                t.printStackTrace()
                null
            }
        }
    }

    override fun close() {
        try {
            renderer?.close()
            renderer = null
            pfd?.close()
            pfd = null
            lruCache.evictAll()
        } catch (_: Exception) {}
    }
}

/**
 * Reusable Jetpack Compose PDF Document viewer with lazy on-demand page rendering.
 * Supports scrolling through the entire document regardless of page count.
 */
@Composable
fun PdfDocumentView(
    filePath: String,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    showPageNumberBadge: Boolean = true,
    backgroundColor: Color = Color(0xFF262D31),
    onPageCountLoaded: ((Int) -> Unit)? = null
) {
    val pageLoader = remember(filePath) { PdfPageLoader(filePath) }

    DisposableEffect(pageLoader) {
        onDispose {
            pageLoader.close()
        }
    }

    LaunchedEffect(filePath) {
        pageLoader.initialize()
        if (pageLoader.pageCount > 0) {
            onPageCountLoaded?.invoke(pageLoader.pageCount)
        }
    }

    Box(
        modifier = modifier
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        when {
            pageLoader.errorMessage != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Unable to load document",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pageLoader.errorMessage ?: "",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                }
            }
            !pageLoader.isInitialized -> {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            pageLoader.pageCount == 0 -> {
                Text(
                    text = "Empty document",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items(
                        count = pageLoader.pageCount,
                        key = { it }
                    ) { pageIndex ->
                        PdfPageCard(
                            pageIndex = pageIndex,
                            pageLoader = pageLoader,
                            totalPages = pageLoader.pageCount,
                            showPageNumberBadge = showPageNumberBadge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    pageIndex: Int,
    pageLoader: PdfPageLoader,
    totalPages: Int,
    showPageNumberBadge: Boolean,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(pageLoader.getCached(pageIndex)) }
    var isLoading by remember(pageIndex) { mutableStateOf(bitmap == null) }

    LaunchedEffect(pageIndex) {
        if (bitmap == null) {
            isLoading = true
            bitmap = pageLoader.loadPage(pageIndex)
            isLoading = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.FillWidth
            )
        } else {
            // Skeleton / Placeholder while loading on demand
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.707f) // Standard ISO A4 aspect ratio (1 : √2)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Page ${pageIndex + 1}",
                        fontSize = 11.sp,
                        color = Color.DarkGray
                    )
                }
            }
        }

        // Floating Page Number Badge
        if (showPageNumberBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${pageIndex + 1} / $totalPages",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
