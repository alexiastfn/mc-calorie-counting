package mobile.caloriecounter.data.local

import androidx.room.TypeConverter
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.SyncState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class RoomConverters {

    @TypeConverter
    fun fromInstant(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun toInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun fromLocalDateTime(value: LocalDateTime?): String? = value?.format(LOCAL_DATE_TIME_FORMAT)

    @TypeConverter
    fun toLocalDateTime(value: String?): LocalDateTime? = value?.let(LocalDateTime::parse)

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun fromMealType(value: MealType?): String? = value?.name

    @TypeConverter
    fun toMealType(value: String?): MealType? = value?.let(MealType::valueOf)

    @TypeConverter
    fun fromSyncState(value: SyncState?): String? = value?.name

    @TypeConverter
    fun toSyncState(value: String?): SyncState? = value?.let(SyncState::valueOf)

    @TypeConverter
    fun fromFoodSource(value: FoodSource?): String? = value?.name

    @TypeConverter
    fun toFoodSource(value: String?): FoodSource? = value?.let(FoodSource::valueOf)

    @TypeConverter
    fun fromRecognitionJobStatus(value: RecognitionJobStatus?): String? = value?.name

    @TypeConverter
    fun toRecognitionJobStatus(value: String?): RecognitionJobStatus? =
        value?.let(RecognitionJobStatus::valueOf)

    companion object {
        internal val LOCAL_DATE_TIME_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSSSSS", Locale.US)
    }
}
