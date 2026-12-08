package ru.playlistmaker

import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = PlaylistApplication::class)
class ApplicationTest {
    @After fun stop() { stopKoin() }
    @Test fun applicationProvidesSearchViewModel() {
        ApplicationProvider.getApplicationContext<PlaylistApplication>()
        assertNotNull(GlobalContext.get().get<SearchViewModel>())
    }
}
