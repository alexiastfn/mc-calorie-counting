package mobile.caloriecounter.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import mobile.caloriecounter.R
import mobile.caloriecounter.domain.Food
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.ui.common.AppTextField
import mobile.caloriecounter.ui.common.FoodImage
import mobile.caloriecounter.ui.common.AppCard
import mobile.caloriecounter.ui.common.LetterAvatar
import mobile.caloriecounter.ui.common.MealTypeChips
import mobile.caloriecounter.ui.common.Pill
import mobile.caloriecounter.ui.common.ScreenHeader
import mobile.caloriecounter.ui.common.formatKcal
import mobile.caloriecounter.ui.theme.AppColors

@Composable
fun SearchScreen(
    onFoodClick: (foodId: String, mealType: MealType) -> Unit,
    onBack: () -> Unit,
    viewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SearchContent(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onMealTypeChange = viewModel::onMealTypeChange,
        onFoodClick = { foodId -> onFoodClick(foodId, state.mealType) },
        onBack = onBack,
    )
}

@Composable
fun SearchContent(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onFoodClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.padding(start = 20.dp, top = 12.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader(title = "Add food", onBack = onBack)
        AppTextField(
            value = state.query,
            onValueChange = onQueryChange,
            label = "Search food or brand",
            leadingIcon = R.drawable.ic_search,
            modifier = Modifier.fillMaxWidth(),
        )
        MealTypeChips(selected = state.mealType, onSelect = onMealTypeChange)
        RefreshStatusLine(state.refreshStatus)
        if (state.results.isEmpty()) {
            val message = when (state.refreshStatus) {
                RefreshStatus.SEARCHING_ONLINE -> "Nothing saved yet, searching online…"
                RefreshStatus.OFFLINE -> "No saved foods match, and you are offline."
                RefreshStatus.IDLE -> "No matching foods"
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.results, key = { it.id }) { food ->
                    FoodRow(food, onClick = { onFoodClick(food.id) })
                }
            }
        }
    }
}

@Composable
private fun RefreshStatusLine(status: RefreshStatus) {
    when (status) {
        RefreshStatus.IDLE -> Unit
        RefreshStatus.SEARCHING_ONLINE -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                color = AppColors.Lime,
                trackColor = AppColors.CardRaised,
            )
            Text("Searching Open Food Facts…", style = MaterialTheme.typography.bodySmall)
        }
        RefreshStatus.OFFLINE -> Pill("Offline: showing saved foods only.", accent = AppColors.Red)
    }
}

@Composable
private fun FoodRow(food: Food, onClick: () -> Unit) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (food.imageUrl != null) {
                FoodImage(food.imageUrl, food.name, size = 52.dp)
            } else {
                LetterAvatar(food.name, AppColors.Green, size = 52.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(food.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                food.brand?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
            }
            if (food.kcalPer100g == null) {
                Pill("incomplete", accent = AppColors.Purple)
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatKcal(food.kcalPer100g), style = MaterialTheme.typography.titleSmall, color = AppColors.Lime)
                    Text("/100 g", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
