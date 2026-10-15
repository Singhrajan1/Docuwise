package com.docuwise.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.docuwise.app.data.local.DocuWiseDatabase
import com.docuwise.app.worker.BinCleanupWorker
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.TimeUnit

class DocuWiseApp : Application() {

    companion object {
        const val SCAN_NOTIFICATION_CHANNEL_ID = "docuwise_scan_channel"
        const val TAG = "DocuWiseApp"

        @Volatile
        var instance: DocuWiseApp? = null
            private set

        fun getDatabase(context: Context): DocuWiseDatabase {
            return DocuWiseDatabase.getDatabase(context.applicationContext)
        }
    }

    val database: DocuWiseDatabase by lazy {
        DocuWiseDatabase.getDatabase(this)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Install Global Crash Logger
        setupCrashHandler()

        // Safely Initialize PDFBox for Android
        try {
            PDFBoxResourceLoader.init(applicationContext)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to initialize PDFBoxResourceLoader", e)
        }

        // Create Notification Channel for Scanning Foreground Service
        try {
            createNotificationChannel()
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to create NotificationChannel", e)
        }

        // Schedule periodic 15-day Bin Cleanup Worker
        try {
            scheduleBinCleanupWorker()
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to schedule BinCleanupWorker", e)
        }
    }

    private fun setupCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val stackTrace = sw.toString()
                Log.e(TAG, "FATAL CRASH on thread ${thread.name}:\n$stackTrace")

                val crashFile = File(filesDir, "last_crash.txt")
                crashFile.writeText("Thread: ${thread.name}\nTime: ${System.currentTimeMillis()}\nError: ${throwable.message}\n\n$stackTrace")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to write crash log", e)
            } finally {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                SCAN_NOTIFICATION_CHANNEL_ID,
                getString(R.string.scan_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.scan_notification_desc)
                setShowBadge(false)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun scheduleBinCleanupWorker() {
        val cleanupRequest = PeriodicWorkRequestBuilder<BinCleanupWorker>(
            1, TimeUnit.DAYS
        ).build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            BinCleanupWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            cleanupRequest
        )
    }
}
