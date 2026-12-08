package mobile.caloriecounter.data.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import mobile.caloriecounter.domain.DaySummary
import mobile.caloriecounter.domain.Food
import mobile.caloriecounter.domain.MealEntry
import mobile.caloriecounter.domain.MealRepository
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.MealWithFood
import mobile.caloriecounter.domain.NutritionCalculator
import mobile.caloriecounter.domain.SyncState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * In-memory [MealRepository]. Everything here is lost when the process dies; that is exactly
 * the gap Room closes in M2 (the UI then observes Room instead of this StateFlow).
 */
class FakeMealRepository(
    private val foods: Flow<List<Food>>,
    initialEntries: List<MealEntry> = emptyList(),
    private val now: () -> LocalDateTime = LocalDateTime::now,
) : MealRepository {

    constructor(foods: List<Food>, now: () -> LocalDateTime = LocalDateTime::now) :
        this(flowOf(foods), emptyList(), now)

    private val entries = MutableStateFlow(initialEntries)
    private val nextId = AtomicLong((initialEntries.maxOfOrNull { it.id } ?: 0) + 1)

    override fun observeDay(date: LocalDate): Flow<List<MealWithFood>> = joined().map { list ->
        list.filter { it.entry.loggedAt.toLocalDate() == date }.sortedBy { it.entry.loggedAt }
    }

    override fun observeEntry(id: Long): Flow<MealWithFood?> = joined().map { list ->
        list.find { it.entry.id == id }
    }

    override fun observeHistory(): Flow<List<DaySummary>> = joined().map { list ->
        list
            .groupBy { it.entry.loggedAt.toLocalDate() }
            .map { (date, meals) -> DaySummary(date, NutritionCalculator.totalKcal(meals), meals.size) }
            .sortedByDescending { it.date }
    }

    override suspend fun log(foodId: String, grams: Double, mealType: MealType): Long {
        val id = nextId.getAndIncrement()
        val entry = MealEntry(
            id = id,
            uuid = UUID.randomUUID().toString(),
            foodId = foodId,
            grams = grams,
            mealType = mealType,
            loggedAt = now(),
            updatedAt = Instant.now(),
            syncState = SyncState.PENDING,
        )
        entries.update { it + entry }
        return id
    }

    override suspend fun update(entry: MealEntry) {
        entries.update { list -> list.map { if (it.id == entry.id) entry else it } }
    }

    override suspend fun delete(id: Long) {
        entries.update { list -> list.filterNot { it.id == id } }
    }

    private fun joined(): Flow<List<MealWithFood>> = combine(entries, foods) { list, allFoods ->
        val byId = allFoods.associateBy { it.id }
        list.mapNotNull { entry -> byId[entry.foodId]?.let { MealWithFood(entry, it) } }
    }
}
