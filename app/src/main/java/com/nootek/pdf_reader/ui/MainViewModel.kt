package com.nootek.pdf_reader.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nootek.pdf_reader.data.database.AppDatabase
import com.nootek.pdf_reader.data.model.RecentFile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val recentFileDao = db.recentFileDao()

    val recentFiles: StateFlow<List<RecentFile>> = recentFileDao.getAllRecentFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addRecentFile(uri: String, name: String) {
        viewModelScope.launch {
            recentFileDao.insertRecentFile(RecentFile(uri = uri, fileName = name))
        }
    }

    fun removeRecentFile(recentFile: RecentFile) {
        viewModelScope.launch {
            recentFileDao.deleteRecentFile(recentFile)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            recentFileDao.deleteAllRecentFiles()
        }
    }
}
