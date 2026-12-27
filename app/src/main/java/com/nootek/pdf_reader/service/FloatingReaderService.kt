package com.nootek.pdf_reader.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.lifecycle.LifecycleService
import com.nootek.pdf_reader.MainActivity
import com.nootek.pdf_reader.ui.overlay.FloatingOverlayContent
import com.nootek.pdf_reader.ui.overlay.OverlayController
import com.nootek.pdf_reader.ui.overlay.PdfViewModel

import com.nootek.pdf_reader.R

class FloatingReaderService : LifecycleService() {

    private lateinit var overlayController: OverlayController
    private lateinit var pdfViewModel: PdfViewModel

    companion object {
        private const val CHANNEL_ID = "floating_reader_channel"
        private const val NOTIFICATION_ID = 1
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val EXTRA_FILE_URI = "EXTRA_FILE_URI"
    }

    override fun onCreate() {
        super.onCreate()
        overlayController = OverlayController(this)
        pdfViewModel = PdfViewModel(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val fileUriString = intent.getStringExtra(EXTRA_FILE_URI)
                fileUriString?.let { uriString ->
                    val uri = uriString.toUri()
                    pdfViewModel.loadPdf(uri)
                    
                    startForeground(NOTIFICATION_ID, createNotification())
                    overlayController.showOverlay {
                        FloatingOverlayContent(
                            viewModel = pdfViewModel,
                            onUpdateLayoutParams = { overlayController.updateLayoutParams(it) },
                            onSetFocusable = { overlayController.setFocusable(it) },
                            onSetFullscreen = { overlayController.setFullscreen(it) },
                        ) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    }
                }
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val stopIntent = Intent(this, FloatingReaderService::class.java).apply { action = ACTION_STOP }
        val stopPendingIntent = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.close_reader), stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        overlayController.onDestroy()
        super.onDestroy()
    }
}
