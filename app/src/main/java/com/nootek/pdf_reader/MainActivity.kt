package com.nootek.pdf_reader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nootek.pdf_reader.data.model.RecentFile
import com.nootek.pdf_reader.service.FloatingReaderService
import com.nootek.pdf_reader.ui.FileFilter
import com.nootek.pdf_reader.ui.MainUiState
import com.nootek.pdf_reader.ui.MainViewModel
import com.nootek.pdf_reader.ui.theme.PDFreaderTheme

private val StarGold = Color(0xFFFFB300)
private val PdfRed = Color(0xFFE53935)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PDFreaderTheme {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasOverlayPermission by remember {
        mutableStateOf(Settings.canDrawOverlays(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let {
            context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val fileName = getFileName(it, context)
            viewModel.addRecentFile(it.toString(), fileName)
            startFloatingService(context, it)
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(id = R.string.app_name),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (!hasOverlayPermission) {
                        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri())
                        context.startActivity(intent)
                    } else {
                        filePickerLauncher.launch(arrayOf("application/pdf"))
                    }
                },
                icon = { Icon(painterResource(id = R.drawable.ic_pdf), contentDescription = null) },
                text = { Text(stringResource(id = R.string.open_pdf)) },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    )
                )
                .padding(padding)
        ) {
            if (!hasOverlayPermission) {
                PermissionRationaleCard {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        "package:${context.packageName}".toUri()
                    )
                    context.startActivity(intent)
                }
            } else if (!uiState.hasAnyFiles) {
                EmptyState()
            } else {
                FilesContent(
                    uiState = uiState,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onFilterSelected = viewModel::onFilterSelected,
                    onClick = { file ->
                        viewModel.markFileOpened(file.uri)
                        startFloatingService(context, file.uri.toUri())
                    },
                    onToggleStar = viewModel::toggleStar,
                    onRemove = viewModel::removeRecentFile,
                    onClearAll = viewModel::clearHistory
                )
            }
        }
    }
}

@Composable
fun FilesContent(
    uiState: MainUiState,
    onSearchQueryChange: (String) -> Unit,
    onFilterSelected: (FileFilter) -> Unit,
    onClick: (RecentFile) -> Unit,
    onToggleStar: (RecentFile) -> Unit,
    onRemove: (RecentFile) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        SearchFilesBar(
            query = uiState.searchQuery,
            onQueryChange = onSearchQueryChange
        )

        FileFilterRow(
            selectedFilter = uiState.selectedFilter,
            totalFilesCount = uiState.totalFilesCount,
            totalStarredCount = uiState.totalStarredCount,
            onFilterSelected = onFilterSelected
        )

        if (!uiState.hasVisibleResults) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (uiState.isSearchActive) {
                    NoSearchResultsState()
                } else {
                    EmptyStarredState()
                }
            }
        } else {
            RecentFilesList(
                starredFiles = uiState.starredFiles,
                recentFiles = uiState.recentFiles,
                showRecentSection = uiState.selectedFilter == FileFilter.ALL,
                onClick = onClick,
                onToggleStar = onToggleStar,
                onRemove = onRemove,
                onClearAll = onClearAll,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun SearchFilesBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .widthIn(max = 488.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        placeholder = { Text(stringResource(id = R.string.search_files)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(id = R.string.clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
fun FileFilterRow(
    selectedFilter: FileFilter,
    totalFilesCount: Int,
    totalStarredCount: Int,
    onFilterSelected: (FileFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedFilter == FileFilter.ALL,
            onClick = { onFilterSelected(FileFilter.ALL) },
            label = { Text(stringResource(id = R.string.filter_all, totalFilesCount)) }
        )
        FilterChip(
            selected = selectedFilter == FileFilter.STARRED,
            onClick = { onFilterSelected(FileFilter.STARRED) },
            label = { Text(stringResource(id = R.string.filter_starred, totalStarredCount)) },
            leadingIcon = {
                Icon(
                    imageVector = if (selectedFilter == FileFilter.STARRED) {
                        Icons.Default.Star
                    } else {
                        Icons.Default.StarBorder
                    },
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                    tint = if ((selectedFilter == FileFilter.STARRED) || (totalStarredCount > 0)) {
                        StarGold
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        )
    }
}

@Composable
fun PermissionRationaleCard(onGrantClick: () -> Unit) {
    var showHelpDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painterResource(id = R.drawable.ic_pdf),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    stringResource(id = R.string.enable_floating_mode),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    stringResource(id = R.string.permission_rationale),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onGrantClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(id = R.string.grant_permission))
                }
                TextButton(onClick = { showHelpDialog = true }) {
                    Text(stringResource(id = R.string.why_is_this_needed), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text(stringResource(id = R.string.about_floating_mode)) },
            text = {
                Text(stringResource(id = R.string.floating_mode_explanation))
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text(stringResource(id = R.string.got_it))
                }
            }
        )
    }
}

@Composable
fun EmptyState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painterResource(id = R.drawable.ic_pdf),
                contentDescription = null,
                modifier = Modifier.size(100.dp),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                stringResource(id = R.string.no_recent_files),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(id = R.string.tap_to_open_pdf),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun EmptyStarredState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = StarGold.copy(alpha = 0.4f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                stringResource(id = R.string.no_starred_files),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                stringResource(id = R.string.tap_star_to_pin),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun NoSearchResultsState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                stringResource(id = R.string.no_search_results),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                stringResource(id = R.string.try_different_search),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun RecentFilesList(
    starredFiles: List<RecentFile>,
    recentFiles: List<RecentFile>,
    showRecentSection: Boolean,
    onClick: (RecentFile) -> Unit,
    onToggleStar: (RecentFile) -> Unit,
    onRemove: (RecentFile) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (starredFiles.isNotEmpty()) {
            item(key = "header_starred") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = StarGold
                    )
                    Text(
                        stringResource(id = R.string.starred_header),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            items(items = starredFiles, key = { it.uri }) { file ->
                FileListItemCard(
                    file = file,
                    onClick = { onClick(file) },
                    onToggleStar = { onToggleStar(file) },
                    onRemove = { onRemove(file) },
                    modifier = Modifier.animateItem()
                )
            }
        }

        if (showRecentSection && recentFiles.isNotEmpty()) {
            item(key = "header_recent") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (starredFiles.isNotEmpty()) 12.dp else 0.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(id = R.string.recent_header),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = onClearAll) {
                        Text(
                            stringResource(id = R.string.clear_history),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            items(items = recentFiles, key = { it.uri }) { file ->
                FileListItemCard(
                    file = file,
                    onClick = { onClick(file) },
                    onToggleStar = { onToggleStar(file) },
                    onRemove = { onRemove(file) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun FileListItemCard(
    file: RecentFile,
    onClick: () -> Unit,
    onToggleStar: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        ListItem(
            headlineContent = {
                Text(
                    file.fileName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium
                )
            },
            supportingContent = { Text(stringResource(id = R.string.page_number, file.currentPage + 1)) },
            leadingContent = {
                Icon(
                    painterResource(id = R.drawable.ic_pdf),
                    contentDescription = null,
                    tint = PdfRed
                )
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleStar) {
                        val starActionLabel = stringResource(
                            id = if (file.isStarred) R.string.unstar_file else R.string.star_file
                        )
                        Icon(
                            imageVector = if (file.isStarred) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "$starActionLabel: ${file.fileName}",
                            tint = if (file.isStarred) {
                                StarGold
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            }
                        )
                    }
                    IconButton(onClick = onRemove) {
                        val removeLabel = stringResource(id = R.string.remove_from_history)
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "$removeLabel: ${file.fileName}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FilesContentPreview() {
    val sampleStarred = listOf(
        RecentFile(
            uri = "content://doc/1",
            fileName = "Kotlin_Coroutines_Guide.pdf",
            currentPage = 11,
            isStarred = true
        )
    )
    val sampleRecent = listOf(
        RecentFile(
            uri = "content://doc/2",
            fileName = "Android_Compose_Architecture_Notes_2026.pdf",
            currentPage = 3,
            isStarred = false
        ),
        RecentFile(
            uri = "content://doc/3",
            fileName = "Recipe_Book.pdf",
            currentPage = 0,
            isStarred = false
        )
    )
    PDFreaderTheme {
        Surface {
            FilesContent(
                uiState = MainUiState(
                    searchQuery = "",
                    selectedFilter = FileFilter.ALL,
                    totalFilesCount = 3,
                    totalStarredCount = 1,
                    starredFiles = sampleStarred,
                    recentFiles = sampleRecent
                ),
                onSearchQueryChange = {},
                onFilterSelected = {},
                onClick = {},
                onToggleStar = {},
                onRemove = {},
                onClearAll = {}
            )
        }
    }
}

private fun startFloatingService(context: Context, uri: Uri) {
    val intent = Intent(context, FloatingReaderService::class.java).apply {
        action = FloatingReaderService.ACTION_START
        putExtra(FloatingReaderService.EXTRA_FILE_URI, uri.toString())
    }
    context.startForegroundService(intent)
}

private fun getFileName(uri: Uri, context: Context): String {
    var name = context.getString(R.string.unknown)
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst()) {
            name = cursor.getString(nameIndex)
        }
    }
    return name
}
