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

    @Test
    fun liveTvCandidateUrls_buildsTsHlsAndExtensionlessFallbacks() {
        val urlsTsPreferred = com.example.player.EdenPlayerManager.buildLiveCandidateUrls(
            "http://rv.saidisat.com/live/alice/pass/1001.m3u8",
            "ts"
        )
        assertEquals(
            listOf(
                "http://rv.saidisat.com/live/alice/pass/1001.ts",
                "http://rv.saidisat.com/live/alice/pass/1001.m3u8",
                "http://rv.saidisat.com/live/alice/pass/1001"
            ),
            urlsTsPreferred
        )

        val urlsHlsPreferred = com.example.player.EdenPlayerManager.buildLiveCandidateUrls(
            "http://rv.saidisat.com/live/alice/pass/1001.ts",
            "m3u8"
        )
        assertEquals(
            listOf(
                "http://rv.saidisat.com/live/alice/pass/1001.m3u8",
                "http://rv.saidisat.com/live/alice/pass/1001.ts",
                "http://rv.saidisat.com/live/alice/pass/1001"
            ),
            urlsHlsPreferred
        )
    }

    @Test
    fun onlineSubtitleRepository_parsesSeriesTitleAndSubtitlesJson() {
        val parsedSeries = com.example.data.remote.OnlineSubtitleRepository.parseMediaTitleAndEpisode(
            "FR | Breaking Bad · S2E5 Breakage"
        )
        assertEquals("Breaking Bad", parsedSeries.cleanTitle)
        assertEquals(2, parsedSeries.season)
        assertEquals(5, parsedSeries.episode)

        val parsedMovie = com.example.data.remote.OnlineSubtitleRepository.parseMediaTitleAndEpisode(
            "[4K] Inception (2010) MULTI"
        )
        assertEquals("Inception", parsedMovie.cleanTitle)
        assertEquals(null, parsedMovie.season)
        assertEquals(null, parsedMovie.episode)

        val imdbSample = """{"d":[{"id":"tt1375666","l":"Inception","qid":"movie"},{"id":"tt0903747","l":"Breaking Bad","qid":"tvSeries"}]}"""
        val matches = com.example.data.remote.OnlineSubtitleRepository.parseImdbSuggestionJson(imdbSample)
        assertEquals(2, matches.size)
        assertEquals("tt1375666", matches[0].imdbId)
        assertEquals(false, matches[0].isSeries)
        assertEquals("tt0903747", matches[1].imdbId)
        assertEquals(true, matches[1].isSeries)

        val subSample = """{"subtitles":[{"id":"1","url":"https://subs.example.com/1.srt","lang":"fre","format":"srt","filename":"Inception.FR.srt"},{"id":"2","url":"https://subs.example.com/2.vtt","lang":"eng","format":"vtt","filename":"Inception.EN.vtt"}]}"""
        val subs = com.example.data.remote.OnlineSubtitleRepository.parseOpenSubtitlesJson(subSample)
        assertEquals(2, subs.size)
        assertEquals("Français", subs[0].languageName)
        assertEquals("vtt", subs[1].format)
        assertEquals(true, com.example.data.remote.OnlineSubtitleRepository.matchesLanguageFilter("fre", "fre"))
        assertEquals(false, com.example.data.remote.OnlineSubtitleRepository.matchesLanguageFilter("eng", "fre"))
    }
}
