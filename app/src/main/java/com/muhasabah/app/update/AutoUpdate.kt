package com.muhasabah.app.update

import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.muhasabah.app.BuildConfig
import com.muhasabah.app.MainActivity
import com.muhasabah.app.MuhasabahApplication
import com.muhasabah.app.R
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Updates itself without the user: a background worker looks for a newer GitHub release every few hours,
 * downloads it and, while the app is not on screen, installs it through [PackageInstaller].
 * Android 12+ lets an app update itself with no prompt ([PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED],
 * needs UPDATE_PACKAGES_WITHOUT_USER_ACTION and the one-time "install unknown apps" permission). Older Android, or
 * when the phone still asks, gets one notification: "আপডেট তৈরি — ইনস্টল করতে চাপুন".
 */
object AutoUpdate {
    private const val TAG = "AutoUpdate"
    private const val PREFS = "auto_update"
    private const val CHANNEL = "app_update"
    private const val PERIODIC = "auto-update"
    private const val NOW = "auto-update-now"
    private const val NOTIFY_READY = 7101
    private const val NOTIFY_DONE = 7102
    const val ACTION_RESULT = "com.muhasabah.app.UPDATE_RESULT"

    /** True when Android lets this app install its own update with no prompt. */
    fun silentPossible(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && AppUpdater.canInstall(context)

    /** Called once from [MuhasabahApplication.onCreate]. */
    fun start(app: Application) {
        trackForeground(app)
        // Some phones (realme, Xiaomi …) do not wake the app for MY_PACKAGE_REPLACED: say "updated" on the next start.
        onUpdated(app)
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()
        val wm = WorkManager.getInstance(app)
        wm.enqueueUniquePeriodicWork(
            PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateWorker>(4, TimeUnit.HOURS).setConstraints(constraints).build(),
        )
        // Also look a little after every start, so a new release reaches people who open the app.
        runSoon(app, delaySeconds = 20)
    }

    fun runSoon(context: Context, delaySeconds: Long) {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            // APPEND_OR_REPLACE: never cancels a download in progress; the new run starts after it.
            NOW, ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<UpdateWorker>().setInitialDelay(delaySeconds, TimeUnit.SECONDS).setConstraints(constraints).build(),
        )
    }

    // ── Is the app on screen? (never restart it under the user's hands) ──
    @Volatile var visible = 0
        private set

    private fun trackForeground(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) { visible++ }
            override fun onActivityStopped(activity: Activity) {
                visible = (visible - 1).coerceAtLeast(0)
                // Left the app: install a waiting update shortly (also one still downloading when they left).
                // A run that finds nothing to do ends at once, so leaving the app often costs only a small version check.
                if (visible == 0) runSoon(app, delaySeconds = 15)
            }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /** A downloaded, checked APK newer than this app, or null. */
    fun pendingFile(context: Context): File? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val code = prefs.getInt("readyCode", 0)
        val file = File(context.cacheDir, "update/muhasabah-$code.apk")
        return file.takeIf { code > BuildConfig.VERSION_CODE && it.exists() }
    }

    /** One run: find, download, install (or wait until the app is closed). */
    suspend fun runOnce(context: Context) {
        val app = context.applicationContext as MuhasabahApplication
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var file = pendingFile(context)
        if (file == null) {
            val release = AppUpdater.check(context, app.http, force = true) ?: return
            val f = AppUpdater.download(context, app.http, release) { }
            if (release.sha256.isNotBlank() && !sha256(f).equals(release.sha256, ignoreCase = true)) {
                f.delete()
                Log.w(TAG, "checksum mismatch for ${release.versionCode}")
                return
            }
            prefs.edit().putInt("readyCode", release.versionCode).putString("readyName", release.versionName).apply()
            file = f
        }
        if (visible > 0) return // on screen: installs when the user leaves the app
        if (!AppUpdater.canInstall(context)) {
            // Needs the one-time permission: the app's update dialog asks for it next time it is opened.
            notifyReady(context, null)
            return
        }
        install(context, file)
    }

    fun install(context: Context, file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("muhasabah.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val result = PendingIntent.getBroadcast(context, id, Intent(context, UpdateResultReceiver::class.java).setAction(ACTION_RESULT), flags)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("installing", true).putInt("fromCode", BuildConfig.VERSION_CODE).apply()
            session.commit(result.intentSender)
        }
    }

    /** "আপডেট তৈরি — ইনস্টল করতে চাপুন": [confirm] is Android's own prompt; null opens the app (its update dialog). */
    fun notifyReady(context: Context, confirm: Intent?) {
        channel(context)
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("readyName", "").orEmpty()
        val tap = confirm?.let { PendingIntent.getActivity(context, 1, it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
            ?: PendingIntent.getActivity(context, 2, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(com.muhasabah.app.ui.common.Lang.t("আমলনামার নতুন সংস্করণ তৈরি" + if (name.isNotBlank()) " ($name)" else ""))
            .setContentText(com.muhasabah.app.ui.common.Lang.t("ইনস্টল করতে চাপুন"))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java)?.notify(NOTIFY_READY, n) }
    }

    /** After a self-install (the app restarts): "আমলনামা আপডেট হয়েছে". */
    fun onUpdated(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("installing", false)) return
        // Still the old version (the install failed or has not happened yet): keep waiting.
        if (BuildConfig.VERSION_CODE <= prefs.getInt("fromCode", Int.MAX_VALUE)) return
        prefs.edit().putBoolean("installing", false).remove("readyCode").apply()
        File(context.cacheDir, "update").listFiles()?.forEach { it.delete() }
        channel(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIFY_READY)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(com.muhasabah.app.ui.common.Lang.t("আমলনামা আপডেট হয়েছে"))
            .setContentText(com.muhasabah.app.ui.common.Lang.t("নতুন সংস্করণ ${BuildConfig.VERSION_NAME} চালু হয়েছে"))
            .setContentIntent(PendingIntent.getActivity(context, 3, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIFY_DONE, n) }
    }

    private fun channel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "অ্যাপ আপডেট", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        AutoUpdate.runOnce(applicationContext)
        Result.success()
    } catch (e: Exception) {
        Log.w("AutoUpdate", "update run failed", e)
        Result.retry()
    }
}

/** Result of a self-install session. */
class UpdateResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // This phone still wants a tap (Android 8–11, or the maker's own rule).
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                AutoUpdate.notifyReady(context, confirm)
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                Log.w("AutoUpdate", "install failed $status: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                context.getSharedPreferences("auto_update", Context.MODE_PRIVATE).edit().putBoolean("installing", false).apply()
            }
        }
    }
}

/** The app was replaced by a newer version. */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) AutoUpdate.onUpdated(context)
    }
}
