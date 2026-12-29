package com.muhasabah.app

import android.app.Application
import com.muhasabah.app.data.AuthRepository
import com.muhasabah.app.data.CatalogRepository
import com.muhasabah.app.data.ContentApi
import com.muhasabah.app.data.PrayerStore
import com.muhasabah.app.data.buildHttpClient
import com.muhasabah.app.push.PushSetup

/** Simple manual dependency container, reachable from composables via [LocalApp]. */
class MuhasabahApplication : Application() {
    lateinit var http: okhttp3.OkHttpClient
        private set
    lateinit var site: com.muhasabah.app.data.site.SiteBridge
        private set
    lateinit var catalog: CatalogRepository
        private set
    lateinit var api: ContentApi
        private set
    lateinit var auth: AuthRepository
        private set
    lateinit var prayerStore: PrayerStore
        private set

    override fun onCreate() {
        super.onCreate()
        com.muhasabah.app.ui.common.Lang.init(this)
        http = buildHttpClient(this)
        site = com.muhasabah.app.data.site.SiteBridge(http)
        site.store = com.muhasabah.app.data.site.PageStore(cacheDir)
        site.idsFile = java.io.File(filesDir, "action-ids.txt")
        // Warm up while the splash shows: load the cookie store (it starts WebView's engine, slow the
        // first time) and open the connection to the site (DNS + TLS), so the first page is not waiting.
        Thread {
            runCatching { android.webkit.CookieManager.getInstance() }
            runCatching {
                http.newCall(okhttp3.Request.Builder().url(com.muhasabah.app.data.SITE + "/favicon.ico").head().build()).execute().close()
            }
        }.apply { name = "warm-up"; isDaemon = true }.start()
        site.onSiteTheme = { com.muhasabah.app.data.site.MeSettings.setSiteThemeId(this, it) }
        catalog = CatalogRepository(this)
        api = ContentApi(http)
        auth = AuthRepository(http, this)
        prayerStore = PrayerStore(this)
        com.muhasabah.app.data.AppRole.load(this)
        PushSetup.createChannel(this)
        com.muhasabah.app.push.PrayerAlarms.schedule(this)
        com.muhasabah.app.update.AutoUpdate.start(this)
        // Whole-Quran Alafasy recitation, fetched once in the background on Wi-Fi so it plays offline.
        com.muhasabah.app.data.quran.QuranDownloads.startDefaultAudioOnce(this)
        // Bangla translations, Kutub al-Sittah hadith and the other tafsirs — also once, on Wi-Fi.
        com.muhasabah.app.data.HadithOffline.init(this)
        com.muhasabah.app.data.OfflineContent.startOnce(this)
    }
}
