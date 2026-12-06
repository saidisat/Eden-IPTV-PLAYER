package com.example

import com.example.data.local.MediaType
import com.example.data.remote.M3uPlusParser
import com.example.data.remote.XtreamApiClient
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test

class M3uAndXtreamParserTest {

    @Test
    fun parseM3uPlus_extractsHeaderEpgAttributesVlcOptsAndMediaTypes() {
        val sample = """
            #EXTM3U url-tvg="https://epg.example.com/guide.xml"
            #EXTINF:-1 tvg-id="bbc1.uk" tvg-name="BBC One" tvg-logo="https://img.example.com/bbc1.png" group-title="UK News, Live" tvg-chno="101",BBC One HD
            #EXTVLCOPT:http-user-agent=CustomUA/2.0
            #EXTVLCOPT:http-referrer=https://ref.example.com/
            https://stream.example.com/live/bbc1.m3u8
            #EXTINF:-1 tvg-logo="https://img.example.com/movie.jpg" group-title="Cinema",Action Movie
            http://vod.example.com/movie/user/pass/5541.mkv
            #EXTINF:-1 group-title="Series",Pilot Episode
            http://vod.example.com/series/user/pass/9001.mp4
        """.trimIndent()

        val parsed = M3uPlusParser().parse(sample.byteInputStream())
        assertEquals("https://epg.example.com/guide.xml", parsed.epgUrl)
        assertEquals(3, parsed.items.size)

        val live = parsed.items[0]
        assertEquals("BBC One HD", live.name)
        assertEquals("bbc1.uk", live.tvgId)
        assertEquals("UK News, Live", live.groupTitle)
        assertEquals(101, live.channelNumber)
        assertEquals("CustomUA/2.0", live.userAgent)
        assertEquals("https://ref.example.com/", live.referrer)
        assertEquals(MediaType.LIVE, live.mediaType)

        val vod = parsed.items[1]
        assertEquals(MediaType.VOD, vod.mediaType)
        assertEquals("mkv", vod.containerExtension)

        val series = parsed.items[2]
        assertEquals(MediaType.SERIES, series.mediaType)
        assertEquals("mp4", series.containerExtension)
    }

    @Test
    fun xtreamClient_normalizesUrlsAndBuildsStreamEndpoints() {
        val client = XtreamApiClient(OkHttpClient())
        assertEquals("http://tv.example.com:8080", client.normalizeServerUrl("tv.example.com:8080/player_api.php"))
        assertEquals("https://iptv.example.net", client.normalizeServerUrl("https://iptv.example.net/"))

        assertEquals(
            "http://tv.example.com:8080/live/alice/secret/1234.m3u8",
            client.buildLiveStreamUrl("tv.example.com:8080/", "alice", "secret", "1234", "m3u8")
        )
        assertEquals(
            "http://tv.example.com:8080/movie/alice/secret/5678.mkv",
            client.buildVodStreamUrl("tv.example.com:8080", "alice", "secret", "5678", "mkv")
        )
        assertEquals(
            "http://tv.example.com:8080/series/alice/secret/999.mp4",
            client.buildSeriesEpisodeUrl("tv.example.com:8080", "alice", "secret", "999", "mp4")
        )
    }

    @Test
    fun integratedPortalHost_buildsExpectedEndpoints() {
        val client = XtreamApiClient(OkHttpClient())
        assertEquals("http://rv.saidisat.com", client.normalizeServerUrl(XtreamApiClient.INTEGRATED_PORTAL_URL))
        assertEquals(
            "http://rv.saidisat.com/live/demo/pass123/42.m3u8",
            client.buildLiveStreamUrl(XtreamApiClient.INTEGRATED_PORTAL_URL, "demo", "pass123", "42", "m3u8")
        )
    }
}
