package com.example.data.remote

import com.example.data.local.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

class XmltvParser {
    fun parse(
        inputStream: InputStream,
        playlistId: Long,
        windowStartMs: Long = System.currentTimeMillis() - 3_600_000L,
        windowEndMs: Long = System.currentTimeMillis() + 48 * 3_600_000L,
        onBatch: (List<EpgProgramEntity>) -> Unit
    ) {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(inputStream, null)

        var eventType = parser.eventType
        var currentChannelId = ""
        var currentStartMs = 0L
        var currentEndMs = 0L
        var currentTitle = ""
        var currentDesc = ""
        var insideProgramme = false
        var currentTag = ""

        val batch = ArrayList<EpgProgramEntity>(500)

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty().lowercase()
                    if (currentTag == "programme") {
                        insideProgramme = true
                        currentChannelId = parser.getAttributeValue(null, "channel").orEmpty()
                        currentStartMs = parseXmltvDate(parser.getAttributeValue(null, "start").orEmpty())
                        currentEndMs = parseXmltvDate(parser.getAttributeValue(null, "stop").orEmpty())
                        currentTitle = ""
                        currentDesc = ""
                    }
                }

                XmlPullParser.TEXT -> {
                    if (insideProgramme) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> currentTitle += text
                            "desc" -> currentDesc += text
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val endName = parser.name.orEmpty().lowercase()
                    if (endName == "programme" && insideProgramme) {
                        if (currentChannelId.isNotBlank() &&
                            currentTitle.isNotBlank() &&
                            currentEndMs > windowStartMs &&
                            currentStartMs < windowEndMs &&
                            currentEndMs > currentStartMs
                        ) {
                            batch.add(
                                EpgProgramEntity(
                                    playlistId = playlistId,
                                    epgChannelId = currentChannelId,
                                    title = currentTitle.trim(),
                                    description = currentDesc.trim(),
                                    startTimeMs = currentStartMs,
                                    endTimeMs = currentEndMs
                                )
                            )
                            if (batch.size >= 500) {
                                onBatch(batch.toList())
                                batch.clear()
                            }
                        }
                        insideProgramme = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }

        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
        }
    }

    private fun parseXmltvDate(raw: String): Long {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return 0L
        val patterns = listOf(
            "yyyyMMddHHmmss Z",
            "yyyyMMddHHmmssZ",
            "yyyyMMddHHmmss"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }
}
