package com.example

import com.example.data.local.DownloadEntity
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.ui.navigation.Screen
import com.example.util.NetworkConnectionType
import com.example.util.NetworkStateInfo
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun testNetworkStateInfoDefault() {
        val defaultState = NetworkStateInfo()
        assertFalse(defaultState.isConnected)
        assertFalse(defaultState.hasInternet)
        assertEquals(NetworkConnectionType.NONE, defaultState.type)
    }

    @Test
    fun testNetworkStateInfoWifi() {
        val wifiState = NetworkStateInfo(
            isConnected = true,
            type = NetworkConnectionType.WIFI,
            isMetered = false,
            hasInternet = true
        )
        assertTrue(wifiState.isConnected)
        assertTrue(wifiState.hasInternet)
        assertFalse(wifiState.isMetered)
        assertEquals(NetworkConnectionType.WIFI, wifiState.type)
    }

    @Test
    fun testNetworkStateInfoCellular() {
        val cellState = NetworkStateInfo(
            isConnected = true,
            type = NetworkConnectionType.CELLULAR,
            isMetered = true,
            hasInternet = true
        )
        assertTrue(cellState.isConnected)
        assertTrue(cellState.hasInternet)
        assertTrue(cellState.isMetered)
        assertEquals(NetworkConnectionType.CELLULAR, cellState.type)
    }

    @Test
    fun testDownloadEntityFavoriteDefault() {
        val entity = DownloadEntity(
            title = "Test Video",
            originalVideoUrl = "https://example.com/test.mp4",
            downloadUrl = "https://example.com/test.mp4",
            mediaType = MediaType.VIDEO,
            quality = "1080p",
            format = "mp4",
            filePath = "/storage/test.mp4",
            status = DownloadStatus.COMPLETED
        )
        assertFalse(entity.isFavorite)

        val favoriteEntity = entity.copy(isFavorite = true)
        assertTrue(favoriteEntity.isFavorite)
    }

    @Test
    fun testDownloaderNavigationScreen() {
        val downloaderScreen = Screen.DOWNLOADER
        assertEquals("downloader", downloaderScreen.route)
        assertEquals("Downloader", downloaderScreen.title)
    }
}
