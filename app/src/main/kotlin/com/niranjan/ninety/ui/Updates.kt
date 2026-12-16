package com.niranjan.ninety.ui

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.niranjan.ninety.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

private const val REPO = "vsniranjan/ninety"
private val day = Duration.ofDays(1).toMillis()

internal data class Release(val version: String, val notes: String, val hasApk: Boolean) {
    val page = "https://github.com/$REPO/releases/tag/v$version"
    val download = "https://github.com/$REPO/releases/download/v$version/Ninety-$version.apk"
}

internal fun parseRelease(body: String, installed: String): Release? {
    val json = Json.parseToJsonElement(body).jsonObject
    require(!json.getValue("draft").jsonPrimitive.boolean && !json.getValue("prerelease").jsonPrimitive.boolean)
    val tag = json.getValue("tag_name").jsonPrimitive.content
    require(tag.matches(Regex("""v[0-9]+\.[0-9]+\.[0-9]+""")))
    val version = tag.drop(1)
    val difference = version.split('.').zip(installed.split('.'))
        .firstOrNull { (a, b) -> a.toInt() != b.toInt() } ?: return null
    if (difference.first.toInt() < difference.second.toInt()) return null
    val apk = json.getValue("assets").jsonArray.any {
        it.jsonObject["name"]?.jsonPrimitive?.content == "Ninety-$version.apk"
    }
    val notes = json["body"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        .lines().take(6).joinToString("\n") { it.trimStart('#', ' ').replace("**", "") }.take(500)
    return Release(version, notes, apk)
}

private suspend fun latestRelease(): Release? = withContext(Dispatchers.IO) {
    val connection = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.setRequestProperty("User-Agent", "Ninety-Android")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        check(connection.responseCode == HttpURLConnection.HTTP_OK)
        parseRelease(connection.inputStream.bufferedReader().use { it.readText() }, BuildConfig.VERSION_NAME)
    } finally {
        connection.disconnect()
    }
}

internal enum class UpdateStatus { Idle, Checking, Current, Failed }

internal class Updates(
    private val prefs: SharedPreferences,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val fetch: suspend () -> Release? = ::latestRelease,
) {
    var automatic by mutableStateOf(prefs.getBoolean("automatic", true))
        private set
    var release by mutableStateOf<Release?>(null)
        private set
    var status by mutableStateOf(UpdateStatus.Idle)
        private set
    private var manual = false

    fun toggle(enabled: Boolean) {
        automatic = enabled
        prefs.edit { putBoolean("automatic", enabled) }
    }

    fun dismiss() {
        release = null
        prefs.edit { putLong("last", clock.millis()) }
    }

    fun checkForUpdates(requested: Boolean = false) {
        if (!requested && !automatic) return
        if (status == UpdateStatus.Checking) {
            if (requested) manual = true
            return
        }
        val now = clock.millis()
        if (!requested && prefs.contains("last") && now - prefs.getLong("last", 0) in 0 until day) return
        prefs.edit { putLong("last", now) }
        manual = requested
        status = UpdateStatus.Checking
        scope.launch {
            try {
                val result = fetch()
                if (automatic || manual) release = result
                status = if (manual && result == null) UpdateStatus.Current else UpdateStatus.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                status = if (manual) UpdateStatus.Failed else UpdateStatus.Idle
            }
        }
    }
}
