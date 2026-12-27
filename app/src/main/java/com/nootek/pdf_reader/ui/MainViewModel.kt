package com.nootek.pdf_reader.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nootek.pdf_reader.data.database.AppDatabase
import com.nootek.pdf_reader.data.model.RecentFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FileFilter {
    ALL,
    STARRED
}

data class MainUiState(
    val searchQuery: String = "",
    val selectedFilter: FileFilter = FileFilter.ALL,
    val totalFilesCount: Int = 0,
    val totalStarredCount: Int = 0,
    val starredFiles: List<RecentFile> = emptyList(),
    val recentFiles: List<RecentFile> = emptyList()
) {
    val hasAnyFiles: Boolean
        get() = totalFilesCount > 0

    val isSearchActive: Boolean
        get() = searchQuery.isNotBlank()

    val hasVisibleResults: Boolean
        get() = when (selectedFilter) {
            FileFilter.ALL -> starredFiles.isNotEmpty() || recentFiles.isNotEmpty()
            FileFilter.STARRED -> starredFiles.isNotEmpty()
        }
}

internal fun buildMainUiState(
    allFiles: List<RecentFile>,
    searchQuery: String,
    selectedFilter: FileFilter
): MainUiState {
    val trimmedQuery = searchQuery.trim()
    val matchingFiles = if (trimmedQuery.isEmpty()) {
        allFiles
    } else {
        allFiles.filter { it.fileName.contains(trimmedQuery, ignoreCase = true) }
    }
    val (starred, unstarred) = matchingFiles.partition { it.isStarred }

    return MainUiState(
        searchQuery = searchQuery,
        selectedFilter = selectedFilter,
        totalFilesCount = allFiles.size,
        totalStarredCount = allFiles.count { it.isStarred },
        starredFiles = starred,
        recentFiles = if (selectedFilter == FileFilter.ALL) unstarred else emptyList()
    )
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val recentFileDao = db.recentFileDao()

    private val _searchQuery = MutableStateFlow("")
    private val _selectedFilter = MutableStateFlow(FileFilter.ALL)

    val uiState: StateFlow<MainUiState> = combine(
        recentFileDao.getAllRecentFiles(),
        _searchQuery,
        _selectedFilter
    ) { allFiles, query, filter ->
        buildMainUiState(allFiles, query, filter)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onFilterSelected(filter: FileFilter) {
        _selectedFilter.value = filter
    }

    fun toggleStar(recentFile: RecentFile) {
        viewModelScope.launch {
            recentFileDao.setStarred(recentFile.uri, !recentFile.isStarred)
        }
    }

    fun addRecentFile(uri: String, name: String) {
        viewModelScope.launch {
            val existing = recentFileDao.getRecentFileByUri(uri)
            val updated = existing?.copy(
                fileName = name,
                lastAccessed = System.currentTimeMillis()
            ) ?: RecentFile(uri = uri, fileName = name)
            recentFileDao.insertRecentFile(updated)
        }
    }

    fun markFileOpened(uri: String) {
        viewModelScope.launch {
            recentFileDao.updateLastAccessed(uri, System.currentTimeMillis())
        }
    }

    fun removeRecentFile(recentFile: RecentFile) {
        viewModelScope.launch {
            recentFileDao.deleteRecentFile(recentFile)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            recentFileDao.deleteUnstarredRecentFiles()
        }
    }
}
