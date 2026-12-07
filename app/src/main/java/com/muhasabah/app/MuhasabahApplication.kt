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
        http = buildHttpClient(this)
        site = com.muhasabah.app.data.site.SiteBridge(http)
        site.onSiteTheme = { com.muhasabah.app.data.site.MeSettings.setSiteThemeId(this, it) }
        catalog = CatalogRepository(this)
        api = ContentApi(http)
        auth = AuthRepository(http, this)
        prayerStore = PrayerStore(this)
        com.muhasabah.app.data.AppRole.load(this)
        PushSetup.createChannel(this)
        com.muhasabah.app.push.PrayerAlarms.schedule(this)
        // Whole-Quran Alafasy recitation, fetched once in the background on Wi-Fi so it plays offline.
        com.muhasabah.app.data.quran.QuranDownloads.startDefaultAudioOnce(this)
        // Bangla translations, Kutub al-Sittah hadith and the other tafsirs — also once, on Wi-Fi.
        com.muhasabah.app.data.HadithOffline.init(this)
        com.muhasabah.app.data.OfflineContent.startOnce(this)
    }
}
