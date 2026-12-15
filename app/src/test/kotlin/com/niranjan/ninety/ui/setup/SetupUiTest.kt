package com.niranjan.ninety.ui.setup

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.niranjan.ninety.data.NinetyDatabase
import com.niranjan.ninety.data.RoomNinetyRepository
import com.niranjan.ninety.ui.designsystem.NinetyTheme
import java.io.File
import java.time.Clock
import java.time.LocalDate
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h873dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class SetupUiTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var database: NinetyDatabase
    private lateinit var model: SetupViewModel

    @Before fun before() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NinetyDatabase::class.java)
            .allowMainThreadQueries().build()
        model = SetupViewModel(RoomNinetyRepository(database, Clock.systemDefaultZone()), database, Clock.systemDefaultZone())
    }

    @After fun after() { database.close() }

    @Test fun setupKeepsActionsVisibleAndPreservesDraftWhenGoingBack() {
        compose.setContent { NinetyTheme(dark = false) { SetupScreen(model) } }
        compose.onNodeWithText("Welcome to Ninety").assertIsDisplayed()
        compose.onNodeWithText("Just you and your progress.").assertDoesNotExist()
        compose.onNodeWithText("Step 1 of 4").assertDoesNotExist()
        compose.onNodeWithText("e.g. Semester 4").assertIsDisplayed()
        capture("welcome-light")
        compose.onNodeWithTag("setup_action").assertIsDisplayed().performClick()
        compose.onNodeWithText("Enter a semester name.").assertIsDisplayed()
        compose.onNodeWithTag("semester_name").performScrollTo().performTextInput("Semester 5")
        compose.onNodeWithTag("setup_restore").assertIsDisplayed()
        compose.onNodeWithTag("setup_action").assertIsDisplayed().performClick()
        compose.onNodeWithText("Your courses").assertIsDisplayed()
        compose.onNodeWithText("Start with your first course").assertDoesNotExist()
        capture("courses-empty")
        compose.onNodeWithTag("add_course").assertIsDisplayed()
        compose.onNodeWithTag("draft_name").performTextReplacement("Mathematics")
        compose.onNodeWithTag("add_course").performClick()
        capture("courses-added")
        compose.onNodeWithText("Mathematics").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("semester_name").performScrollTo().assertTextContains("Semester 5")
        compose.onNodeWithTag("setup_action").performClick()
        compose.onNodeWithText("Mathematics").assertIsDisplayed()
        compose.onNodeWithTag("setup_action").performClick()
        compose.onNodeWithText("Weekly timetable").assertIsDisplayed()
        compose.onNodeWithText("Select a course, then tap periods.").assertDoesNotExist()
        capture("timetable")
        compose.onNodeWithText("Skip for now").assertIsDisplayed()
        compose.onAllNodesWithTag("setup_slot").onFirst().performClick()
        compose.onNodeWithText("Mathematics").performClick()
        compose.onNodeWithTag("setup_action").performClick()
        compose.onNodeWithText("Review setup").assertIsDisplayed()
        compose.onNodeWithTag("setup_action").assertIsDisplayed()
        capture("review")
        compose.onNodeWithText("1 period a week").performClick()
        compose.onAllNodesWithTag("setup_slot").onFirst().assert(hasText("Mathematics")).performClick()
        compose.onNode(hasText("Free") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Skip for now").performClick()
        compose.onNodeWithText("Set up later").assertIsDisplayed()
        compose.onNodeWithText("1 course").performClick()
        compose.onNodeWithText("Mathematics").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w320dp-h640dp")
    fun compactWelcomeSupportsLargeTextAndDarkTheme() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
                NinetyTheme(dark = true) { SetupScreen(model) }
            }
        }
        compose.onNodeWithTag("setup_action").assertIsDisplayed()
        compose.onNodeWithTag("semester_name").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("start_date").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("setup_action").assertIsDisplayed()
        capture("welcome-dark-large-text")
    }

    private fun capture(name: String) {
        val folder = File(System.getProperty("ninety.screenshots"), "onboarding").apply { mkdirs() }
        compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
            File(folder, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
