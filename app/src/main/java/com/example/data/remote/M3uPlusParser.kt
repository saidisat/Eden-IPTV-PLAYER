package com.example.data.remote

import com.example.data.local.MediaType
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

data class ParsedM3uItem(
    val name: String,
    val streamUrl: String,
    val logoUrl: String,
    val groupTitle: String,
    val tvgId: String,
    val channelNumber: Int,
    val mediaType: MediaType,
    val userAgent: String,
    val referrer: String,
    val containerExtension: String
)

data class ParsedM3uPlaylist(
    val epgUrl: String,
    val items: List<ParsedM3uItem>
)

class M3uPlusParser {
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*"([^"]*)"""")

    fun parse(inputStream: InputStream): ParsedM3uPlaylist {
        val items = mutableListOf<ParsedM3uItem>()
        var headerEpgUrl = ""

        var pendingName = ""
        var pendingLogo = ""
        var pendingGroup = "Uncategorized"
        var pendingTvgId = ""
        var pendingChNo = 0
        var pendingUserAgent = ""
        var pendingReferrer = ""
        var hasExtInf = false

        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            var line: String?
            var autoChannelNumber = 1
            while (reader.readLine().also { line = it } != null) {
                val trimmed = line?.removePrefix("\uFEFF")?.trim() ?: continue
                if (trimmed.isEmpty()) continue

                when {
                    trimmed.startsWith("#EXTM3U", ignoreCase = true) -> {
                        val attrs = parseAttributes(trimmed)
                        headerEpgUrl = attrs["url-tvg"]
                            ?: attrs["x-tvg-url"]
                            ?: attrs["tvg-url"]
                            ?: ""
                    }

                    trimmed.startsWith("#EXTINF:", ignoreCase = true) -> {
                        val attrs = parseAttributes(trimmed)
                        val title = extractExtInfTitle(trimmed)
                        pendingTvgId = attrs["tvg-id"] ?: attrs["channel-id"] ?: ""
                        pendingLogo = attrs["tvg-logo"] ?: attrs["logo"] ?: ""
                        val groupAttr = attrs["group-title"]?.trim().orEmpty()
                        pendingGroup = groupAttr.ifBlank { "Uncategorized" }
                        val tvgName = attrs["tvg-name"]?.trim().orEmpty()
                        pendingName = title.ifBlank { tvgName }.ifBlank { "Channel $autoChannelNumber" }
                        pendingChNo = attrs["tvg-chno"]?.toIntOrNull() ?: autoChannelNumber
                        hasExtInf = true
                    }

                    trimmed.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = trimmed.substringAfter(":").trim()
                        if (grp.isNotBlank()) pendingGroup = grp
                    }

                    trimmed.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        val opt = trimmed.substringAfter(":").trim()
                        when {
                            opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                                pendingUserAgent = opt.substringAfter("=").trim()
                            }
                            opt.startsWith("http-referrer=", ignoreCase = true) ||
                                opt.startsWith("http-referer=", ignoreCase = true) -> {
                                pendingReferrer = opt.substringAfter("=").trim()
                            }
                        }
                    }

                    trimmed.startsWith("#KODIPROP:", ignoreCase = true) -> {
                        val prop = trimmed.substringAfter(":").trim()
                        if (prop.startsWith("http-user-agent=", ignoreCase = true)) {
                            pendingUserAgent = prop.substringAfter("=").trim()
                        }
                    }

                    trimmed.startsWith("#") -> {
                        // Other M3U directives/comments ignored safely
                    }

                    else -> {
                        if (isSupportedStreamUri(trimmed)) {
                            val finalName = if (hasExtInf) pendingName else "Stream $autoChannelNumber"
                            val mediaType = classifyMediaType(trimmed, pendingGroup)
                            val ext = extractExtension(trimmed)
                            items.add(
                                ParsedM3uItem(
                                    name = finalName,
                                    streamUrl = trimmed,
                                    logoUrl = pendingLogo,
                                    groupTitle = pendingGroup.ifBlank { "Uncategorized" },
                                    tvgId = pendingTvgId,
                                    channelNumber = if (pendingChNo > 0) pendingChNo else autoChannelNumber,
                                    mediaType = mediaType,
                                    userAgent = pendingUserAgent,
                                    referrer = pendingReferrer,
                                    containerExtension = ext
                                )
                            )
                            autoChannelNumber++
                        }
                        pendingName = ""
                        pendingLogo = ""
                        pendingGroup = "Uncategorized"
                        pendingTvgId = ""
                        pendingChNo = 0
                        pendingUserAgent = ""
                        pendingReferrer = ""
                        hasExtInf = false
                    }
                }
            }
        }

        return ParsedM3uPlaylist(epgUrl = headerEpgUrl, items = items)
    }

    private fun parseAttributes(line: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        attrRegex.findAll(line).forEach { match ->
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].trim()
            map[key] = value
        }
        return map
    }

    private fun extractExtInfTitle(line: String): String {
        var inQuotes = false
        var lastCommaOutsideQuotes = -1
        for (i in line.indices) {
            when (line[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) lastCommaOutsideQuotes = i
            }
        }
        return if (lastCommaOutsideQuotes != -1 && lastCommaOutsideQuotes + 1 < line.length) {
            line.substring(lastCommaOutsideQuotes + 1).trim()
        } else {
            ""
        }
    }

    private fun isSupportedStreamUri(uri: String): Boolean {
        val lower = uri.lowercase()
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("rtmp://") ||
            lower.startsWith("udp://") ||
            lower.startsWith("rtp://")
    }

    private fun classifyMediaType(url: String, groupTitle: String): MediaType {
        val lowerUrl = url.substringBefore('?').lowercase()
        val lowerGroup = groupTitle.lowercase()
        if (lowerUrl.contains("/series/") || lowerGroup.contains("series") || lowerGroup.contains("tv shows")) {
            return MediaType.SERIES
        }
        if (lowerUrl.contains("/movie/") ||
            lowerUrl.endsWith(".mp4") ||
            lowerUrl.endsWith(".mkv") ||
            lowerUrl.endsWith(".avi") ||
            lowerUrl.endsWith(".mov") ||
            lowerUrl.endsWith(".m4v")
        ) {
            return MediaType.VOD
        }
        return MediaType.LIVE
    }

    private fun extractExtension(url: String): String {
        val clean = url.substringBefore('?').substringAfterLast('/', "")
        val ext = clean.substringAfterLast('.', "").lowercase()
        return if (ext.length in 2..5) ext else ""
    }
}
