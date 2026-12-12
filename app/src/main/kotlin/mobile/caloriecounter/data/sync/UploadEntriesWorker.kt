package mobile.caloriecounter.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import mobile.caloriecounter.CalorieApp
import mobile.caloriecounter.data.local.MealDao
import mobile.caloriecounter.data.local.MealEntryEntity
import mobile.caloriecounter.domain.BackupEntry
import mobile.caloriecounter.domain.BackupUnavailableException
import mobile.caloriecounter.domain.MealBackupApi

class UploadEntriesWorker(
    appContext: Context,
    params: WorkerParameters,
    private val mealDao: MealDao,
    private val backupApi: MealBackupApi,
    private val onBackedUp: (Int) -> Unit = { count -> SyncNotifications.notifyBackedUp(appContext, count) },
) : CoroutineWorker(appContext, params) {

    constructor(appContext: Context, params: WorkerParameters) : this(
        appContext = appContext,
        params = params,
        mealDao = (appContext as CalorieApp).container.database.mealDao(),
        backupApi = appContext.container.mealBackupApi,
    )

    override suspend fun doWork(): Result {
        val pending = mealDao.pendingEntries()
        if (pending.isEmpty()) return Result.success()

        val (toDelete, toUpsert) = pending.partition { it.deleted }
        var syncedCount = 0

        try {
            for (chunk in toUpsert.chunked(MAX_BATCH_SIZE)) {
                val result = backupApi.upsert(chunk.map { it.toBackupEntry() })
                if (result.accepted.isNotEmpty()) {
                    mealDao.markSynced(result.accepted.toList())
                    syncedCount += result.accepted.size
                }
                if (result.rejected.isNotEmpty()) {
                    mealDao.markFailed(result.rejected.toList())
                }
            }

            for (chunk in toDelete.chunked(MAX_BATCH_SIZE)) {
                val result = backupApi.delete(chunk.map { it.uuid })
                if (result.accepted.isNotEmpty()) {
                    mealDao.markSynced(result.accepted.toList())
                    syncedCount += result.accepted.size
                }
                if (result.rejected.isNotEmpty()) {
                    mealDao.markFailed(result.rejected.toList())
                }
            }
        } catch (_: BackupUnavailableException) {
            mealDao.purgeSyncedTombstones()
            return Result.retry()
        }

        mealDao.purgeSyncedTombstones()
        if (syncedCount > 0) {
            onBackedUp(syncedCount)
        }
        return Result.success()
    }

    private fun MealEntryEntity.toBackupEntry(): BackupEntry = BackupEntry(
        uuid = uuid,
        foodId = foodId,
        grams = grams,
        mealType = mealType,
        loggedAt = loggedAt,
        updatedAt = updatedAt,
    )

    companion object {
        const val MAX_BATCH_SIZE = 500
    }
}
