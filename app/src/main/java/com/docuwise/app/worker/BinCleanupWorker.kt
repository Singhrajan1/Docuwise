package com.docuwise.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.docuwise.app.DocuWiseApp
import com.docuwise.app.data.bin.BinManager
import java.io.File
import java.util.concurrent.TimeUnit

class BinCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val WORK_NAME = "docuwise_bin_cleanup_worker"
        const val RETENTION_DAYS = 15
    }

    override suspend fun doWork(): Result {
        return try {
            val database = DocuWiseApp.getDatabase(applicationContext)
            val binDao = database.binDao()
            val documentDao = database.documentDao()
            val binManager = BinManager(applicationContext, binDao, documentDao)

            // Cutoff: 15 days ago
            val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(RETENTION_DAYS.toLong())
            val expiredItems = binDao.getExpiredBinItems(cutoff)

            expiredItems.forEach { item ->
                binManager.permanentlyDelete(item)
            }

            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.retry()
        }
    }
}
