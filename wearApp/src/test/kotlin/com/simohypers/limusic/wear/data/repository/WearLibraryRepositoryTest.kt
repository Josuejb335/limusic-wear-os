package com.simohypers.limusic.wear.data.repository

import com.simohypers.limusic.kotlinytmusicscraper.models.response.PlayerResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WearLibraryRepositoryTest {
    private fun format(itag: Int, bitrate: Int, url: String? = "https://example.com/$itag", width: Int? = null) =
        PlayerResponse.StreamingData.Format(
            itag = itag,
            url = url,
            mimeType = "audio/mp4",
            bitrate = bitrate,
            width = width,
            height = null,
            contentLength = null,
            quality = "tiny",
            fps = null,
            qualityLabel = null,
            averageBitrate = bitrate,
            audioQuality = "AUDIO_QUALITY_LOW",
            approxDurationMs = "180000",
            audioSampleRate = 48000,
            audioChannels = 2,
            loudnessDb = null,
            lastModified = null,
            signatureCipher = null,
        )

    @Test
    fun lowQualityPrefersCompactAudioUnder80kbps() {
        val formats = listOf(format(249, 48_000), format(250, 64_000), format(140, 128_000), format(18, 500_000, width = 640))
        val picked = WearLibraryRepository.pickBestWatchAudioFormat(formats, lowQuality = true)
        assertEquals(250, picked?.itag)
    }

    @Test
    fun standardQualityPrefersUpTo160kbps() {
        val formats = listOf(format(249, 48_000), format(140, 128_000), format(251, 192_000))
        val picked = WearLibraryRepository.pickBestWatchAudioFormat(formats, lowQuality = false)
        assertEquals(140, picked?.itag)
    }

    @Test
    fun ignoresVideoOrNullUrlFormats() {
        val formats = listOf(format(18, 128_000, width = 640), format(140, 128_000, url = null))
        assertNull(WearLibraryRepository.pickBestWatchAudioFormat(formats, lowQuality = true))
    }
}
