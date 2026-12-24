package com.ahmed.expensetracker.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ahmed.expensetracker.data.AppDatabase
import com.ahmed.expensetracker.data.Repository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Weekly local backup: writes the JSON export to
 * filesDir/backups/expense-tracker-backup-yyyyMMdd.json and keeps
 * only the newest [MAX_BACKUPS] files. Fully local, no network.
 */
class BackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val context = applicationContext
            val json = Repository(AppDatabase.get(context).dao()).exportJson()

            val backupDir = File(context.filesDir, "backups")
            if (!backupDir.exists()) backupDir.mkdirs()

            val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            val target = File(backupDir, "$FILE_PREFIX$datePart.json")
            target.writeText(json)

            pruneOldBackups(backupDir)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun pruneOldBackups(backupDir: File) {
        val backups = backupDir.listFiles { file ->
            file.isFile && file.name.startsWith(FILE_PREFIX) && file.name.endsWith(".json")
        }?.sortedByDescending { it.name } ?: return
        // Filenames carry yyyyMMdd, so name order == date order.
        backups.drop(MAX_BACKUPS).forEach { it.delete() }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "weekly_local_backup"
        private const val FILE_PREFIX = "expense-tracker-backup-"
        private const val MAX_BACKUPS = 3

        fun backupDir(context: Context): File =
            File(context.filesDir, "backups").apply { if (!exists()) mkdirs() }

        /** قائمة النسخ المحلية الأوتوماتيك مرتبة من الأحدث للأقدم. */
        fun listBackups(context: Context): List<File> =
            backupDir(context).listFiles { file ->
                file.isFile && file.name.startsWith(FILE_PREFIX) && file.name.endsWith(".json")
            }?.sortedByDescending { it.name } ?: emptyList()

        /** إنشاء نسخة محلية فورية الآن وتنظيف القديم. */
        suspend fun createBackupNow(context: Context): File {
            val json = Repository(AppDatabase.get(context).dao()).exportJson()
            val dir = backupDir(context)
            val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            val target = File(dir, "$FILE_PREFIX$datePart.json")
            target.writeText(json)
            val backups = dir.listFiles { file ->
                file.isFile && file.name.startsWith(FILE_PREFIX) && file.name.endsWith(".json")
            }?.sortedByDescending { it.name } ?: emptyList()
            backups.drop(MAX_BACKUPS).forEach { it.delete() }
            return target
        }

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<BackupWorker>(
                7, TimeUnit.DAYS,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
