package ru.playlistmaker
import org.junit.Assert.assertEquals
import org.junit.Test
class NavigationTest { @Test fun backReturnsToParent() { assertEquals(Screen.HOME,backFrom(Screen.LIBRARY));assertEquals(Screen.LIBRARY,backFrom(Screen.PLAYLIST));assertEquals(Screen.SEARCH,backFrom(Screen.TRACK)) } }
