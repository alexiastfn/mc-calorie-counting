package mobile.caloriecounter.ui.search

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mobile.caloriecounter.data.fake.FakeFoodRepository
import mobile.caloriecounter.domain.Food
import mobile.caloriecounter.domain.FoodRepository
import mobile.caloriecounter.domain.MealType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val nutella = Food("n1", "Nutella", "Ferrero", 539.0, null, null, null, null)
    private val apple = Food("a1", "Apple", null, 52.0, null, null, null, null)

    private class RecordingFoodRepository(
        private val delegate: FakeFoodRepository,
        var failRefresh: Boolean = false,
    ) : FoodRepository by delegate {
        val refreshCalls = mutableListOf<String>()

        override suspend fun refreshSearch(query: String): Result<Unit> {
            refreshCalls += query
            return if (failRefresh) Result.failure(IOException("offline")) else delegate.refreshSearch(query)
        }
    }

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        repository: FoodRepository,
        handle: SavedStateHandle = SavedStateHandle(),
    ): SearchViewModel {
        val viewModel = SearchViewModel(MealType.LUNCH, repository, handle)
        backgroundScope.launch { viewModel.uiState.collect {} }
        runCurrent()
        return viewModel
    }

    @Test
    fun `local results show at once, before any network request`() = runTest {
        val repo = RecordingFoodRepository(FakeFoodRepository(listOf(nutella, apple)))
        val viewModel = viewModel(repo)

        viewModel.onQueryChange("nut")
        runCurrent()

        assertEquals(listOf(nutella), viewModel.uiState.value.results)
        assertTrue(repo.refreshCalls.isEmpty())
    }

    @Test
    fun `typing quickly sends one refresh, after the pause`() = runTest {
        val repo = RecordingFoodRepository(FakeFoodRepository(emptyList()))
        val viewModel = viewModel(repo)

        for (text in listOf("a", "ap", "app", "appl", "apple")) {
            viewModel.onQueryChange(text)
            advanceTimeBy(100)
        }
        assertTrue(repo.refreshCalls.isEmpty())

        advanceTimeBy(SearchViewModel.DEBOUNCE_MS)
        runCurrent()
        assertEquals(listOf("apple"), repo.refreshCalls)
    }

    @Test
    fun `refreshed foods reach the screen through the local store`() = runTest {
        val fake = FakeFoodRepository(localFoods = listOf(nutella), remoteFoods = listOf(apple))
        val viewModel = viewModel(fake)

        viewModel.onQueryChange("apple")
        runCurrent()
        assertTrue(viewModel.uiState.value.results.isEmpty())

        advanceTimeBy(SearchViewModel.DEBOUNCE_MS + 1)
        runCurrent()
        assertEquals(listOf(apple), viewModel.uiState.value.results)
        assertEquals(RefreshStatus.IDLE, viewModel.uiState.value.refreshStatus)
    }

    @Test
    fun `a failed refresh keeps the saved results and shows offline`() = runTest {
        val repo = RecordingFoodRepository(FakeFoodRepository(listOf(nutella)), failRefresh = true)
        val viewModel = viewModel(repo)

        viewModel.onQueryChange("nutella")
        advanceTimeBy(SearchViewModel.DEBOUNCE_MS + 1)
        runCurrent()

        assertEquals(listOf(nutella), viewModel.uiState.value.results)
        assertEquals(RefreshStatus.OFFLINE, viewModel.uiState.value.refreshStatus)
    }

    @Test
    fun `query and meal type are restored from SavedStateHandle`() = runTest {
        val handle = SavedStateHandle(mapOf("query" to "nut", "selected_meal_type" to MealType.DINNER))
        val viewModel = viewModel(RecordingFoodRepository(FakeFoodRepository(listOf(nutella, apple))), handle)

        val state = viewModel.uiState.value
        assertEquals("nut", state.query)
        assertEquals(MealType.DINNER, state.mealType)
        assertEquals(listOf(nutella), state.results)
    }
}
