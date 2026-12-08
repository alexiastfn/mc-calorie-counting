package mobile.caloriecounter.data.fake

import mobile.caloriecounter.domain.BackupEntry
import mobile.caloriecounter.domain.BackupResult
import mobile.caloriecounter.domain.BackupUnavailableException
import mobile.caloriecounter.domain.MealBackupApi

class FakeMealBackupApi(
    var isAvailable: Boolean = true,
    var rejectedUuids: Set<String> = emptySet(),
) : MealBackupApi {

    private val stored = mutableMapOf<String, BackupEntry>()

    val entries: Map<String, BackupEntry> get() = stored.toMap()

    var upsertCalls = 0
        private set
    var deleteCalls = 0
        private set

    override suspend fun upsert(entries: List<BackupEntry>): BackupResult {
        upsertCalls++
        if (!isAvailable) throw BackupUnavailableException()
        val (rejected, accepted) = entries.partition { it.uuid in rejectedUuids }
        accepted.forEach { entry ->
            val current = stored[entry.uuid]
            if (current == null || !current.updatedAt.isAfter(entry.updatedAt)) stored[entry.uuid] = entry
        }
        return BackupResult(
            accepted = accepted.map { it.uuid }.toSet(),
            rejected = rejected.map { it.uuid }.toSet(),
        )
    }

    override suspend fun delete(uuids: List<String>): BackupResult {
        deleteCalls++
        if (!isAvailable) throw BackupUnavailableException()
        val (rejected, accepted) = uuids.partition { it in rejectedUuids }
        accepted.forEach { stored.remove(it) }
        return BackupResult(accepted = accepted.toSet(), rejected = rejected.toSet())
    }
}
