package mobile.caloriecounter.domain

import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime

interface MealBackupApi {
    suspend fun upsert(entries: List<BackupEntry>): BackupResult

    suspend fun delete(uuids: List<String>): BackupResult
}

data class BackupEntry(
    val uuid: String,
    val foodId: String,
    val grams: Double,
    val mealType: MealType,
    val loggedAt: LocalDateTime,
    val updatedAt: Instant,
)

data class BackupResult(
    val accepted: Set<String>,
    val rejected: Set<String> = emptySet(),
)

class BackupUnavailableException(
    message: String = "Backup is unreachable",
    cause: Throwable? = null,
) : IOException(message, cause)
