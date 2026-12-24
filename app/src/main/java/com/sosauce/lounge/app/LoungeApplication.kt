package com.sosauce.lounge.app

import android.app.Application
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.sosauce.lounge.core.di.appModule
import com.sosauce.lounge.features.transfers.TransferManager
import io.ktor.client.HttpClient
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class LoungeApplication : Application(), SingletonImageLoader.Factory, Configuration.Provider {
    private val httpClient by inject<HttpClient>()
    private val transferManager by inject<TransferManager>()

    override val workManagerConfiguration: Configuration = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@LoungeApplication)
            modules(appModule)
        }
        transferManager.deleteOrphanedStagedFiles()
    }

    @OptIn(ExperimentalCoilApi::class)
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory(httpClient)) }
            .build()
}
