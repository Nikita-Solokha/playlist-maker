package ru.playlistmaker

import android.app.Application
import androidx.room.Room
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidApplication
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.context.startKoin
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class PlaylistApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@PlaylistApplication)
            modules(module {
                single { Room.databaseBuilder(androidContext(), AppDatabase::class.java, "music.db").build() }
                single { get<AppDatabase>().music() }
                single { MusicRepository(get()) }
                single { Retrofit.Builder().baseUrl("https://itunes.apple.com/").addConverterFactory(GsonConverterFactory.create()).build().create(ItunesApi::class.java) }
                single<NetworkClient> { ItunesClient(get()) }
                single<TracksRepository> { TracksRepositoryImpl(get(), get()) }
                single { SearchHistory(androidContext()) }
                viewModel { SearchViewModel(androidApplication(), get(), get(), get()) }
            })
        }
    }
}
