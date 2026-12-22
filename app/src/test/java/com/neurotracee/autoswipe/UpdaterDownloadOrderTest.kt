package com.neurotracee.autoswipe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterDownloadOrderTest {

    @Test
    fun autoDownloadStartsWithChannelThatJustSucceeded() {
        val urls = Updater.downloadCandidates("1.1.9.1002", "auto", "github")

        assertEquals(4, urls.size)
        assertTrue(urls.first().startsWith("https://github.com/neurotracee/auto-swipe/releases/download/"))
        assertTrue(urls.any { it.startsWith("https://gitee.com/bio234/auto-swipe/releases/download/") })
    }

    @Test
    fun autoDownloadKeepsOtherSourcesAsFallback() {
        val urls = Updater.downloadCandidates("1.1.9.1002", "auto", "cnb")

        assertEquals(4, urls.size)
        assertTrue(urls.first().startsWith("https://cnb.cool/neurotracee/auto-swipe/-/releases/download/"))
        assertTrue(urls.any { it.startsWith("https://github.com/neurotracee/auto-swipe/releases/download/") })
        assertTrue(urls.any { it.startsWith("https://gitee.com/bio234/auto-swipe/releases/download/") })
    }

    @Test
    fun forcedSourceIsNeverReordered() {
        val urls = Updater.downloadCandidates("1.1.9.1002", "cnb", "github")

        assertEquals(1, urls.size)
        assertTrue(urls.first().startsWith("https://cnb.cool/neurotracee/auto-swipe/-/releases/download/"))
        assertFalse(urls.any { it.contains("github.com") })
    }
}