package mobile.caloriecounter.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.google.firebase.FirebaseApp
import mobile.caloriecounter.CalorieApp
import mobile.caloriecounter.data.fake.FakeMealBackupApi
import mobile.caloriecounter.data.local.AppDatabase
import mobile.caloriecounter.data.remote.backup.FirestoreMealBackupApi
import mobile.caloriecounter.data.remote.off.OpenFoodFactsClient
import mobile.caloriecounter.data.remote.off.OpenFoodFactsDataSource
import mobile.caloriecounter.data.repository.DataStoreSettingsRepository
import mobile.caloriecounter.data.repository.OfflineFirstFoodRepository
import mobile.caloriecounter.data.repository.OfflineFirstMealRepository
import mobile.caloriecounter.data.sync.SyncScheduler
import mobile.caloriecounter.data.sync.WorkManagerSyncScheduler
import mobile.caloriecounter.domain.FoodRecognizer
import mobile.caloriecounter.domain.FoodRepository
import mobile.caloriecounter.domain.MealBackupApi
import mobile.caloriecounter.domain.MealRepository
import mobile.caloriecounter.domain.SettingsRepository
import mobile.caloriecounter.recognition.FakeFoodRecognizer

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase = AppDatabase.create(appContext)
    val syncScheduler: SyncScheduler = WorkManagerSyncScheduler(appContext)

    val foodRepository: FoodRepository = OfflineFirstFoodRepository(
        foodDao = database.foodDao(),
        openFoodFacts = OpenFoodFactsDataSource(OpenFoodFactsClient.create()),
    )
    val mealRepository: MealRepository = OfflineFirstMealRepository(database.mealDao(), syncScheduler)
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository.create(appContext, database.dailyGoalDao())
    val foodRecognizer: FoodRecognizer = FakeFoodRecognizer()
    val mealBackupApi: MealBackupApi = if (FirebaseApp.getApps(appContext).isNotEmpty()) {
        FirestoreMealBackupApi.create()
    } else {
        FakeMealBackupApi()
    }
}

fun CreationExtras.appContainer(): AppContainer = (this[APPLICATION_KEY] as CalorieApp).container
