package mobile.caloriecounter.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        FoodItemEntity::class,
        MealEntryEntity::class,
        DailyGoalEntity::class,
        RecognitionJobEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(RoomConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun foodDao(): FoodDao

    abstract fun mealDao(): MealDao

    abstract fun dailyGoalDao(): DailyGoalDao

    abstract fun recognitionJobDao(): RecognitionJobDao

    companion object {
        const val DATABASE_NAME = "calorie_counter.db"

        fun create(context: Context): AppDatabase {
            val appContext = context.applicationContext
            return Room.databaseBuilder(appContext, AppDatabase::class.java, DATABASE_NAME)
                .addCallback(DatabaseSeed.callback(appContext))
                .build()
        }
    }
}
