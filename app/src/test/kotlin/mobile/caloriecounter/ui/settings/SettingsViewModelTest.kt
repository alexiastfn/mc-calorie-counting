package mobile.caloriecounter.ui.settings

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mobile.caloriecounter.data.fake.FakeSettingsRepository
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `requesting notifications from Settings records that the user was asked`() = runTest {
        val settings = FakeSettingsRepository()
        val viewModel = SettingsViewModel(settings, SavedStateHandle())

        assertFalse(settings.observeNotificationPermissionAsked().first())

        viewModel.onNotificationPermissionRequested()

        assertTrue(settings.observeNotificationPermissionAsked().first())
    }
}
