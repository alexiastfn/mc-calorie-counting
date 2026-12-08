package mobile.caloriecounter.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import mobile.caloriecounter.di.appContainer
import mobile.caloriecounter.domain.Food
import mobile.caloriecounter.domain.FoodRepository
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.ui.navigation.SearchRoute
import java.time.LocalTime

enum class RefreshStatus { IDLE, SEARCHING_ONLINE, OFFLINE }

data class SearchUiState(
    val query: String = "",
    val mealType: MealType = MealType.SNACK,
    val results: List<Food> = emptyList(),
    val refreshStatus: RefreshStatus = RefreshStatus.IDLE,
)

/** Food search. Query text and meal type live in [SavedStateHandle] so they survive process death. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    initialMealType: MealType,
    private val foodRepository: FoodRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val query = savedStateHandle.getStateFlow(KEY_QUERY, "")
    private val mealType = savedStateHandle.getStateFlow(KEY_MEAL_TYPE, initialMealType)
    private val refreshStatus = MutableStateFlow(RefreshStatus.IDLE)

    // flatMapLatest: a new query cancels the previous search.
    private val results = query.flatMapLatest { foodRepository.search(it) }

    val uiState: StateFlow<SearchUiState> = combine(query, mealType, results, refreshStatus) { q, type, foods, status ->
        SearchUiState(q, type, foods, status)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState(mealType = initialMealType))

    init {
        viewModelScope.launch {
            query
                .map { it.trim() }
                .debounce(DEBOUNCE_MS)
                .distinctUntilChanged()
                .collectLatest { q -> refresh(q) }
        }
    }

    fun onQueryChange(text: String) {
        savedStateHandle[KEY_QUERY] = text
    }

    fun onMealTypeChange(type: MealType) {
        savedStateHandle[KEY_MEAL_TYPE] = type
    }

    private suspend fun refresh(q: String) {
        if (q.length < MIN_QUERY_LENGTH) {
            refreshStatus.value = RefreshStatus.IDLE
            return
        }
        refreshStatus.value = RefreshStatus.SEARCHING_ONLINE
        val result = foodRepository.refreshSearch(q)
        refreshStatus.value = if (result.isSuccess) RefreshStatus.IDLE else RefreshStatus.OFFLINE
    }

    companion object {
        private const val KEY_QUERY = "query"
        private const val KEY_MEAL_TYPE = "selected_meal_type"
        const val DEBOUNCE_MS = 400L
        private const val MIN_QUERY_LENGTH = 2

        val Factory = viewModelFactory {
            initializer {
                val handle = createSavedStateHandle()
                SearchViewModel(
                    initialMealType = handle.toRoute<SearchRoute>().mealType
                        ?: MealType.forHour(LocalTime.now().hour),
                    foodRepository = appContainer().foodRepository,
                    savedStateHandle = handle,
                )
            }
        }
    }
}
