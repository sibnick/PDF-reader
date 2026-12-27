package com.nootek.pdf_reader.ui

import com.nootek.pdf_reader.data.model.RecentFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainViewModelStateTest {

    private val sampleFiles = listOf(
        RecentFile(uri = "content://1", fileName = "Kotlin_Guide.pdf", isStarred = true),
        RecentFile(uri = "content://2", fileName = "Compose_Handbook.pdf", isStarred = false),
        RecentFile(uri = "content://3", fileName = "Room_Notes.pdf", isStarred = true),
        RecentFile(uri = "content://4", fileName = "kotlin_recipes.pdf", isStarred = false)
    )

    @Test
    fun buildMainUiState_allFilter_partitionsStarredAndRecent() {
        val state = buildMainUiState(
            allFiles = sampleFiles,
            searchQuery = "",
            selectedFilter = FileFilter.ALL
        )

        assertTrue(state.hasAnyFiles)
        assertFalse(state.isSearchActive)
        assertTrue(state.hasVisibleResults)
        assertEquals(4, state.totalFilesCount)
        assertEquals(2, state.totalStarredCount)
        assertEquals(listOf("content://1", "content://3"), state.starredFiles.map { it.uri })
        assertEquals(listOf("content://2", "content://4"), state.recentFiles.map { it.uri })
    }

    @Test
    fun buildMainUiState_starredFilter_showsOnlyStarredFiles() {
        val state = buildMainUiState(
            allFiles = sampleFiles,
            searchQuery = "",
            selectedFilter = FileFilter.STARRED
        )

        assertEquals(listOf("content://1", "content://3"), state.starredFiles.map { it.uri })
        assertTrue(state.recentFiles.isEmpty())
        assertTrue(state.hasVisibleResults)
    }

    @Test
    fun buildMainUiState_searchByName_isCaseInsensitiveAndTrimmed() {
        val state = buildMainUiState(
            allFiles = sampleFiles,
            searchQuery = "  KOTLIN  ",
            selectedFilter = FileFilter.ALL
        )

        assertTrue(state.isSearchActive)
        assertEquals(listOf("content://1"), state.starredFiles.map { it.uri })
        assertEquals(listOf("content://4"), state.recentFiles.map { it.uri })
        assertEquals(4, state.totalFilesCount)
        assertEquals(2, state.totalStarredCount)
    }

    @Test
    fun buildMainUiState_searchWithinStarredFilter_onlyReturnsMatchingStarred() {
        val state = buildMainUiState(
            allFiles = sampleFiles,
            searchQuery = "kotlin",
            selectedFilter = FileFilter.STARRED
        )

        assertEquals(listOf("content://1"), state.starredFiles.map { it.uri })
        assertTrue(state.recentFiles.isEmpty())
        assertTrue(state.hasVisibleResults)
    }

    @Test
    fun buildMainUiState_searchNoMatches_setsHasVisibleResultsFalse() {
        val state = buildMainUiState(
            allFiles = sampleFiles,
            searchQuery = "nonexistent",
            selectedFilter = FileFilter.ALL
        )

        assertTrue(state.hasAnyFiles)
        assertTrue(state.isSearchActive)
        assertFalse(state.hasVisibleResults)
        assertTrue(state.starredFiles.isEmpty())
        assertTrue(state.recentFiles.isEmpty())
    }

    @Test
    fun buildMainUiState_starredFilterWithNoStarredFiles_setsHasVisibleResultsFalse() {
        val unstarredOnly = sampleFiles.map { it.copy(isStarred = false) }
        val state = buildMainUiState(
            allFiles = unstarredOnly,
            searchQuery = "",
            selectedFilter = FileFilter.STARRED
        )

        assertTrue(state.hasAnyFiles)
        assertFalse(state.isSearchActive)
        assertFalse(state.hasVisibleResults)
        assertEquals(0, state.totalStarredCount)
    }
}
