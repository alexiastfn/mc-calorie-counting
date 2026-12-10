package mobile.caloriecounter.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant

enum class RecognitionJobStatus {
    QUEUED,
    RUNNING,
    SUCCEEDED,
    FAILED,
}

@Entity(tableName = "recognition_jobs")
data class RecognitionJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val imagePath: String,
    val status: RecognitionJobStatus,
    val engine: String?,
    val labels: String?,
    val confidence: Double?,
    val latencyMs: Long?,
    val createdAt: Instant,
    val entryUuid: String? = null,
    val entryUpdatedAtWhenQueued: Instant? = null,
)
