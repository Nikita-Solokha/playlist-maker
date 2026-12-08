package ru.playlistmaker

import android.app.Application
import androidx.room.Room
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.context.startKoin
import org.koin.dsl.module
import ru.playlistmaker.data.AppDatabase
import ru.playlistmaker.data.ItunesApi
import ru.playlistmaker.data.ItunesClient
import ru.playlistmaker.data.MIGRATION_1_2
import ru.playlistmaker.data.MusicRepositoryImpl
import ru.playlistmaker.data.NetworkClient
import ru.playlistmaker.data.SearchHistory
import ru.playlistmaker.data.TracksRepositoryImpl
import ru.playlistmaker.domain.MusicRepository
import ru.playlistmaker.domain.SearchHistoryRepository
import ru.playlistmaker.domain.TracksRepository
import ru.playlistmaker.ui.SearchViewModel
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class PlaylistApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@PlaylistApplication)
            modules(module {
                single { Room.databaseBuilder(androidContext(), AppDatabase::class.java, "music.db").addMigrations(MIGRATION_1_2).build() }
                single { get<AppDatabase>().music() }
                single<MusicRepository> { MusicRepositoryImpl(get()) }
                single { Retrofit.Builder().baseUrl("https://itunes.apple.com/").addConverterFactory(GsonConverterFactory.create()).build().create(ItunesApi::class.java) }
                single<NetworkClient> { ItunesClient(get()) }
                single<TracksRepository> { TracksRepositoryImpl(get(), get()) }
                single<SearchHistoryRepository> { SearchHistory(androidContext()) }
                viewModel { SearchViewModel(get(), get(), get()) }
            })
        }
    }
}
