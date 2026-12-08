package mobile.caloriecounter.di

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import mobile.caloriecounter.CalorieApp
import mobile.caloriecounter.data.fake.FakeFoodRepository
import mobile.caloriecounter.data.fake.FakeMealBackupApi
import mobile.caloriecounter.data.fake.FakeMealRepository
import mobile.caloriecounter.data.fake.FakeSettingsRepository
import mobile.caloriecounter.data.fake.SampleData
import mobile.caloriecounter.domain.FoodRecognizer
import mobile.caloriecounter.domain.FoodRepository
import mobile.caloriecounter.domain.MealBackupApi
import mobile.caloriecounter.domain.MealRepository
import mobile.caloriecounter.domain.SettingsRepository
import mobile.caloriecounter.recognition.FakeFoodRecognizer
import java.time.LocalDate

/**
 * Manual dependency injection: one instance per app process, created in [CalorieApp.onCreate].
 * Everything is typed by its domain interface, so swapping a fake for Room/Retrofit only changes
 * this file. In M3 this class becomes Hilt @Module(s) installed in SingletonComponent.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val today = LocalDate.now()

    private val fakeFoods = FakeFoodRepository(
        localFoods = SampleData.foods,
        remoteFoods = SampleData.remoteFoods,
        isOnline = ::isOnline,
        networkDelayMs = 800,
    )

    val foodRepository: FoodRepository = fakeFoods
    val mealRepository: MealRepository = FakeMealRepository(fakeFoods.localFoods, SampleData.meals(today))
    val settingsRepository: SettingsRepository = FakeSettingsRepository()
    val foodRecognizer: FoodRecognizer = FakeFoodRecognizer()
    val mealBackupApi: MealBackupApi = FakeMealBackupApi()

    private fun isOnline(): Boolean {
        val connectivity = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

/** Lets a ViewModel factory's `initializer { }` block reach the container: `appContainer()`. */
fun CreationExtras.appContainer(): AppContainer = (this[APPLICATION_KEY] as CalorieApp).container
