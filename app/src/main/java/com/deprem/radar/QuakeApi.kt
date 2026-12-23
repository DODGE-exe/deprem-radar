package com.deprem.radar

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object QuakeApi {

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "DepremRadar/1.0")
        try {
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** Dünya: USGS GeoJSON, son 24 saat, M2.5+ (dakikalar içinde güncellenir). */
    fun world(): List<Quake> = parseWorld(
        get("https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/2.5_day.geojson")
    )

    fun parseWorld(text: String): List<Quake> {
        val json = JSONObject(text)
        val feats = json.getJSONArray("features")
        val out = ArrayList<Quake>()
        for (i in 0 until feats.length()) {
            val f = feats.getJSONObject(i)
            val p = f.getJSONObject("properties")
            val mag = p.optDouble("mag", Double.NaN)
            if (mag.isNaN()) continue
            val c = f.getJSONObject("geometry").getJSONArray("coordinates")
            out.add(
                Quake(
                    id = f.optString("id"),
                    time = p.optLong("time"),
                    lat = c.getDouble(1),
                    lon = c.getDouble(0),
                    depthKm = c.optDouble(2, 0.0),
                    mag = mag,
                    place = p.optString("place", "Bilinmiyor"),
                    source = "USGS"
                )
            )
        }
        return out.sortedByDescending { it.time }
    }

    /** Türkiye: AFAD resmi deprem servisi, son 7 gün. Tarihler UTC varsayılır. */
    fun turkey(): List<Quake> {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        val now = System.currentTimeMillis()
        val start = fmt.format(Date(now - 7L * 24 * 3600 * 1000))
        val end = fmt.format(Date(now))
        val url = "https://deprem.afad.gov.tr/apiv2/event/filter" +
                "?start=$start&end=$end&orderby=timedesc&limit=500"
        return parseTurkey(get(url))
    }

    fun parseTurkey(text: String): List<Quake> {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        val arr = JSONArray(text)
        val out = ArrayList<Quake>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val lat = o.optString("latitude").toDoubleOrNull() ?: continue
            val lon = o.optString("longitude").toDoubleOrNull() ?: continue
            val mag = o.optString("magnitude").toDoubleOrNull() ?: continue
            // Türkiye ve yakın çevresi
            if (lat !in 35.5..42.5 || lon !in 25.5..45.0) continue
            val dateStr = o.optString("date").replace(' ', 'T')
            val t = try {
                fmt.parse(dateStr.take(19))?.time ?: continue
            } catch (e: Exception) {
                continue
            }
            val loc = o.optString("location").ifBlank { o.optString("province", "Bilinmiyor") }
            out.add(
                Quake(
                    id = o.optString("eventID", "$t-$lat-$lon"),
                    time = t,
                    lat = lat,
                    lon = lon,
                    depthKm = o.optString("depth").toDoubleOrNull() ?: 0.0,
                    mag = mag,
                    place = loc,
                    source = "AFAD"
                )
            )
        }
        return out.sortedByDescending { it.time }
    }
}
