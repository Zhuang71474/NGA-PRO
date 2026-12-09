package com.zhuang.ngapro

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.zhuang.ngapro.core.data.db.NgaDatabase
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.prefs.SettingsRepository
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.core.network.AiSummaryClient
import com.zhuang.ngapro.core.network.NgaApiService
import com.zhuang.ngapro.core.network.NgaHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class NgaProApp : Application(), ImageLoaderFactory {

    lateinit var repository: NgaRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val currentSettings = MutableStateFlow(AppSettings())

    override fun onCreate() {
        super.onCreate()
        val settingsRepo = SettingsRepository(this)
        appScope.launch {
            settingsRepo.settingsFlow.collect { currentSettings.value = it }
        }

        val httpClient = NgaHttpClient(
            cookieProvider = { currentSettings.value.cookieHeader },
            domainProvider = { currentSettings.value.domain }
        )
        val apiService = NgaApiService(httpClient)
        val database = NgaDatabase.create(this)
        val aiClient = AiSummaryClient()

        repository = NgaRepository(
            context = this,
            api = apiService,
            dao = database.ngaDao(),
            settingsRepo = settingsRepo,
            aiClient = aiClient
        )
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .crossfade(true)
            .build()
    }
}
