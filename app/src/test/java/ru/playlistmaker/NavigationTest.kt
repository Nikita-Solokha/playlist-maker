package ru.playlistmaker
import org.junit.Assert.assertEquals
import org.junit.Test
class NavigationTest { @Test fun backReturnsToHomeFromEveryScreen() { Screen.entries.forEach { assertEquals(Screen.HOME, backFrom(it)) } } }
