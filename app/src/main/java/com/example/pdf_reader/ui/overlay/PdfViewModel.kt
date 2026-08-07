package com.example.pdf_reader.ui.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pdf_reader.data.database.AppDatabase
import com.example.pdf_reader.data.model.Bookmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PdfViewModel(private val context: Context) : ViewModel() {

    private val db by lazy { AppDatabase.getDatabase(context.applicationContext) }
    private val bookmarkDao by lazy { db.bookmarkDao() }
    private val renderMutex = Mutex()
    
    // Increased cache size to ~128MB for better performance
    private val bitmapCache = object : LruCache<Int, Bitmap>(128 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap): Int {
            return value.byteCount / 1024
        }
    }

    private var pdfRenderer: PdfRenderer? = null
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var currentUri: Uri? = null

    private val _currentPageBitmap = MutableStateFlow<Bitmap?>(null)
    val currentPageBitmap: StateFlow<Bitmap?> = _currentPageBitmap

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage

    private val _totalPages = MutableStateFlow(0)
    val totalPages: StateFlow<Int> = _totalPages

    // Store page dimensions to allow LazyColumn to pre-calculate layout
    private val _pageDimensions = MutableStateFlow<Map<Int, Pair<Int, Int>>>(emptyMap())
    val pageDimensions: StateFlow<Map<Int, Pair<Int, Int>>> = _pageDimensions

    @OptIn(ExperimentalCoroutinesApi::class)
    val bookmarks: StateFlow<List<Bookmark>> = _currentPage.flatMapLatest {
        currentUri?.let { uri ->
            bookmarkDao.getBookmarksForFile(uri.toString())
        } ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun loadPdf(uri: Uri) {
        currentUri = uri
        bitmapCache.evictAll()
        _pageDimensions.value = emptyMap()
        viewModelScope.launch(Dispatchers.IO) {
            renderMutex.withLock {
                try {
                    fileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    fileDescriptor?.let {
                        val renderer = PdfRenderer(it)
                        pdfRenderer = renderer
                        _totalPages.value = renderer.pageCount
                        
                        // Quickly extract all page dimensions
                        val dimensions = mutableMapOf<Int, Pair<Int, Int>>()
                        for (i in 0 until renderer.pageCount) {
                            val page = renderer.openPage(i)
                            dimensions[i] = Pair(page.width, page.height)
                            page.close()
                        }
                        _pageDimensions.value = dimensions
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            // Pre-load the first few pages
            if (_totalPages.value > 0) {
                for (i in 0 until minOf(3, _totalPages.value)) {
                    getPageBitmap(i)
                }
            }
        }
    }

    fun addBookmark(name: String, page: Int) {
        val uri = currentUri ?: return
        viewModelScope.launch {
            bookmarkDao.insertBookmark(Bookmark(fileUri = uri.toString(), pageNumber = page, note = name))
        }
    }

    fun deleteBookmark(bookmark: Bookmark) {
        viewModelScope.launch {
            bookmarkDao.deleteBookmark(bookmark)
        }
    }

    fun jumpToPage(pageIndex: Int) {
        if (pageIndex in 0 until _totalPages.value) {
            _currentPage.value = pageIndex
            // Pre-load neighbors
            viewModelScope.launch {
                prefetchNeighbors(pageIndex)
            }
        }
    }

    private suspend fun prefetchNeighbors(pageIndex: Int) {
        val neighbors = listOf(pageIndex - 1, pageIndex + 1, pageIndex + 2)
        neighbors.forEach { idx ->
            if (idx in 0 until _totalPages.value && bitmapCache.get(idx) == null) {
                getPageBitmap(idx)
            }
        }
    }

    suspend fun getPageBitmap(pageIndex: Int): Bitmap? = withContext(Dispatchers.IO) {
        bitmapCache.get(pageIndex)?.let { return@withContext it }

        renderMutex.withLock {
            bitmapCache.get(pageIndex)?.let { return@withLock it }
            
            pdfRenderer?.let { renderer ->
                if (pageIndex !in 0 until renderer.pageCount) return@withLock null
                val page = renderer.openPage(pageIndex)
                
                // Use a standard resolution for better performance vs memory
                // 1.5x is usually enough for most screens
                val scale = 1.5f
                val width = (page.width * scale).toInt()
                val height = (page.height * scale).toInt()
                
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.WHITE)
                
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                
                bitmapCache.put(pageIndex, bitmap)
                bitmap
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch(Dispatchers.IO) {
            renderMutex.withLock {
                pdfRenderer?.close()
                fileDescriptor?.close()
                bitmapCache.evictAll()
            }
        }
    }
}
