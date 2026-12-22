package com.iptv.ultimate.data

import org.junit.Assert.assertEquals
import org.junit.Test

class M3uParserTest {
    @Test
    fun parsesChannelMetadataAndStreamUrl() {
        val input = """
            #EXTM3U
            #EXTINF:-1 tvg-logo="https://example.com/logo.png" tvg-id="example.news" group-title="Haber",Örnek, Haber
            https://example.com/live.m3u8
        """.trimIndent()

        val channels = M3uParser.parse(input)

        assertEquals(1, channels.size)
        assertEquals("Örnek, Haber", channels.first().name)
        assertEquals("Haber", channels.first().group)
        assertEquals("https://example.com/logo.png", channels.first().logo)
        assertEquals("example.news", channels.first().tvgId)
        assertEquals("https://example.com/live.m3u8", channels.first().url)
    }

    @Test
    fun ignoresEntriesWithoutHttpStreamUrl() {
        val input = """
            #EXTM3U
            #EXTINF:-1,Boş kanal
            not-a-url
        """.trimIndent()

        assertEquals(0, M3uParser.parse(input).size)
    }
}
