package com.sosauce.lounge.core.di

import com.sosauce.lounge.core.datastore.BrowsePreferences
import com.sosauce.lounge.core.datastore.preferences
import com.sosauce.lounge.core.network.LoungeApi
import com.sosauce.lounge.core.network.createHttpClient
import com.sosauce.lounge.core.session.SessionStore
import com.sosauce.lounge.core.session.TokenCipher
import com.sosauce.lounge.features.browse.BrowseViewModel
import com.sosauce.lounge.features.login.LoginViewModel
import com.sosauce.lounge.features.picker.FolderPickerViewModel
import com.sosauce.lounge.features.preview.PreviewViewModel
import com.sosauce.lounge.features.settings.SettingsViewModel
import com.sosauce.lounge.features.transfers.Downloader
import com.sosauce.lounge.features.transfers.DownloadsFolder
import com.sosauce.lounge.features.transfers.TransferManager
import com.sosauce.lounge.features.transfers.TransferNotifications
import com.sosauce.lounge.features.transfers.TransferStore
import com.sosauce.lounge.features.transfers.TransfersViewModel
import com.sosauce.lounge.features.transfers.Uploader
import com.sosauce.lounge.features.trash.TrashViewModel
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appModule = module {
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { androidContext().preferences }

    singleOf(::TokenCipher)
    singleOf(::SessionStore)
    singleOf(::BrowsePreferences)
    single {
        val sessionStore = get<SessionStore>()
        createHttpClient(OkHttp.create(), sessionStore.session, sessionStore::expire)
    }
    single { LoungeApi(get(), get<SessionStore>().session) }

    singleOf(::TransferStore)
    singleOf(::DownloadsFolder)
    singleOf(::TransferNotifications)
    singleOf(::Uploader)
    singleOf(::Downloader)
    singleOf(::TransferManager)

    viewModelOf(::LoginViewModel)
    viewModelOf(::BrowseViewModel)
    viewModelOf(::FolderPickerViewModel)
    viewModelOf(::PreviewViewModel)
    viewModelOf(::TrashViewModel)
    viewModelOf(::TransfersViewModel)
    viewModelOf(::SettingsViewModel)
}
