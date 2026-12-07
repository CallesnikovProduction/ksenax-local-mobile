package com.kolesnikovprod.ksetaorch.ui.main.settings

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.kolesnikovprod.ksetaorch.ui.viewmodels.KsenaxMainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Restores route-local saved state while retaining the existing ViewModel owner.
 * Execution requires a separately authorized instrumentation run.
 *
 * @since 0.4
 */
class SettingsRouteRestorationTest {
    /**
     * Activity-backed ViewModel store, matching configuration-change ownership.
     *
     * @since 0.4
     */
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /**
     * Recreating the route must not reopen the settings session, save its draft,
     * or dismiss a pending exit confirmation.
     *
     * @since 0.4
     */
    @Test
    fun restoredRouteKeepsDraftAndExitConfirmation() {
        lateinit var viewModel: KsenaxMainViewModel
        compose.runOnUiThread {
            viewModel = ViewModelProvider(compose.activity)[KsenaxMainViewModel::class.java]
        }
        val restoration = StateRestorationTester(compose)
        var exits = 0
        restoration.setContent {
            MaterialTheme {
                KsenaxAppSettingsRoute(
                    viewModel = viewModel,
                    initialPage = KsenaxSettingsPage.Main,
                    onExitToMain = { exits++ },
                )
            }
        }
        compose.waitForIdle()

        lateinit var savedContext: KsenaxContextWindow
        lateinit var draftContext: KsenaxContextWindow
        compose.runOnIdle {
            savedContext = viewModel.uiState.settingsUiState.savedSnapshot.contextWindow
            draftContext = if (savedContext == KsenaxContextWindow.Tokens8K) {
                KsenaxContextWindow.Tokens16K
            } else {
                KsenaxContextWindow.Tokens8K
            }
            viewModel.onSettingsContextWindowSelected(draftContext)
            assertFalse(viewModel.onSettingsBackRequested())
        }

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        compose.runOnIdle {
            val settings = viewModel.uiState.settingsUiState
            assertEquals(savedContext, settings.savedSnapshot.contextWindow)
            assertEquals(draftContext, settings.draftSnapshot.contextWindow)
            assertTrue(settings.hasUnsavedChanges)
            assertTrue(settings.isExitConfirmationVisible)
            assertEquals(0, exits)
        }
    }
}
