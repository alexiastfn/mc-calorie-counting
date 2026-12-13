package mobile.caloriecounter.ui.addfromphoto

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import mobile.caloriecounter.R
import mobile.caloriecounter.ui.common.AppCard
import mobile.caloriecounter.ui.common.IconBadge
import mobile.caloriecounter.ui.common.ScreenHeader
import mobile.caloriecounter.ui.theme.AppColors

/** Placeholder. M3: Photo Picker -> barcode scan -> FoodRecognizer (on-device first, cloud opt-in). */
@Composable
fun AddFromPhotoScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(start = 20.dp, top = 12.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader(title = "Add from photo", onBack = onBack)
        AppCard(Modifier.fillMaxWidth()) {
            IconBadge(R.drawable.ic_camera, AppColors.Lime, size = 56.dp)
            Text(
                "Add from photo",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 14.dp),
            )
            Text(
                "Coming in M3: pick a photo, scan a barcode or recognize the food, then confirm the grams.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
