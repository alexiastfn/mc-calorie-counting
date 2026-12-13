package mobile.caloriecounter.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.SyncState
import mobile.caloriecounter.ui.theme.AppColors
import kotlin.math.roundToInt

/**
 * Product image via Coil. Coil loads and decodes off the main thread and caches on disk.
 * placeholder = while loading, error = the URL failed, fallback = there is no URL at all.
 */
@Composable
fun FoodImage(
    imageUrl: String?,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
) {
    AsyncImage(
        model = imageUrl,
        contentDescription = contentDescription,
        placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
        error = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
        fallback = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(shape),
    )
}

/** Stateless meal type picker: shows [selected], reports taps through [onSelect]. */
@Composable
fun MealTypeChips(selected: MealType, onSelect: (MealType) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MealType.entries.forEach { type ->
            FilterChip(
                selected = type == selected,
                onClick = { onSelect(type) },
                label = { Text(type.label(), modifier = Modifier.padding(vertical = 6.dp)) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = AppColors.CardRaised,
                    labelColor = AppColors.TextSecondary,
                    selectedContainerColor = AppColors.Lime,
                    selectedLabelColor = AppColors.OnAccent,
                ),
                border = null,
            )
        }
    }
}

@Composable
fun SyncBadge(state: SyncState, modifier: Modifier = Modifier) {
    val (text, accent) = when (state) {
        SyncState.PENDING -> "Pending" to AppColors.Purple
        SyncState.SYNCED -> "Synced" to AppColors.Green
        SyncState.FAILED -> "Sync failed" to AppColors.Red
    }
    Row(
        modifier = modifier
            .background(accent.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(6.dp).background(accent, CircleShape))
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = accent)
    }
}

fun MealType.label(): String = name.lowercase().replaceFirstChar { it.uppercase() }

/** "375 kcal", or "? kcal" when the food has no calorie data. */
fun formatKcal(kcal: Double?): String = if (kcal == null) "? kcal" else "${kcal.roundToInt()} kcal"

/** Parses what the user typed into a grams field. Accepts "150" or "150,5"; null if invalid. */
fun parseGrams(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 5000 }
