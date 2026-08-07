package com.example.pdf_reader.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import com.example.pdf_reader.MainActivity
import com.example.pdf_reader.ui.overlay.FloatingOverlayContent
import com.example.pdf_reader.ui.overlay.OverlayController
import com.example.pdf_reader.ui.overlay.PdfViewModel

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
                    val uri = Uri.parse(uriString)
                    pdfViewModel.loadPdf(uri)
                    
                    startForeground(NOTIFICATION_ID, createNotification())
                    overlayController.showOverlay {
                        FloatingOverlayContent(
                            viewModel = pdfViewModel,
                            onUpdateLayoutParams = { overlayController.updateLayoutParams(it) },
                            onSetFocusable = { overlayController.setFocusable(it) },
                            onClose = {
                                stopForeground(true)
                                stopSelf()
                            }
                        )
                    }
                }
            }
            ACTION_STOP -> {
                stopForeground(true)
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
            .setContentTitle("Floating PDF Reader")
            .setContentText("Reading PDF in background")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Floating Reader Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        overlayController.onDestroy()
        super.onDestroy()
    }
}
