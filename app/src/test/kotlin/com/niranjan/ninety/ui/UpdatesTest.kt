package com.niranjan.ninety.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class UpdatesTest {
    private val body = """{"draft":false,"prerelease":false,"tag_name":"v1.10.0","body":null,
        "assets":[{"name":"Ninety-1.10.0.apk"}]}"""
    private val clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC)
    private val prefs get() = ApplicationProvider.getApplicationContext<Application>().getSharedPreferences("updates", 0)

    @Test fun comparesNumericVersionsAndChecksAssetName() {
        val release = requireNotNull(parseRelease(body, "1.9.9"))
        assertTrue(release.hasApk)
        assertEquals("https://github.com/vsniranjan/ninety/releases/download/v1.10.0/Ninety-1.10.0.apk", release.download)
        assertFalse(parseRelease(body.replace(".apk", ".apk.sha256"), "1.9.9")!!.hasApk)
        assertNull(parseRelease(body, "1.10.0"))
        assertNull(parseRelease(body, "2.0.0"))
        assertThrows(IllegalArgumentException::class.java) { parseRelease(body.replace("false", "true"), "1.0.0") }
    }

    @Test fun persistsDismissalAndOptOutButAllowsManualChecks() = runTest {
        var calls = 0
        fun controller(seconds: Long) = Updates(prefs, Clock.offset(clock, java.time.Duration.ofSeconds(seconds)), this) {
            calls++
            parseRelease(body, "1.0.0")
        }
        val first = controller(0)
        first.checkForUpdates()
        yield()
        assertNotNull(first.release)
        first.dismiss()
        controller(86399).checkForUpdates()
        yield()
        assertEquals(1, calls)
        val next = controller(86400)
        next.checkForUpdates()
        yield()
        assertEquals(2, calls)
        next.toggle(false)
        val disabled = controller(172800)
        disabled.checkForUpdates()
        yield()
        assertEquals(2, calls)
        disabled.checkForUpdates(requested = true)
        yield()
        assertNotNull(disabled.release)
    }

    @Test fun onlyManualChecksReportFailuresAndCurrentVersion() = runTest {
        val offline = Updates(prefs, clock, this) { error("offline") }
        offline.checkForUpdates()
        yield()
        assertEquals(UpdateStatus.Idle, offline.status)
        offline.checkForUpdates(requested = true)
        yield()
        assertEquals(UpdateStatus.Failed, offline.status)
        val current = Updates(prefs, clock, this) { null }
        current.checkForUpdates(requested = true)
        yield()
        assertEquals(UpdateStatus.Current, current.status)
    }
}
