package com.niranjan.ninety

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.niranjan.ninety.ui.AppViewModel
import com.niranjan.ninety.ui.NinetyApp
import com.niranjan.ninety.ui.designsystem.NinetyTheme

class MainActivity : ComponentActivity() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val display = window.decorView.display ?: return
        val current = display.mode
        val peak = display.supportedModes.filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }.maxOfOrNull { it.refreshRate } ?: return
        // Request the fastest rate at the current resolution. Android retains power/thermal control.
        window.attributes = window.attributes.apply { preferredRefreshRate = peak }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val model: AppViewModel = viewModel(factory = AppViewModel.factory(
                (application as NinetyApplication).container))
            val state by model.appState.collectAsStateWithLifecycle()
            val dark = when (state.settings.theme) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            NinetyTheme(dark = dark, hapticsEnabled = state.loaded && state.settings.haptics) {
                NinetyApp(model)
                if (state.loaded && !state.needsSetup) {
                    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        model.updates.checkForUpdates()
                    }
                    com.niranjan.ninety.ui.settings.UpdateSheet(model.updates)
                }
                if (state.loaded && state.settings.reminderEnabled) {
                    com.niranjan.ninety.ui.settings.ReminderAccess((application as NinetyApplication).container.reminders)
                }
            }
        }
    }
}
