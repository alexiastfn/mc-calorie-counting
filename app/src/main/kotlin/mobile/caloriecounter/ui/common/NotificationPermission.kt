package mobile.caloriecounter.ui.common

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

class NotificationPermissionState(
    val enabled: Boolean,
    val request: () -> Unit,
)

@Composable
fun rememberNotificationPermission(
    openSettingsWhenBlocked: Boolean = false,
    onResult: (Boolean) -> Unit = {},
): NotificationPermissionState {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val currentOnResult by rememberUpdatedState(onResult)
    var enabled by remember { mutableStateOf(context.notificationsEnabled()) }
    var rationaleBeforeRequest by remember { mutableStateOf(false) }

    LifecycleResumeEffect(context) {
        enabled = context.notificationsEnabled()
        onPauseOrDispose {}
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        enabled = context.notificationsEnabled()
        val rationaleAfterRequest = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
            } == true
        val blocked = !granted && !rationaleBeforeRequest && !rationaleAfterRequest
        if (openSettingsWhenBlocked && (blocked || (granted && !enabled))) {
            context.openNotificationSettings()
        }
        currentOnResult(enabled)
    }

    return NotificationPermissionState(enabled = enabled) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            rationaleBeforeRequest = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
            } ?: false
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            if (openSettingsWhenBlocked && !enabled) context.openNotificationSettings()
            currentOnResult(enabled)
        }
    }
}

fun Context.notificationsEnabled(): Boolean = NotificationManagerCompat.from(this).areNotificationsEnabled()

fun Context.openNotificationSettings() {
    startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
