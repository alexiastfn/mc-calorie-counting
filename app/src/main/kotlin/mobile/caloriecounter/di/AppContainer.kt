package mobile.caloriecounter.di

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.google.firebase.FirebaseApp
import mobile.caloriecounter.CalorieApp
import mobile.caloriecounter.data.fake.FakeFoodRepository
import mobile.caloriecounter.data.fake.FakeMealBackupApi
import mobile.caloriecounter.data.fake.SampleData
import mobile.caloriecounter.data.local.AppDatabase
import mobile.caloriecounter.data.remote.backup.FirestoreMealBackupApi
import mobile.caloriecounter.data.repository.DataStoreSettingsRepository
import mobile.caloriecounter.data.repository.OfflineFirstMealRepository
import mobile.caloriecounter.data.seed.GenericFoods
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

    private val fakeFoods = FakeFoodRepository(
        localFoods = (SampleData.foods + GenericFoods.load(appContext)).distinctBy { it.id },
        remoteFoods = emptyList(),
        isOnline = ::isOnline,
        networkDelayMs = 800,
    )

    val foodRepository: FoodRepository = fakeFoods
    val mealRepository: MealRepository = OfflineFirstMealRepository(database.mealDao(), syncScheduler)
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository.create(appContext, database.dailyGoalDao())
    val foodRecognizer: FoodRecognizer = FakeFoodRecognizer()
    val mealBackupApi: MealBackupApi = if (FirebaseApp.getApps(appContext).isNotEmpty()) {
        FirestoreMealBackupApi.create()
    } else {
        FakeMealBackupApi()
    }

    private fun isOnline(): Boolean {
        val connectivity = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

fun CreationExtras.appContainer(): AppContainer = (this[APPLICATION_KEY] as CalorieApp).container
