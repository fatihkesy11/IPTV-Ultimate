package com.iptv.ultimate.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test
    fun supportsBomExtgrpAndTvgNameFallback() {
        val input = "\uFEFF" + """
            #EXTM3U
            #EXTINF:-1 tvg-name="Alternatif Kanal" tvg-id="alt.channel"
            #EXTGRP:Belgesel
            https://example.com/one.ts
            #EXTINF:-1,İkinci Kanal
            https://example.com/two.ts
        """.trimIndent()

        val channels = M3uParser.parse(input)

        assertEquals(2, channels.size)
        assertEquals("Alternatif Kanal", channels[0].name)
        assertEquals("Belgesel", channels[0].group)
        assertEquals("alt.channel", channels[0].tvgId)
        assertEquals("İkinci Kanal", channels[1].name)
        assertEquals("Diğer", channels[1].group)
        assertNull(channels[1].logo)
        assertNull(channels[1].tvgId)
    }

    @Test
    fun parsesAttributesRegardlessOfAttributeOrder() {
        val input = """
            #EXTM3U
            #EXTINF:-1 group-title="Spor" tvg-id="sport.1" tvg-logo="https://example.com/sport.png",Spor 1
            https://example.com/sport.m3u8
        """.trimIndent()

        val channel = M3uParser.parse(input).single()
        assertEquals("Spor", channel.group)
        assertEquals("sport.1", channel.tvgId)
        assertEquals("https://example.com/sport.png", channel.logo)
    }
    @Test
    fun identifiesXtreamM3uPlusMoviesAndSeriesEpisodes() {
        val input = """
            #EXTM3U
            #EXTINF:-1 group-title="Aksiyon",Örnek Film
            https://provider.example/movie/user/pass/123.mp4
            #EXTINF:-1 group-title="Dram",Örnek Dizi S01E01
            https://provider.example/series/user/pass/456.mkv
            #EXTINF:-1 group-title="Haber",Örnek Haber
            https://provider.example/live/user/pass/789.ts
        """.trimIndent()

        val channels = M3uParser.parse(input)

        assertEquals(listOf("movie", "episode", "live"), channels.map { it.mediaType })
    }

}
