package mobile.caloriecounter.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import mobile.caloriecounter.data.fake.SampleData
import mobile.caloriecounter.data.seed.GenericFoods
import java.time.Instant

object DatabaseSeed {

    fun seedFoods(context: Context, now: Instant = Instant.now()): List<FoodItemEntity> {
        val sample = SampleData.foods.map { food ->
            val source = if (food.id.startsWith("manual-")) FoodSource.MANUAL else FoodSource.OFF
            food.toEntity(source = source, lastFetchedAt = now)
        }
        val generic = GenericFoods.load(context).map { food ->
            food.toEntity(source = FoodSource.MANUAL, lastFetchedAt = now)
        }
        return (sample + generic).distinctBy { it.id }
    }

    fun insertFoods(db: SupportSQLiteDatabase, foods: List<FoodItemEntity>) {
        db.beginTransaction()
        try {
            foods.forEach { food ->
                val values = ContentValues().apply {
                    put("id", food.id)
                    put("name", food.name)
                    if (food.brand != null) put("brand", food.brand) else putNull("brand")
                    if (food.kcalPer100g != null) put("kcalPer100g", food.kcalPer100g) else putNull("kcalPer100g")
                    if (food.proteinPer100g != null) put("proteinPer100g", food.proteinPer100g) else putNull("proteinPer100g")
                    if (food.carbsPer100g != null) put("carbsPer100g", food.carbsPer100g) else putNull("carbsPer100g")
                    if (food.fatPer100g != null) put("fatPer100g", food.fatPer100g) else putNull("fatPer100g")
                    if (food.imageUrl != null) put("imageUrl", food.imageUrl) else putNull("imageUrl")
                    put("source", food.source.name)
                    put("lastFetchedAt", food.lastFetchedAt.toEpochMilli())
                }
                db.insert("food_items", SQLiteDatabase.CONFLICT_IGNORE, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun callback(context: Context, now: () -> Instant = Instant::now): RoomDatabase.Callback {
        val appContext = context.applicationContext
        return object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                insertFoods(db, seedFoods(appContext, now()))
            }
        }
    }
}
