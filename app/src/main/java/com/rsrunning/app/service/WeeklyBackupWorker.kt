package com.rsrunning.app.service

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rsrunning.app.data.AppPreferences
import com.rsrunning.app.data.RsRunningDatabase
import com.rsrunning.app.util.BackupManager
import java.util.concurrent.TimeUnit

/**
 * Optional weekly local-only auto-backup writing a versioned JSON backup into
 * a user-selected Storage Access Framework (SAF) directory URI. Zero cloud servers.
 */
class WeeklyBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        val treeUriStr = prefs.autoBackupFolderUri
        if (treeUriStr.isBlank()) return Result.success()

        return runCatching {
            val treeUri = Uri.parse(treeUriStr)
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val fileName = "RS-Running-auto-backup.json"

            // Remove old auto-backup with same name if present so the folder stays tidy
            val existingChild = runCatching {
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                applicationContext.contentResolver.query(
                    childrenUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null, null, null
                )?.use { cursor ->
                    var found: Uri? = null
                    while (cursor.moveToNext()) {
                        if (cursor.getString(1) == fileName) {
                            found = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                            break
                        }
                    }
                    found
                }
            }.getOrNull()

            val targetUri = existingChild ?: DocumentsContract.createDocument(
                applicationContext.contentResolver,
                parentDocUri,
                "application/json",
                fileName
            ) ?: return Result.retry()

            val db = RsRunningDatabase.getInstance(applicationContext)
            val ok = BackupManager.writeBackupToUri(applicationContext, targetUri, db, prefs.current)
            if (ok) Result.success() else Result.retry()
        }.getOrElse { Result.retry() }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "rs_running_weekly_local_backup"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<WeeklyBackupWorker>(7, TimeUnit.DAYS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
