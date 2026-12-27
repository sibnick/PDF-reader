package com.nootek.pdf_reader.ui.overlay

import android.view.WindowManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayFullscreenTrackerTest {

    @Test
    fun enterAndExitFullscreen_restoresPreviousPositionAndSize() {
        val tracker = FullscreenBoundsTracker()
        val original = OverlayWindowBounds(x = 240, y = 380, width = 820, height = 1150)

        val fullscreenBounds = tracker.enterFullscreen(original)

        assertTrue(tracker.isFullscreen)
        assertEquals(
            OverlayWindowBounds(
                x = 0,
                y = 0,
                width = WindowManager.LayoutParams.MATCH_PARENT,
                height = WindowManager.LayoutParams.MATCH_PARENT
            ),
            fullscreenBounds
        )

        val restoredBounds = tracker.exitFullscreen()

        assertFalse(tracker.isFullscreen)
        assertEquals(original, restoredBounds)
    }

    @Test
    fun enterAndExitFullscreen_preservesWrapContentBeforeResize() {
        val tracker = FullscreenBoundsTracker()
        val initial = OverlayWindowBounds(
            x = 100,
            y = 100,
            width = WindowManager.LayoutParams.WRAP_CONTENT,
            height = WindowManager.LayoutParams.WRAP_CONTENT
        )

        tracker.enterFullscreen(initial)
        val restored = tracker.exitFullscreen()

        assertEquals(initial, restored)
    }

    @Test
    fun enterFullscreenTwice_doesNotOverwriteSavedFloatingBounds() {
        val tracker = FullscreenBoundsTracker()
        val original = OverlayWindowBounds(x = 150, y = 220, width = 700, height = 900)

        val fullscreen = tracker.enterFullscreen(original)
        tracker.enterFullscreen(fullscreen)

        val restored = tracker.exitFullscreen()

        assertEquals(original, restored)
    }

    @Test
    fun exitFullscreenWhenNotFullscreen_returnsNull() {
        val tracker = FullscreenBoundsTracker()

        assertNull(tracker.exitFullscreen())
        assertFalse(tracker.isFullscreen)
    }

    @Test
    fun reset_clearsFullscreenAndSavedBounds() {
        val tracker = FullscreenBoundsTracker()
        tracker.enterFullscreen(OverlayWindowBounds(x = 50, y = 75, width = 600, height = 800))

        tracker.reset()

        assertFalse(tracker.isFullscreen)
        assertNull(tracker.exitFullscreen())
    }
}
