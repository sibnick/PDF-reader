package com.example.pdf_reader

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pdf_reader.data.model.RecentFile
import com.example.pdf_reader.service.FloatingReaderService
import com.example.pdf_reader.ui.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val recentFiles by viewModel.recentFiles.collectAsState()
    
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val fileName = getFileName(it, context)
                viewModel.addRecentFile(it.toString(), fileName)
                startFloatingService(context, it)
            }
        }
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text("Floating PDF Reader") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                if (!Settings.canDrawOverlays(context)) {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    context.startActivity(intent)
                } else {
                    filePickerLauncher.launch(arrayOf("application/pdf"))
                }
            }) {
                Icon(Icons.Default.Add, contentDescription = "Open PDF")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (!Settings.canDrawOverlays(context)) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Please grant overlay permission to use the floating reader.")
                }
            } else {
                RecentFilesList(recentFiles) { startFloatingService(context, Uri.parse(it.uri)) }
            }
        }
    }
}

@Composable
fun RecentFilesList(files: List<RecentFile>, onClick: (RecentFile) -> Unit) {
    LazyColumn {
        items(files) { file ->
            ListItem(
                headlineContent = { Text(file.fileName) },
                supportingContent = { Text("Page ${file.currentPage + 1}") },
                modifier = Modifier.clickable { onClick(file) }
            )
        }
    }
}

private fun startFloatingService(context: android.content.Context, uri: Uri) {
    val intent = Intent(context, FloatingReaderService::class.java).apply {
        action = FloatingReaderService.ACTION_START
        putExtra(FloatingReaderService.EXTRA_FILE_URI, uri.toString())
    }
    context.startForegroundService(intent)
}

private fun getFileName(uri: Uri, context: android.content.Context): String {
    var name = "Unknown"
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst()) {
            name = cursor.getString(nameIndex)
        }
    }
    return name
}
