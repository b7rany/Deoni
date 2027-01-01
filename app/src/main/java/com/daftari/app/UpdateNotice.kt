package com.daftari.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class DeoniRelease(
    val version: String,
    val updateUrl: String,
    val releaseNotes: String
)

private suspend fun fetchLatestDeoniRelease(): DeoniRelease? = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL("https://api.github.com/repos/b7rany/Deoni/releases/latest")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 10000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Deoni-Android")
        }
        if (connection.responseCode !in 200..299) return@withContext null

        val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val version = release.optString("tag_name").removePrefix("v")
        val releasePage = release.optString("html_url")
        val assets = release.optJSONArray("assets")
        var apkUrl: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                        .takeIf { it.startsWith("https://") }
                    if (asset.optString("name").equals("Deoni.apk", ignoreCase = true)) break
                }
            }
        }
        val updateUrl = apkUrl ?: releasePage.takeIf { it.startsWith("https://") }
        if (version.isBlank() || updateUrl.isNullOrBlank()) null
        else DeoniRelease(version, updateUrl, release.optString("body").trim())
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}

private fun bundledReleaseNotes(context: android.content.Context, version: String): String {
    return when (version) {
        "1.6.1" -> context.getString(R.string.update_161_notes)
        "1.6.0" -> context.getString(R.string.update_160_notes)
        else -> context.getString(R.string.update_generic_notes)
    }
}

/**
 * Shows bundled, offline release notes once after a fresh install or version upgrade.
 * The acknowledgement is saved only after the customer taps Continue.
 * Network update checking is optional and never blocks the offline release notes.
 */
@Composable
fun UpdateNotice() {
    val context = LocalContext.current
    val userName by AppSettings.userName.collectAsState()
    val lockEnabled by AppSettings.lockEnabled.collectAsState()
    val currentVersion = BuildConfig.VERSION_NAME
    var showWhatsNew by remember { mutableStateOf(false) }
    var whatsNewVersion by remember { mutableStateOf(currentVersion) }
    var availableRelease by remember { mutableStateOf<DeoniRelease?>(null) }
    var checkedForUpdate by remember { mutableStateOf(false) }

    LaunchedEffect(userName, lockEnabled, Session.unlocked, currentVersion) {
        if (userName.isBlank() || (lockEnabled && !Session.unlocked)) return@LaunchedEffect

        val preferences = context.getSharedPreferences(
            "deoni_update_notice", android.content.Context.MODE_PRIVATE
        )
        val lastSeenVersion = preferences.getString("last_seen_version", null)

        if (lastSeenVersion != currentVersion) {
            whatsNewVersion = currentVersion
            showWhatsNew = true
        }

        if (!checkedForUpdate) {
            checkedForUpdate = true
            val latest = fetchLatestDeoniRelease()
            if (latest != null) {
                val installed = currentVersion.split(".").map { it.toIntOrNull() ?: 0 }
                val remote = latest.version.split(".").map { it.toIntOrNull() ?: 0 }
                val count = maxOf(installed.size, remote.size)
                val comparison = (0 until count).firstNotNullOfOrNull { index ->
                    val diff = (remote.getOrElse(index) { 0 }).compareTo(installed.getOrElse(index) { 0 })
                    diff.takeIf { it != 0 }
                } ?: 0
                val lastAnnounced = preferences.getString("last_announced_version", null)
                if (comparison > 0 && lastAnnounced != latest.version) {
                    availableRelease = latest
                    preferences.edit().putString("last_announced_version", latest.version).apply()
                }
            }
        }
    }

    if (showWhatsNew) {
        AlertDialog(
            onDismissRequest = {
                context.getSharedPreferences("deoni_update_notice", android.content.Context.MODE_PRIVATE)
                    .edit().putString("last_seen_version", whatsNewVersion).apply()
                showWhatsNew = false
            },
            title = { Text(stringResource(R.string.update_title, whatsNewVersion)) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(stringResource(R.string.update_welcome_message))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.update_notes_heading),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        bundledReleaseNotes(context, whatsNewVersion),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    context.getSharedPreferences("deoni_update_notice", android.content.Context.MODE_PRIVATE)
                        .edit().putString("last_seen_version", whatsNewVersion).apply()
                    showWhatsNew = false
                }) { Text(stringResource(R.string.update_acknowledge)) }
            }
        )
    } else {
        val release = availableRelease
        if (release != null) {
            AlertDialog(
                onDismissRequest = { availableRelease = null },
                title = { Text(stringResource(R.string.update_available_title)) },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(stringResource(R.string.update_available_message, release.version))
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(R.string.update_notes_heading), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            release.releaseNotes.ifBlank { stringResource(R.string.update_notes_empty) },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        availableRelease = null
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(release.updateUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }) { Text(stringResource(R.string.update_download)) }
                },
                dismissButton = {
                    TextButton(onClick = { availableRelease = null }) {
                        Text(stringResource(R.string.update_later))
                    }
                }
            )
        }
    }
}
