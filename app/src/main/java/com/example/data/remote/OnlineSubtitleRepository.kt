package com.example.data.remote

import android.content.Context
import android.net.Uri
import androidx.media3.common.MimeTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

data class OnlineSubtitleItem(
    val id: String,
    val url: String,
    val langCode: String,
    val languageName: String,
    val format: String,
    val fileName: String
)

data class DownloadedSubtitle(
    val fileUri: Uri,
    val mimeType: String,
    val label: String
)

data class ParsedMediaQuery(
    val cleanTitle: String,
    val season: Int? = null,
    val episode: Int? = null
)

data class ImdbSuggestionMatch(
    val imdbId: String,
    val title: String,
    val isSeries: Boolean
)

class OnlineSubtitleRepository(
    private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    suspend fun searchSubtitles(
        rawTitle: String,
        season: Int? = null,
        episode: Int? = null,
        langFilter: String = "ALL"
    ): Result<List<OnlineSubtitleItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = cleanSearchTitle(rawTitle)
            require(cleaned.isNotBlank()) { "Please enter a movie or series title" }

            val matches = fetchImdbMatches(cleaned, wantSeries = (season != null && episode != null))
            if (matches.isEmpty()) {
                return@runCatching emptyList()
            }

            val allResults = mutableListOf<OnlineSubtitleItem>()
            val seenUrls = hashSetOf<String>()

            for (match in matches.take(3)) {
                val subEndpoint = if (season != null && episode != null) {
                    "https://opensubtitles-v3.strem.io/subtitles/series/${match.imdbId}:$season:$episode.json"
                } else {
                    "https://opensubtitles-v3.strem.io/subtitles/movie/${match.imdbId}.json"
                }

                val jsonText = runCatching { executeGet(subEndpoint) }.getOrNull() ?: continue
                val parsed = parseOpenSubtitlesJson(jsonText, match.title)
                for (item in parsed) {
                    if (matchesLanguageFilter(item.langCode, langFilter) && seenUrls.add(item.url)) {
                        allResults.add(item)
                    }
                }
                if (allResults.size >= 25) break
            }

            allResults
        }
    }

    suspend fun downloadSubtitleToCache(
        url: String,
        preferredName: String
    ): Result<DownloadedSubtitle> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android) MAX-IPTV/1.0")
                .header("Accept", "*/*")
                .get()
                .build()

            val rawBytes = okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Subtitle download failed (HTTP ${response.code})")
                }
                response.body?.bytes() ?: throw IOException("Empty subtitle file")
            }

            val (subBytes, detectedExt) = extractSubtitleBytes(rawBytes, url, preferredName)
            if (subBytes.isEmpty()) {
                throw IOException("Downloaded subtitle file is empty")
            }

            val subDir = File(context.cacheDir, "subtitles").apply { mkdirs() }
            // Keep cache tidy
            subDir.listFiles()
                ?.sortedByDescending { it.lastModified() }
                ?.drop(20)
                ?.forEach { it.delete() }

            val safeName = preferredName
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .take(40)
                .ifBlank { "subtitle" }
            val outFile = File(subDir, "${safeName}_${System.currentTimeMillis()}.$detectedExt")
            outFile.writeBytes(subBytes)

            val mimeType = when (detectedExt) {
                "vtt" -> MimeTypes.TEXT_VTT
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }

            DownloadedSubtitle(
                fileUri = Uri.fromFile(outFile),
                mimeType = mimeType,
                label = preferredName.ifBlank { "Online Subtitle" }
            )
        }
    }

    private fun fetchImdbMatches(query: String, wantSeries: Boolean): List<ImdbSuggestionMatch> {
        val encoded = URLEncoder.encode(query.lowercase(Locale.US), "UTF-8").replace("+", "%20")
        val url = "https://v3.sg.media-imdb.com/suggestion/x/$encoded.json"
        val body = executeGet(url)
        val parsed = parseImdbSuggestionJson(body)
        return if (wantSeries) {
            parsed.sortedByDescending { it.isSeries }
        } else {
            parsed.sortedBy { it.isSeries }
        }
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android) MAX-IPTV/1.0")
            .header("Accept", "application/json, */*")
            .get()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            return response.body?.string() ?: throw IOException("Empty response")
        }
    }

    private fun extractSubtitleBytes(
        rawBytes: ByteArray,
        url: String,
        preferredName: String
    ): Pair<ByteArray, String> {
        val unarchivedBytes: ByteArray
        var extHint = inferExtensionFromName(preferredName, url)

        if (rawBytes.size >= 2 && rawBytes[0] == 0x1F.toByte() && rawBytes[1] == 0x8B.toByte()) {
            unarchivedBytes = GZIPInputStream(ByteArrayInputStream(rawBytes)).use { it.readBytes() }
        } else if (rawBytes.size >= 2 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()) {
            var extracted: ByteArray? = null
            ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val lower = entry.name.lowercase(Locale.US)
                    if (!entry.isDirectory && (lower.endsWith(".srt") || lower.endsWith(".vtt") || lower.endsWith(".ass") || lower.endsWith(".ssa"))) {
                        extHint = lower.substringAfterLast('.', "srt")
                        extracted = zis.readBytes()
                        break
                    }
                    entry = zis.nextEntry
                }
            }
            unarchivedBytes = extracted ?: rawBytes
        } else {
            unarchivedBytes = rawBytes
        }

        val headerText = unarchivedBytes.take(128).toByteArray().toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\r', '\n')
        val finalExt = when {
            headerText.startsWith("WEBVTT", ignoreCase = true) -> "vtt"
            headerText.startsWith("[Script Info]", ignoreCase = true) -> "ass"
            extHint == "vtt" || extHint == "ass" || extHint == "ssa" -> extHint
            else -> "srt"
        }
        return unarchivedBytes to finalExt
    }

    private fun inferExtensionFromName(name: String, url: String): String {
        val lowerName = name.lowercase(Locale.US)
        val lowerUrl = url.substringBefore('?').lowercase(Locale.US)
        return when {
            lowerName.endsWith(".vtt") || lowerUrl.endsWith(".vtt") -> "vtt"
            lowerName.endsWith(".ass") || lowerUrl.endsWith(".ass") -> "ass"
            lowerName.endsWith(".ssa") || lowerUrl.endsWith(".ssa") -> "ssa"
            else -> "srt"
        }
    }

    companion object {
        fun parseMediaTitleAndEpisode(rawTitle: String): ParsedMediaQuery {
            val trimmed = rawTitle.trim()
            if (trimmed.isBlank()) return ParsedMediaQuery("")

            // Match formats like "Breaking Bad · S1E2 Pilot" or "Show Name S01E02"
            val epRegex = Regex("""(?i)\bS(\d{1,2})\s*E(\d{1,3})\b""")
            val match = epRegex.find(trimmed)
            if (match != null) {
                val season = match.groupValues[1].toIntOrNull()
                val episode = match.groupValues[2].toIntOrNull()
                val beforeEp = trimmed.substring(0, match.range.first)
                    .trimEnd(' ', '-', '·', ':', '|', '.')
                return ParsedMediaQuery(
                    cleanTitle = cleanSearchTitle(beforeEp),
                    season = season,
                    episode = episode
                )
            }

            return ParsedMediaQuery(cleanTitle = cleanSearchTitle(trimmed))
        }

        fun cleanSearchTitle(raw: String): String {
            var t = raw.trim()
            // Remove IPTV country/quality prefixes like "FR | ", "EN - ", "4K | ", "[FR] "
            t = t.replace(Regex("""^(?:\[[A-Za-z0-9\s]+\]\s*|[A-Za-z]{2,4}\s*[|:\-]\s*)+"""), "")
            // Remove trailing year in brackets or parens e.g. "(2023)" or "[2023]"
            t = t.replace(Regex("""[\(\[]\d{4}[\)\]]"""), " ")
            // Remove common IPTV quality tags
            t = t.replace(Regex("""(?i)\b(4K|UHD|FHD|HD|SD|1080p|720p|HEVC|H265|MULTI|VOSTFR|FRENCH|TRUEFRENCH)\b"""), " ")
            return t.replace(Regex("""\s+"""), " ").trim()
        }

        fun parseImdbSuggestionJson(jsonText: String): List<ImdbSuggestionMatch> {
            val root = runCatching { Json.parseToJsonElement(jsonText).jsonObject }.getOrNull()
                ?: return emptyList()
            val arr = root["d"]?.jsonArray ?: return emptyList()
            val out = mutableListOf<ImdbSuggestionMatch>()
            for (el in arr) {
                val obj = runCatching { el.jsonObject }.getOrNull() ?: continue
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: ""
                val title = obj["l"]?.jsonPrimitive?.contentOrNull ?: ""
                if (id.startsWith("tt") && title.isNotBlank()) {
                    val qid = (obj["qid"]?.jsonPrimitive?.contentOrNull
                        ?: obj["q"]?.jsonPrimitive?.contentOrNull
                        ?: "").lowercase(Locale.US)
                    val isSeries = qid.contains("series") || qid.contains("tv")
                    out.add(ImdbSuggestionMatch(imdbId = id, title = title, isSeries = isSeries))
                }
            }
            return out
        }

        fun parseOpenSubtitlesJson(jsonText: String, fallbackLabel: String = "Subtitle"): List<OnlineSubtitleItem> {
            val root = runCatching { Json.parseToJsonElement(jsonText).jsonObject }.getOrNull()
                ?: return emptyList()
            val arr = root["subtitles"]?.jsonArray ?: return emptyList()
            val out = mutableListOf<OnlineSubtitleItem>()
            arr.forEachIndexed { idx, el ->
                val obj = runCatching { el.jsonObject }.getOrNull() ?: return@forEachIndexed
                val url = (obj["url"]?.jsonPrimitive?.contentOrNull ?: "").trim()
                if (url.isBlank()) return@forEachIndexed
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: url.hashCode().toString()
                val lang = (obj["lang"]?.jsonPrimitive?.contentOrNull ?: "und").lowercase(Locale.US)
                val format = (obj["format"]?.jsonPrimitive?.contentOrNull ?: "srt").ifBlank { "srt" }.lowercase(Locale.US)
                val filename = (obj["filename"]?.jsonPrimitive?.contentOrNull ?: "").ifBlank {
                    "${languageLabel(lang)} ($fallbackLabel) #$idx.$format"
                }
                out.add(
                    OnlineSubtitleItem(
                        id = id,
                        url = url,
                        langCode = lang,
                        languageName = languageLabel(lang),
                        format = format,
                        fileName = filename
                    )
                )
            }
            return out
        }

        fun matchesLanguageFilter(langCode: String, filter: String): Boolean {
            if (filter.equals("ALL", ignoreCase = true) || filter.isBlank()) return true
            val c = langCode.lowercase(Locale.US)
            return when (filter.lowercase(Locale.US)) {
                "fre", "fra", "fr" -> c in setOf("fre", "fra", "fr")
                "eng", "en" -> c in setOf("eng", "en")
                "ara", "ar" -> c in setOf("ara", "ar")
                "spa", "es" -> c in setOf("spa", "es")
                "ger", "deu", "de" -> c in setOf("ger", "deu", "de")
                "ita", "it" -> c in setOf("ita", "it")
                "por", "pob", "pt" -> c in setOf("por", "pob", "pt")
                "tur", "tr" -> c in setOf("tur", "tr")
                else -> c == filter.lowercase(Locale.US)
            }
        }

        fun languageLabel(code: String): String = when (code.lowercase(Locale.US)) {
            "fre", "fra", "fr" -> "Français"
            "eng", "en" -> "English"
            "ara", "ar" -> "العربية (Arabic)"
            "spa", "es" -> "Español"
            "ger", "deu", "de" -> "Deutsch"
            "ita", "it" -> "Italiano"
            "por", "pt" -> "Português"
            "pob" -> "Português (BR)"
            "tur", "tr" -> "Türkçe"
            "dut", "nld", "nl" -> "Nederlands"
            "rus", "ru" -> "Русский"
            else -> code.uppercase(Locale.US).ifBlank { "Unknown" }
        }
    }
}
