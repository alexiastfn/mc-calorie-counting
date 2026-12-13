package mobile.caloriecounter.ui.mealdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import mobile.caloriecounter.R
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.SyncState
import mobile.caloriecounter.ui.common.AppTextField
import mobile.caloriecounter.ui.common.FoodImage
import mobile.caloriecounter.ui.common.AppCard
import mobile.caloriecounter.ui.common.LetterAvatar
import mobile.caloriecounter.ui.common.MealTypeChips
import mobile.caloriecounter.ui.common.PrimaryButton
import mobile.caloriecounter.ui.common.ScreenHeader
import mobile.caloriecounter.ui.common.SecondaryButton
import mobile.caloriecounter.ui.common.SyncBadge
import mobile.caloriecounter.ui.common.formatKcal
import mobile.caloriecounter.ui.theme.AppColors

@Composable
fun MealDetailScreen(
    onDone: () -> Unit,
    viewModel: MealDetailViewModel = viewModel(factory = MealDetailViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Navigation is a side effect of state: once saved/deleted, leave the screen.
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    MealDetailContent(
        state = state,
        onGramsChange = viewModel::onGramsChange,
        onMealTypeChange = viewModel::onMealTypeChange,
        onSave = viewModel::onSave,
        onDelete = viewModel::onDelete,
        onBack = onDone,
    )
}

@Composable
fun MealDetailContent(
    state: MealDetailUiState,
    onGramsChange: (String) -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader(title = "Edit meal", onBack = onBack)
        when {
            state.isLoading -> Text("Loading…", color = AppColors.TextSecondary)
            // In M1 the fakes are in memory, so an entry logged before process death is gone.
            state.notFound -> Text("This meal no longer exists.", color = AppColors.TextSecondary)
            else -> {
                AppCard(Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.imageUrl != null) {
                            FoodImage(state.imageUrl, state.foodName, size = 72.dp)
                        } else {
                            LetterAvatar(state.foodName, AppColors.Green, size = 72.dp)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(state.foodName, style = MaterialTheme.typography.titleLarge)
                            Text(formatKcal(state.kcal), style = MaterialTheme.typography.headlineSmall, color = AppColors.Lime)
                        }
                    }
                }
                AppTextField(
                    value = state.gramsText,
                    onValueChange = onGramsChange,
                    label = "Grams",
                    isError = !state.canSave,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                MealTypeChips(selected = state.mealType, onSelect = onMealTypeChange)
                SyncStatus(state.syncState)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrimaryButton("Save", onClick = onSave, enabled = state.canSave, modifier = Modifier.weight(1f))
                    SecondaryButton(
                        "Delete",
                        onClick = onDelete,
                        accent = AppColors.Red,
                        icon = R.drawable.ic_delete,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncStatus(syncState: SyncState) {
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SyncBadge(syncState)
            Text(
                when (syncState) {
                    SyncState.PENDING -> "Saved on this phone; it will be backed up when online."
                    SyncState.SYNCED -> "Saved on this phone and backed up."
                    SyncState.FAILED -> "Saved on this phone, but the backup rejected it."
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
