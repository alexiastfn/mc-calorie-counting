package mobile.caloriecounter.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import mobile.caloriecounter.R
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.ui.common.CircleIconButton
import mobile.caloriecounter.ui.common.IconBadge
import mobile.caloriecounter.ui.common.AppCard
import mobile.caloriecounter.ui.common.LetterAvatar
import mobile.caloriecounter.ui.common.MacroBar
import mobile.caloriecounter.ui.common.PrimaryButton
import mobile.caloriecounter.ui.common.ProgressRing
import mobile.caloriecounter.ui.common.ScreenHeader
import mobile.caloriecounter.ui.common.SectionTitle
import mobile.caloriecounter.ui.common.SyncBadge
import mobile.caloriecounter.ui.common.formatKcal
import mobile.caloriecounter.ui.common.rememberNotificationPermission
import mobile.caloriecounter.ui.common.label
import mobile.caloriecounter.ui.theme.AppColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Stateful entry point: gets the ViewModel and hands plain state + callbacks to [TodayContent]. */
@Composable
fun TodayScreen(
    onMealClick: (Long) -> Unit,
    onSearchClick: () -> Unit,
    onPhotoClick: () -> Unit,
    viewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notifications = rememberNotificationPermission { viewModel.onNotificationPromptAnswered() }
    TodayContent(
        state = state,
        onMealClick = onMealClick,
        onSearchClick = onSearchClick,
        onPhotoClick = onPhotoClick,
        showNotificationRationale = state.askForNotifications && !notifications.enabled,
        onAllowNotifications = notifications.request,
        onDismissNotifications = viewModel::onNotificationPromptAnswered,
    )
}

@Composable
fun TodayContent(
    state: TodayUiState,
    onMealClick: (Long) -> Unit,
    onSearchClick: () -> Unit,
    onPhotoClick: () -> Unit,
    modifier: Modifier = Modifier,
    showNotificationRationale: Boolean = false,
    onAllowNotifications: () -> Unit = {},
    onDismissNotifications: () -> Unit = {},
) {
    val isToday = state.date == LocalDate.now()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = if (isToday) "Today" else state.date.format(DateTimeFormatter.ofPattern("EEE, MMM d")),
                subtitle = if (isToday) greeting() else state.date.year.toString(),
                action = {
                    CircleIconButton(
                        icon = R.drawable.ic_camera,
                        contentDescription = "Add from photo",
                        onClick = onPhotoClick,
                    )
                },
            )
        }
        item { SummaryCard(state) }
        if (showNotificationRationale) {
            item(key = "notification_rationale") {
                NotificationRationaleCard(onAllow = onAllowNotifications, onDismiss = onDismissNotifications)
            }
        }
        item {
            SectionTitle("Daily meals") {
                Row(
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onSearchClick).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        tint = AppColors.Lime,
                        modifier = Modifier.size(16.dp),
                    )
                    Text("Add food", style = MaterialTheme.typography.labelLarge, color = AppColors.Lime)
                }
            }
        }
        if (!state.isLoading && state.mealsByType.isEmpty()) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Text("No meals logged yet.", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Search a food or scan a photo to log your first meal.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                    )
                    PrimaryButton("Add food", onClick = onSearchClick)
                }
            }
        }
        MealType.entries.forEach { type ->
            val rows = state.mealsByType[type].orEmpty()
            if (rows.isNotEmpty()) {
                item(key = type.name) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(type.label(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(
                            formatKcal(rows.sumOf { it.kcal ?: 0.0 }),
                            style = MaterialTheme.typography.labelMedium,
                            color = AppColors.TextSecondary,
                        )
                    }
                }
                items(rows, key = { it.entryId }) { row ->
                    MealRowItem(row, accent = type.accent(), onClick = { onMealClick(row.entryId) })
                }
            }
        }
    }
}

@Composable
private fun NotificationRationaleCard(onAllow: () -> Unit, onDismiss: () -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(R.drawable.ic_bell, AppColors.Purple)
            Text("Know when your meals are backed up", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            "Your meals are saved on this phone and backed up in the background. " +
                "Allow notifications to get a short \"meals backed up\" message when that happens. " +
                "Everything keeps working if you say no, and you can change it later in Settings.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 10.dp, bottom = 14.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            TextButton(onClick = onDismiss) { Text("Not now", color = AppColors.TextSecondary) }
            PrimaryButton("Allow", onClick = onAllow)
        }
    }
}

@Composable
private fun SummaryCard(state: TodayUiState) {
    val progress = if (state.goalKcal > 0) (state.totalKcal / state.goalKcal).toFloat() else 0f
    val proteinKcal = state.totalProtein * 4
    val carbsKcal = state.totalCarbs * 4
    val fatKcal = state.totalFat * 9
    val macroKcal = (proteinKcal + carbsKcal + fatKcal).takeIf { it > 0 } ?: 1.0
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            ProgressRing(
                progress = progress,
                colors = if (state.goalExceeded) listOf(AppColors.Red, AppColors.Purple) else listOf(AppColors.Green, AppColors.Lime),
                modifier = Modifier.size(150.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painterResource(R.drawable.ic_flame),
                        contentDescription = null,
                        tint = if (state.goalExceeded) AppColors.Red else AppColors.Lime,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "${state.totalKcal.roundToInt()}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = if (state.goalExceeded) AppColors.Red else AppColors.TextPrimary,
                    )
                    Text("/ ${state.goalKcal} kcal", style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                MacroBar("Protein", state.totalProtein, (proteinKcal / macroKcal).toFloat(), AppColors.Lime)
                MacroBar("Carbs", state.totalCarbs, (carbsKcal / macroKcal).toFloat(), AppColors.Green)
                MacroBar("Fats", state.totalFat, (fatKcal / macroKcal).toFloat(), AppColors.Purple)
            }
        }
        val remaining = state.goalKcal - state.totalKcal.roundToInt()
        Text(
            text = when {
                state.goalExceeded -> "Daily goal exceeded"
                state.goalKcal > 0 -> "$remaining kcal left today"
                else -> ""
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (state.goalExceeded) AppColors.Red else AppColors.TextSecondary,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

@Composable
private fun MealRowItem(row: MealRow, accent: Color, onClick: () -> Unit) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LetterAvatar(row.foodName, accent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    row.foodName,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${row.grams.roundToInt()} g", style = MaterialTheme.typography.bodySmall)
                    SyncBadge(row.syncState)
                }
            }
            Text(
                if (row.kcal == null) "incomplete" else formatKcal(row.kcal),
                style = MaterialTheme.typography.titleSmall,
                color = if (row.kcal == null) AppColors.Purple else AppColors.TextPrimary,
            )
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = AppColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun MealType.accent(): Color = when (this) {
    MealType.BREAKFAST -> AppColors.Lime
    MealType.LUNCH -> AppColors.Green
    MealType.DINNER -> AppColors.Purple
    MealType.SNACK -> AppColors.TextPrimary
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}
