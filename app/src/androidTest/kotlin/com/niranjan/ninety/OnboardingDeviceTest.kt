package com.niranjan.ninety

import android.app.Application
import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/** Run only with RedesignTestRunner: the phone's attendance database is never opened. */
@RunWith(AndroidJUnit4::class)
class OnboardingDeviceTest {
    private val ui = createAndroidComposeRule<MainActivity>()
    private val isolatedOnly = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                org.junit.Assume.assumeTrue("Use only the isolated runner",
                    ApplicationProvider.getApplicationContext<Application>() is RedesignTestApplication)
                base.evaluate()
            }
        }
    }
    @get:Rule val rules: RuleChain = RuleChain.outerRule(isolatedOnly).around(ui)

    @Test fun completeOnboardingOnDevice() {
        ui.activity.runOnUiThread {
            ui.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        waitFor("semester_name")
        ui.onNodeWithText("Welcome to Ninety").assertIsDisplayed()
        capture("welcome")
        ui.onNodeWithTag("setup_action").assertIsDisplayed().performClick()
        ui.onNodeWithText("Enter a semester name.").assertIsDisplayed()
        ui.onNodeWithTag("semester_name").performScrollTo().performTextInput("Onboarding preview")
        ui.onNodeWithTag("setup_action").assertIsDisplayed()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        ui.onNodeWithTag("start_date").performScrollTo().performClick()
        ui.onNodeWithText("OK", substring = false).performClick()
        ui.onNodeWithTag("setup_action").assertIsDisplayed().performClick()
        ui.onNodeWithText("Your courses").assertIsDisplayed()
        capture("courses")
        waitFor("draft_name")
        ui.onNodeWithTag("draft_name").performTextInput("Mathematics")
        ui.onNodeWithTag("add_course").performClick()
        ui.onNodeWithText("Mathematics").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back", substring = false).performClick()
        ui.onNodeWithTag("semester_name").performScrollTo().assertTextContains("Onboarding preview")
        ui.onNodeWithTag("setup_action").performClick()
        ui.onNodeWithText("Mathematics").assertIsDisplayed()
        ui.onNodeWithTag("setup_action").performClick()
        waitFor("setup_slot")
        ui.onAllNodesWithTag("setup_slot").onFirst().performScrollTo().performClick()
        ui.onNodeWithText("Mathematics").performClick()
        capture("timetable")
        ui.onNodeWithTag("setup_action").assertIsDisplayed().performClick()
        ui.onNodeWithText("Review setup").assertIsDisplayed()
        capture("review")
        ui.onNodeWithTag("setup_action").assertIsDisplayed().performClick()
        waitFor("tab_today")
        ui.onNodeWithTag("tab_today").assertIsDisplayed()
        capture("completed")
    }

    private fun waitFor(tag: String) {
        ui.waitUntil(15_000) { ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
    }

    private fun capture(name: String) {
        ui.mainClock.advanceTimeBy(500)
        ui.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        android.os.SystemClock.sleep(450)
        val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "onboarding-review").apply { mkdirs() }
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}
