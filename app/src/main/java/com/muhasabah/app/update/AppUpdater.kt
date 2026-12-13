package com.muhasabah.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.muhasabah.app.BuildConfig
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Updates outside the Play Store: every release is published as a GitHub release holding
 * `muhasabah.apk` + `version.json` (made by `npm run release`). The app reads the latest
 * `version.json`, and when its `versionCode` is newer downloads the APK and hands it to Android's installer.
 */
object AppUpdater {
    /** Public GitHub repo that only holds releases (no code). "latest/download" always points to the newest one. */
    val RELEASES: String = BuildConfig.UPDATE_BASE
    val VERSION_URL: String get() = RELEASES + "version.json"
    private const val PREFS = "app_update"
    private const val CHECK_EVERY_MS = 6 * 60 * 60 * 1000L

    @Serializable
    data class Release(
        val versionCode: Int,
        val versionName: String = "",
        val apk: String = "muhasabah.apk",
        val notes: String = "",
        /** Older versions than this must update (shown without "পরে"). */
        val minVersionCode: Int = 0,
        /** SHA-256 of the APK; a download that does not match is thrown away. */
        val sha256: String = "",
    ) {
        val apkUrl: String get() = if (apk.startsWith("http")) apk else RELEASES + apk
        val required: Boolean get() = BuildConfig.VERSION_CODE < minVersionCode
    }

    private val json = Json { ignoreUnknownKeys = true }

    /** A newer release found at start-up; the home screens show an update banner until it is installed. */
    var available by androidx.compose.runtime.mutableStateOf<Release?>(null)

    /** Whether to pop up the dialog for [release] (not when the user chose "পরে" for this version, unless it is required). */
    fun shouldPrompt(context: Context, release: Release): Boolean =
        release.required || context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("skipped", 0) != release.versionCode

    val currentName: String get() = BuildConfig.VERSION_NAME
    val currentCode: Int get() = BuildConfig.VERSION_CODE

    /** The newer release, or null. [force] skips the 6-hour throttle and the "পরে" choice. */
    suspend fun check(context: Context, client: OkHttpClient, force: Boolean = false): Release? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong("checkedAt", 0) < CHECK_EVERY_MS) return@withContext null
        val quick = client.newBuilder().cache(null).callTimeout(15, TimeUnit.SECONDS).build()
        val body = quick.newCall(Request.Builder().url(VERSION_URL).header("Cache-Control", "no-cache").build()).execute().use { r ->
            if (!r.isSuccessful) return@withContext null
            r.body.string()
        }
        prefs.edit().putLong("checkedAt", now).apply()
        val release = json.decodeFromString(Release.serializer(), body)
        when {
            release.versionCode <= BuildConfig.VERSION_CODE -> null
            !force && !release.required && prefs.getInt("skipped", 0) == release.versionCode -> null
            else -> release
        }
    }

    fun skip(context: Context, release: Release) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("skipped", release.versionCode).apply()
    }

    /** Downloads the APK into cache/update/, reporting 0..1 progress. */
    suspend fun download(context: Context, client: OkHttpClient, release: Release, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "muhasabah-${release.versionCode}.apk")
        val dl = client.newBuilder().cache(null).callTimeout(10, TimeUnit.MINUTES).readTimeout(60, TimeUnit.SECONDS).build()
        dl.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("ডাউনলোড হয়নি (${r.code})")
            val total = r.body.contentLength().takeIf { it > 0 }
            r.body.byteStream().use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total != null) progress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
        file
    }

    /** Android must allow this app to install APKs ("অজানা অ্যাপ ইনস্টল") — Android 8+ asks once. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
