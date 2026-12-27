package com.nootek.pdf_reader.ui.overlay

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.*
import kotlin.math.abs
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

import androidx.compose.ui.res.stringResource
import com.nootek.pdf_reader.R

@Composable
fun FloatingOverlayContent(
    viewModel: PdfViewModel,
    onUpdateLayoutParams: ( (WindowManager.LayoutParams) -> Unit ) -> Unit,
    onSetFocusable: (Boolean) -> Unit,
    onSetFullscreen: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    var width by remember { mutableStateOf(350.dp) }
    var height by remember { mutableStateOf(500.dp) }
    var isFullscreen by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val totalPages by viewModel.totalPages.collectAsState()
    val pageDimensions by viewModel.pageDimensions.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    
    val lazyListState = rememberLazyListState()
    val currentPage by remember {
        derivedStateOf { 
            if (totalPages > 0) lazyListState.firstVisibleItemIndex else 0 
        }
    }

    var globalScale by remember { mutableStateOf(1f) }
    var globalOffsetX by remember { mutableStateOf(0f) }

    // UI States for custom modals
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpPageInput by remember { mutableStateOf("") }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkNameInput by remember { mutableStateOf("") }
    var showBookmarksList by remember { mutableStateOf(false) }

    LaunchedEffect(showJumpDialog, showAddBookmarkDialog) {
        onSetFocusable(showJumpDialog || showAddBookmarkDialog)
    }

    val toggleFullscreen = {
        val nextFullscreen = !isFullscreen
        isFullscreen = nextFullscreen
        globalOffsetX = 0f
        onSetFullscreen(nextFullscreen)
    }

    val headerDragModifier = if (!isFullscreen) {
        Modifier.pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                onUpdateLayoutParams { params ->
                    params.x += dragAmount.x.toInt()
                    params.y += dragAmount.y.toInt()
                }
            }
        }
    } else {
        Modifier
    }

    Card(
        modifier = if (isFullscreen) {
            Modifier.fillMaxSize()
        } else {
            Modifier.size(width, height)
        },
        shape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(if (isFullscreen) 0.dp else 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .then(
                            if (isFullscreen) {
                                Modifier.windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(
                                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                                    )
                                )
                            } else {
                                Modifier
                            }
                        )
                        .then(headerDragModifier)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(id = R.string.close),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Text(
                            text = stringResource(id = R.string.page_status, if (totalPages > 0) currentPage + 1 else 0, totalPages),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (totalPages > 0) {
                                        jumpPageInput = (currentPage + 1).toString()
                                        showJumpDialog = true
                                    }
                                }
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (totalPages > 0) showAddBookmarkDialog = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Default.BookmarkAdd,
                                    contentDescription = stringResource(id = R.string.add_bookmark),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            IconButton(
                                onClick = { showBookmarksList = !showBookmarksList },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Default.Bookmark,
                                    contentDescription = stringResource(id = R.string.bookmarks),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            IconButton(
                                onClick = toggleFullscreen,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) {
                                        Icons.Default.FullscreenExit
                                    } else {
                                        Icons.Default.Fullscreen
                                    },
                                    contentDescription = stringResource(
                                        id = if (isFullscreen) {
                                            R.string.exit_fullscreen
                                        } else {
                                            R.string.enter_fullscreen
                                        }
                                    ),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                // Continuous PDF Content
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.White)
                        .then(if (isFullscreen) Modifier.navigationBarsPadding() else Modifier)
                ) {
                    if (totalPages > 0 && pageDimensions.isNotEmpty()) {
                        LazyColumn(
                            state = lazyListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                count = totalPages,
                                key = { it },
                                contentType = { "pdf_page" }
                            ) { pageIndex ->
                                val dim = pageDimensions[pageIndex] ?: Pair(1, 1)
                                val aspectRatio = dim.first.toFloat() / dim.second.toFloat()
                                
                                PdfPageItem(
                                    viewModel = viewModel,
                                    pageIndex = pageIndex,
                                    aspectRatio = aspectRatio,
                                    scale = globalScale,
                                    offsetX = globalOffsetX,
                                    onTransform = { newScale, newOffsetX ->
                                        globalScale = newScale
                                        globalOffsetX = newOffsetX
                                    }
                                )
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // Bottom Resize Handle
                if (!isFullscreen) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Icon(
                            Icons.Default.AspectRatio,
                            contentDescription = stringResource(id = R.string.resize),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(20.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        with(density) {
                                            width += dragAmount.x.toDp()
                                            height += dragAmount.y.toDp()
                                        }
                                        width = width.coerceAtLeast(200.dp)
                                        height = height.coerceAtLeast(250.dp)

                                        onUpdateLayoutParams { params ->
                                            params.width = with(density) { width.roundToPx() }
                                            params.height = with(density) { height.roundToPx() }
                                        }
                                    }
                                }
                        )
                    }
                }
            }

            // Custom Modals
            if (showJumpDialog) {
                CustomModal(
                    title = stringResource(id = R.string.jump_to_page),
                    onDismiss = { showJumpDialog = false }
                ) {
                    TextField(
                        value = jumpPageInput,
                        onValueChange = { if (it.all { char -> char.isDigit() }) jumpPageInput = it },
                        placeholder = { Text(stringResource(id = R.string.page_range, totalPages)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val page = jumpPageInput.toIntOrNull()?.minus(1)
                            if (page != null && page in 0 until totalPages) {
                                scope.launch {
                                    lazyListState.scrollToItem(page)
                                }
                                showJumpDialog = false
                            }
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text(stringResource(id = R.string.go)) }
                }
            }

            if (showAddBookmarkDialog) {
                CustomModal(
                    title = stringResource(id = R.string.add_bookmark),
                    onDismiss = { showAddBookmarkDialog = false }
                ) {
                    TextField(
                        value = bookmarkNameInput,
                        onValueChange = { bookmarkNameInput = it },
                        placeholder = { Text(stringResource(id = R.string.bookmark_name)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (bookmarkNameInput.isNotBlank()) {
                                viewModel.addBookmark(bookmarkNameInput, currentPage)
                                bookmarkNameInput = ""
                                showAddBookmarkDialog = false
                            }
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text(stringResource(id = R.string.save)) }
                }
            }

            if (showBookmarksList) {
                Surface(
                    modifier = Modifier
                        .fillMaxHeight(0.7f)
                        .fillMaxWidth(0.9f)
                        .align(Alignment.Center)
                        .padding(16.dp),
                    shape = RoundedCornerShape(8.dp),
                    tonalElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(id = R.string.bookmarks), fontWeight = FontWeight.Bold)
                            IconButton(onClick = { showBookmarksList = false }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(id = R.string.close))
                            }
                        }
                        HorizontalDivider()
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(bookmarks.size) { index ->
                                val bookmark = bookmarks[index]
                                ListItem(
                                    headlineContent = { Text(bookmark.note ?: stringResource(id = R.string.page_number, bookmark.pageNumber + 1)) },
                                    supportingContent = { Text(stringResource(id = R.string.page_number, bookmark.pageNumber + 1)) },
                                    trailingContent = {
                                        IconButton(onClick = { viewModel.deleteBookmark(bookmark) }) {
                                            Icon(Icons.Default.Delete, contentDescription = stringResource(id = R.string.delete))
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        scope.launch {
                                            lazyListState.scrollToItem(bookmark.pageNumber)
                                            showBookmarksList = false
                                        }
                                    }
                                )
                            }
                            if (bookmarks.isEmpty()) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                        Text(stringResource(id = R.string.no_bookmarks_saved))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomModal(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(enabled = true, onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(16.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(16.dp))
                content()
            }
        }
    }
}

@Composable
fun PdfPageItem(
    viewModel: PdfViewModel,
    pageIndex: Int,
    aspectRatio: Float,
    scale: Float,
    offsetX: Float,
    onTransform: (Float, Float) -> Unit
) {
    val bitmapState = produceState<Bitmap?>(initialValue = null, pageIndex) {
        try {
            value = viewModel.getPageBitmap(pageIndex)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    val currentScale by rememberUpdatedState(scale)
    val currentOffsetX by rememberUpdatedState(offsetX)
    val currentOnTransform by rememberUpdatedState(onTransform)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        val currentMaxWidth = maxWidth
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        var accumulatedZoom = 1f
                        var pastTouchSlop = false
                        val touchSlop = viewConfiguration.touchSlop

                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            
                            if (event.changes.size > 1) {
                                // Multi-touch: Zooming
                                val zoomChange = event.calculateZoom()
                                accumulatedZoom *= zoomChange

                                if (!pastTouchSlop) {
                                    val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                    val zoomMotion = abs(1 - accumulatedZoom) * centroidSize
                                    if (zoomMotion > touchSlop) pastTouchSlop = true
                                }

                                if (pastTouchSlop && zoomChange != 1f) {
                                    val newScale = (currentScale * zoomChange).coerceIn(1f, 15f)
                                    val maxX = ((newScale - 1) * currentMaxWidth.toPx() / 2).coerceAtLeast(0f)
                                    currentOnTransform(newScale, currentOffsetX.coerceIn(-maxX, maxX))
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (currentScale > 1f && event.changes.any { it.pressed }) {
                                // Single-touch: Horizontal panning (only if zoomed in)
                                val change = event.changes.first()
                                val dragAmount = event.calculatePan()
                                
                                // Prioritize horizontal pan over vertical scroll when zoomed
                                if (abs(dragAmount.x) > abs(dragAmount.y) && abs(dragAmount.x) > 0.5f) {
                                    val maxX = ((currentScale - 1) * currentMaxWidth.toPx() / 2).coerceAtLeast(0f)
                                    val newOffsetX = (currentOffsetX + dragAmount.x).coerceIn(-maxX, maxX)
                                    if (newOffsetX != currentOffsetX) {
                                        change.consume()
                                        currentOnTransform(currentScale, newOffsetX)
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = bitmapState.value,
                animationSpec = tween(durationMillis = 300),
                label = "PageFade"
            ) { bitmap ->
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(id = R.string.pdf_page_desc, pageIndex),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio / scale)
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offsetX
                            ),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio / scale)
                            .background(Color(0xFFF5F5F5)), // Light gray placeholder
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }
        }
    }
}
