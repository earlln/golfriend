package com.earlln.golfriend.network

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class OverpassException(message: String) : Exception(message)

/** Minimal client for the public OSM Overpass API — no extra HTTP dependency needed. */
object OverpassClient {
    private const val ENDPOINT = "https://overpass-api.de/api/interpreter"

    fun query(overpassQl: String): String {
        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15_000
            // An area-wide course listing takes noticeably longer than a
            // fetch around one point, and timing out is worse than waiting.
            connection.readTimeout = 70_000
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")

            connection.outputStream.use { output ->
                val body = "data=" + URLEncoder.encode(overpassQl, "UTF-8")
                output.write(body.toByteArray(StandardCharsets.UTF_8))
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw OverpassException("Overpass API 요청 실패 (HTTP $responseCode)")
            }
            return connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
