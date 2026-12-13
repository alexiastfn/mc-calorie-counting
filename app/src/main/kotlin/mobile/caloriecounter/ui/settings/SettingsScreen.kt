package mobile.caloriecounter.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import mobile.caloriecounter.R
import mobile.caloriecounter.ui.common.AppTextField
import mobile.caloriecounter.ui.common.AppCard
import mobile.caloriecounter.ui.common.IconBadge
import mobile.caloriecounter.ui.common.PrimaryButton
import mobile.caloriecounter.ui.common.ScreenHeader
import mobile.caloriecounter.ui.theme.AppColors
import mobile.caloriecounter.ui.common.rememberNotificationPermission

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notifications = rememberNotificationPermission(openSettingsWhenBlocked = true) {
        viewModel.onNotificationPermissionRequested()
    }
    SettingsContent(
        state = state,
        onGoalChange = viewModel::onGoalChange,
        onSaveGoal = viewModel::onSaveGoal,
        onAllowCloudChange = viewModel::onAllowCloudChange,
        notificationsEnabled = notifications.enabled,
        onEnableNotifications = notifications.request,
    )
}

@Composable
fun SettingsContent(
    state: SettingsUiState,
    onGoalChange: (String) -> Unit,
    onSaveGoal: () -> Unit,
    onAllowCloudChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    notificationsEnabled: Boolean = true,
    onEnableNotifications: () -> Unit = {},
) {
    Column(
        modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader(title = "Settings", subtitle = "Goals and privacy")
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(R.drawable.ic_flame, AppColors.Lime)
                Column {
                    Text("Daily goal", style = MaterialTheme.typography.titleMedium)
                    Text("Current: ${state.savedGoalKcal} kcal", style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(
                Modifier.padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppTextField(
                    value = state.goalText,
                    onValueChange = onGoalChange,
                    label = "Daily goal (kcal)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton("Save", onClick = onSaveGoal, enabled = state.canSaveGoal)
            }
        }
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(R.drawable.ic_camera, AppColors.Green)
                Text("Allow cloud recognition", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Switch(
                    checked = state.allowCloudRecognition,
                    onCheckedChange = onAllowCloudChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AppColors.OnAccent,
                        checkedTrackColor = AppColors.Lime,
                        uncheckedThumbColor = AppColors.TextSecondary,
                        uncheckedTrackColor = AppColors.CardRaised,
                        uncheckedBorderColor = AppColors.Outline,
                    ),
                )
            }
        }
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(R.drawable.ic_bell, AppColors.Purple)
                Column(Modifier.weight(1f)) {
                    Text(
                        if (notificationsEnabled) "Notifications: on" else "Notifications: off",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        "Only used for the \"meals backed up\" message. Backup works either way.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!notificationsEnabled) {
                    TextButton(onClick = onEnableNotifications) { Text("Turn on", color = AppColors.Lime) }
                }
            }
        }
        Text(
            "Food data and images: Open Food Facts (openfoodfacts.org), Open Database License.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
