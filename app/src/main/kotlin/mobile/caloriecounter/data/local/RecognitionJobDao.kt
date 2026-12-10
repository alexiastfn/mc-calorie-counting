package mobile.caloriecounter.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecognitionJobDao {

    @Insert
    suspend fun insert(job: RecognitionJobEntity): Long

    @Update
    suspend fun update(job: RecognitionJobEntity)

    @Query("SELECT * FROM recognition_jobs WHERE id = :id")
    fun observeById(id: Long): Flow<RecognitionJobEntity?>

    @Query("SELECT * FROM recognition_jobs ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<RecognitionJobEntity>>
}
