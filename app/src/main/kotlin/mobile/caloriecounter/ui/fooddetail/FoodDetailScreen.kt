package mobile.caloriecounter.ui.fooddetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import mobile.caloriecounter.domain.Food
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.Nutrients
import mobile.caloriecounter.ui.common.AppTextField
import mobile.caloriecounter.ui.common.FoodImage
import mobile.caloriecounter.ui.common.AppCard
import mobile.caloriecounter.ui.common.LetterAvatar
import mobile.caloriecounter.ui.common.MealTypeChips
import mobile.caloriecounter.ui.common.PrimaryButton
import mobile.caloriecounter.ui.common.ScreenHeader
import mobile.caloriecounter.ui.common.SectionTitle
import mobile.caloriecounter.ui.common.formatKcal
import mobile.caloriecounter.ui.theme.AppColors
import kotlin.math.roundToInt

@Composable
fun FoodDetailScreen(
    onLogged: () -> Unit,
    onBack: () -> Unit,
    viewModel: FoodDetailViewModel = viewModel(factory = FoodDetailViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isLogged) { if (state.isLogged) onLogged() }
    FoodDetailContent(
        state = state,
        onGramsChange = viewModel::onGramsChange,
        onMealTypeChange = viewModel::onMealTypeChange,
        onLog = viewModel::onLog,
        onBack = onBack,
    )
}

@Composable
fun FoodDetailContent(
    state: FoodDetailUiState,
    onGramsChange: (String) -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onLog: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader(title = "Food details", onBack = onBack)
        val food = state.food
        when {
            state.isLoading -> Text("Loading…", color = AppColors.TextSecondary)
            state.notFound || food == null -> Text("Food not found.", color = AppColors.TextSecondary)
            else -> {
                if (food.imageUrl != null) {
                    Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(28.dp))) {
                        FoodImage(
                            food.imageUrl,
                            food.name,
                            size = 200.dp,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, AppColors.Background.copy(alpha = 0.9f)))),
                        )
                        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                            Text(food.name, style = MaterialTheme.typography.headlineSmall)
                            food.brand?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary) }
                        }
                    }
                } else {
                    AppCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            LetterAvatar(food.name, AppColors.Green, size = 64.dp)
                            Column {
                                Text(food.name, style = MaterialTheme.typography.headlineSmall)
                                food.brand?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary) }
                            }
                        }
                    }
                }
                Per100g(food)
                AppTextField(
                    value = state.gramsText,
                    onValueChange = onGramsChange,
                    label = "Grams",
                    isError = state.portion == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                MealTypeChips(selected = state.mealType, onSelect = onMealTypeChange)
                state.portion?.let { PortionSummary(it) }
                PrimaryButton("Log", onClick = onLog, enabled = state.canLog, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Per100g(food: Food) {
    if (food.kcalPer100g == null) {
        AppCard(Modifier.fillMaxWidth()) {
            Text("Nutrition data incomplete for this product.", style = MaterialTheme.typography.titleSmall, color = AppColors.Purple)
            Text(
                "You can still log it; it counts as 0 kcal in your daily total until the data is fixed.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    SectionTitle("Per 100 g")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NutrientTile("Calories", formatKcal(food.kcalPer100g), AppColors.TextPrimary, Modifier.weight(1f))
        NutrientTile("Protein", g(food.proteinPer100g), AppColors.Lime, Modifier.weight(1f))
        NutrientTile("Carbs", g(food.carbsPer100g), AppColors.Green, Modifier.weight(1f))
        NutrientTile("Fats", g(food.fatPer100g), AppColors.Purple, Modifier.weight(1f))
    }
}

@Composable
private fun NutrientTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    AppCard(modifier, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
        Text(value, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun PortionSummary(portion: Nutrients) {
    AppCard(Modifier.fillMaxWidth()) {
        Text("This portion", style = MaterialTheme.typography.bodySmall)
        Text(formatKcal(portion.kcal), style = MaterialTheme.typography.headlineLarge, color = AppColors.Lime)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("P ${g(portion.protein)}", color = AppColors.Lime, style = MaterialTheme.typography.labelLarge)
            Text("C ${g(portion.carbs)}", color = AppColors.Green, style = MaterialTheme.typography.labelLarge)
            Text("F ${g(portion.fat)}", color = AppColors.Purple, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun g(value: Double?): String = if (value == null) "?" else "${value.roundToInt()} g"
