package com.example

import android.app.Application
import com.example.data.local.EdenDatabase
import com.example.data.local.PreferencesManager
import com.example.data.remote.M3uPlusParser
import com.example.data.remote.OnlineSubtitleRepository
import com.example.data.remote.XmltvParser
import com.example.data.remote.XtreamApiClient
import com.example.data.repository.IptvRepository
import com.example.player.EdenPlayerManager
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    val database: EdenDatabase = EdenDatabase.getInstance(application)
    val preferencesManager: PreferencesManager = PreferencesManager(application)
    val xtreamApiClient: XtreamApiClient = XtreamApiClient(okHttpClient)
    val m3uPlusParser: M3uPlusParser = M3uPlusParser()
    val xmltvParser: XmltvParser = XmltvParser()
    val onlineSubtitleRepository: OnlineSubtitleRepository = OnlineSubtitleRepository(application, okHttpClient)

    val repository: IptvRepository = IptvRepository(
        context = application,
        playlistDao = database.playlistDao(),
        categoryDao = database.categoryDao(),
        channelDao = database.channelDao(),
        epgDao = database.epgDao(),
        xtreamApiClient = xtreamApiClient,
        m3uPlusParser = m3uPlusParser,
        xmltvParser = xmltvParser,
        okHttpClient = okHttpClient,
        preferencesManager = preferencesManager
    )

    val playerManager: EdenPlayerManager = EdenPlayerManager(application, okHttpClient)
}

class EdenIptvApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
