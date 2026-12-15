package com.niranjan.ninety.ui.designsystem

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class FoundationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun holdingARowLeavesItsSurfaceUnchangedAndReleaseStillClicks() {
        var clicks = 0
        compose.setContent {
            NinetyTheme(dark = true) {
                Text("Row", Modifier.fillMaxWidth().background(LocalPalette.current.bg)
                    .clickable { clicks++ }.padding(SpaceTokens.screenX))
            }
        }
        val row = compose.onNodeWithText("Row")
        val idle = row.captureToImage().asAndroidBitmap()
        row.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(700)
        assertTrue(idle.sameAs(row.captureToImage().asAndroidBitmap()))
        assertEquals(0, clicks)
        row.performTouchInput { up() }
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test fun liveThemeRetintsAllLayersWithoutRecreatingContent() {
        var dark by mutableStateOf(false)
        var palette = LightPalette
        val frames = mutableListOf<Palette>()
        var creations = 0
        compose.setContent {
            NinetyTheme(dark) {
                remember { ++creations }
                val colors = LocalPalette.current
                SideEffect {
                    palette = colors
                    frames.add(colors)
                }
                Column(Modifier.fillMaxWidth().background(colors.bg).padding(SpaceTokens.screenX),
                    verticalArrangement = Arrangement.spacedBy(SpaceTokens.sectionGap)) {
                    Text("Ninety", style = TypeTokens.display, color = colors.ink)
                    Text("Nunito  ·  600   700   800", style = TypeTokens.body, color = colors.mute)
                    for (levels in Depth.entries.chunked(3)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(SpaceTokens.sectionGap)) {
                            for (level in levels) {
                                Box(Modifier.weight(1f).height(SizeTokens.courseRow).neumorphic(level),
                                    contentAlignment = Alignment.Center) {
                                    Text(level.name, style = TypeTokens.bodyStrong, color = colors.ink)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        for ((label, color) in listOf("Accent" to colors.accent, "Warning" to colors.warn,
                            "Danger" to colors.danger, "Muted" to colors.mute)) {
                            Text(label, style = TypeTokens.caption, color = color)
                        }
                    }
                }
            }
        }
        capture("light")
        assertEquals(LightPalette, palette)
        compose.runOnIdle { dark = true }
        capture("dark")
        assertTrue("Expected intermediate theme and shadow colors in ${frames.size} frames", frames.any {
            it.bg != LightPalette.bg && it.bg != DarkPalette.bg &&
                it.shadowDark != LightPalette.shadowDark && it.shadowDark != DarkPalette.shadowDark
        })
        assertEquals(DarkPalette, palette)
        compose.runOnIdle { dark = false }
        compose.waitForIdle()
        assertEquals(LightPalette, palette)
        assertEquals(1, creations)
    }

    @Test fun systemThemeTracksNightModeAndKeepsContent() {
        var night by mutableStateOf(false)
        var current = LightPalette
        compose.setContent {
            val config = android.content.res.Configuration(androidx.compose.ui.platform.LocalConfiguration.current)
            config.uiMode = (config.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (night) android.content.res.Configuration.UI_MODE_NIGHT_YES else android.content.res.Configuration.UI_MODE_NIGHT_NO
            CompositionLocalProvider(androidx.compose.ui.platform.LocalConfiguration provides config) {
                NinetyTheme {
                    val colors = LocalPalette.current
                    SideEffect { current = colors }
                    Text("System", color = colors.ink)
                }
            }
        }
        compose.runOnIdle { assertEquals(LightPalette, current); night = true }
        compose.runOnIdle { assertEquals(DarkPalette, current); night = false }
        compose.runOnIdle { assertEquals(LightPalette, current) }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val directory = File(System.getProperty("ninety.screenshots"), "foundations").apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
