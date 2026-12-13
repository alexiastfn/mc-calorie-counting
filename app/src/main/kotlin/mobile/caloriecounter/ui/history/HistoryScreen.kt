package mobile.caloriecounter.ui.history

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import mobile.caloriecounter.domain.DaySummary
import mobile.caloriecounter.ui.common.AppCard
import mobile.caloriecounter.ui.common.Pill
import mobile.caloriecounter.ui.common.ScreenHeader
import mobile.caloriecounter.ui.common.formatKcal
import mobile.caloriecounter.ui.theme.AppColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(
    onDayClick: (LocalDate) -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryContent(state, onDayClick)
}

@Composable
fun HistoryContent(state: HistoryUiState, onDayClick: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    // rememberLazyListState is rememberSaveable inside, so the scroll position survives process
    // death. Pure UI state like this does not need the ViewModel (spec, Section 3).
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader(title = "History", subtitle = "Your logged days") }
        if (!state.isLoading && state.days.isEmpty()) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Text("No meals logged yet.", color = AppColors.TextSecondary)
                }
            }
        }
        items(state.days, key = { it.date.toEpochDay() }) { day ->
            DayCard(day, onClick = { onDayClick(day.date) })
        }
    }
}

@Composable
private fun DayCard(day: DaySummary, onClick: () -> Unit) {
    val accent = listOf(AppColors.Lime, AppColors.Green, AppColors.Purple)[(day.date.toEpochDay() % 3).toInt()]
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DateBadge(day.date, accent)
            Column(Modifier.weight(1f)) {
                Text(day.date.format(DateTimeFormatter.ofPattern("EEEE")), style = MaterialTheme.typography.bodyLarge)
                val noun = if (day.entryCount == 1) "entry" else "entries"
                Text("${day.entryCount} $noun · ${day.date}", style = MaterialTheme.typography.bodySmall)
            }
            Pill(formatKcal(day.totalKcal), accent = accent)
        }
    }
}

@Composable
private fun DateBadge(date: LocalDate, accent: Color) {
    Column(
        modifier = Modifier.size(52.dp).background(accent.copy(alpha = 0.16f), RoundedCornerShape(16.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = accent)
        Text(date.format(DateTimeFormatter.ofPattern("MMM")), style = MaterialTheme.typography.labelSmall, color = accent)
    }
}
