package com.niranjan.ninety.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.niranjan.ninety.ui.designsystem.NinetyTheme
import com.niranjan.ninety.ui.settings.UpdateSettings
import com.niranjan.ninety.ui.settings.UpdateSheet
import java.time.Clock
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class UpdateUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun manualCheckOpensDismissibleSheetWithDownloadAndNotes() {
        val prefs = ApplicationProvider.getApplicationContext<Application>().getSharedPreferences("updates", 0)
        compose.setContent {
            val scope = rememberCoroutineScope()
            val updates = remember {
                Updates(prefs, Clock.systemUTC(), scope) { Release("2.0.0", "Improved calendar", true) }
            }
            NinetyTheme(dark = true) {
                Column { UpdateSettings(updates) }
                UpdateSheet(updates)
            }
        }
        compose.onNodeWithText("Check automatically").performClick()
        compose.onNodeWithText("Check for updates").performClick()
        compose.onNodeWithText("Ninety 2.0.0 is available").assertIsDisplayed()
        compose.onNodeWithText("Download update").assertHasClickAction()
        compose.onNodeWithText("View release notes").assertHasClickAction()
        compose.onNodeWithText("Remind me later").performClick()
        compose.onNodeWithText("Download update").assertDoesNotExist()
    }
}
