package com.iptv.ultimate.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class XtreamRepository {
    data class LoginResult(
        val channels: List<Channel>,
        val series: List<SeriesItem>,
        val accountStatus: String
    )

    fun login(server: String, username: String, password: String): LoginResult {
        require(server.startsWith("http://") || server.startsWith("https://")) {
            "Sunucu adresi http:// veya https:// ile başlamalı."
        }
        require(username.isNotBlank() && password.isNotBlank()) {
            "Kullanıcı adı ve şifre zorunludur."
        }

        val baseUrl = server.trim().trimEnd('/')
        val query = "username=${encode(username)}&password=${encode(password)}"
        val account = getObject("$baseUrl/player_api.php?$query")
        val userInfo = account.optJSONObject("user_info")
            ?: throw IllegalStateException("Sunucu Xtream Codes hesabı döndürmedi.")
        require(userInfo.optInt("auth", 0) == 1) { "Kullanıcı adı veya şifre geçersiz." }
        val status = userInfo.optString("status", "Aktif")

        val categoriesJson = getArray("$baseUrl/player_api.php?$query&action=get_live_categories")
        val categories = mutableMapOf<String, String>()
        for (i in 0 until categoriesJson.length()) {
            val item = categoriesJson.optJSONObject(i) ?: continue
            val id = item.optString("category_id")
            if (id.isNotBlank()) categories[id] = item.optString("category_name", "Diğer")
        }

        val streams = getArray("$baseUrl/player_api.php?$query&action=get_live_streams")
        val channels = mutableListOf<Channel>()
        for (i in 0 until streams.length()) {
            val item = streams.optJSONObject(i) ?: continue
            val streamId = item.optString("stream_id")
            if (streamId.isBlank()) continue
            val extension = item.optString("container_extension", "ts")
                .ifBlank { "ts" }.removePrefix(".")
            val streamUrl = "$baseUrl/live/${encodePath(username)}/${encodePath(password)}/$streamId.$extension"
            val categoryId = item.optString("category_id")
            channels += Channel(
                id = "xtream_$streamId",
                name = item.optString("name", "Kanal $streamId"),
                url = streamUrl,
                group = categories[categoryId] ?: "Diğer",
                logo = item.optString("stream_icon").takeIf { it.startsWith("http") },
                tvgId = item.optString("epg_channel_id").ifBlank { null }
            )
        }
        val vodCategoriesJson = getArray("$baseUrl/player_api.php?$query&action=get_vod_categories")
        val vodCategories = mutableMapOf<String, String>()
        for (i in 0 until vodCategoriesJson.length()) {
            val item = vodCategoriesJson.optJSONObject(i) ?: continue
            val id = item.optString("category_id")
            if (id.isNotBlank()) vodCategories[id] = item.optString("category_name", "Filmler")
        }

        val movies = getArray("$baseUrl/player_api.php?$query&action=get_vod_streams")
        for (i in 0 until movies.length()) {
            val item = movies.optJSONObject(i) ?: continue
            val streamId = item.optString("stream_id")
            if (streamId.isBlank()) continue
            val extension = item.optString("container_extension", "mp4")
                .ifBlank { "mp4" }.removePrefix(".")
            val categoryId = item.optString("category_id")
            channels += Channel(
                id = "xtream_movie_$streamId",
                name = item.optString("name", "Film $streamId"),
                url = "$baseUrl/movie/${encodePath(username)}/${encodePath(password)}/$streamId.$extension",
                group = vodCategories[categoryId] ?: "Filmler",
                logo = item.optString("stream_icon").takeIf { it.startsWith("http") },
                mediaType = "movie"
            )
        }
        val seriesCategoriesJson = runCatching { getArray("$baseUrl/player_api.php?$query&action=get_series_categories") }.getOrElse { JSONArray() }
        val seriesCategories = mutableMapOf<String, String>()
        for (i in 0 until seriesCategoriesJson.length()) {
            val item = seriesCategoriesJson.optJSONObject(i) ?: continue
            val id = item.optString("category_id")
            if (id.isNotBlank()) seriesCategories[id] = item.optString("category_name", "Diziler")
        }
        val seriesJson = runCatching { getArray("$baseUrl/player_api.php?$query&action=get_series") }.getOrElse { JSONArray() }
        val series = mutableListOf<SeriesItem>()
        for (i in 0 until seriesJson.length()) {
            val item = seriesJson.optJSONObject(i) ?: continue
            val id = item.optString("series_id")
            if (id.isBlank()) continue
            val categoryId = item.optString("category_id")
            series += SeriesItem(
                id = id,
                name = item.optString("name", "Dizi $id"),
                category = seriesCategories[categoryId] ?: "Diziler",
                cover = item.optString("cover").takeIf { it.startsWith("http") },
                server = baseUrl,
                username = username,
                password = password
            )
        }
        return LoginResult(channels, series, status)
    }

    fun loadSeriesEpisodes(series: SeriesItem): List<Channel> {
        val query = "username=${encode(series.username)}&password=${encode(series.password)}"
        val info = getObject("${series.server}/player_api.php?$query&action=get_series_info&series_id=${encode(series.id)}")
        val seasons = info.optJSONObject("episodes") ?: JSONObject()
        val episodes = mutableListOf<Channel>()
        val seasonKeys = seasons.keys()
        while (seasonKeys.hasNext()) {
            val seasonKey = seasonKeys.next()
            val seasonItems = seasons.optJSONArray(seasonKey) ?: continue
            for (i in 0 until seasonItems.length()) {
                val item = seasonItems.optJSONObject(i) ?: continue
                val episodeId = item.optString("id")
                if (episodeId.isBlank()) continue
                val extension = item.optString("container_extension", "mp4").ifBlank { "mp4" }.removePrefix(".")
                val episodeNumber = item.optString("episode_num", (i + 1).toString())
                val episodeName = item.optString("title", "Bölüm $episodeNumber")
                episodes += Channel(
                    id = "series_${series.id}_$episodeId",
                    name = "S$seasonKey • $episodeName",
                    url = "${series.server}/series/${encodePath(series.username)}/${encodePath(series.password)}/$episodeId.$extension",
                    group = series.name,
                    mediaType = "episode"
                )
            }
        }
        return episodes
    }

    private fun getObject(address: String): JSONObject {
        val text = requestText(address)
        return JSONObject(text.trim())
    }

    private fun getArray(address: String): JSONArray {
        val trimmed = requestText(address).trim()
        if (trimmed.startsWith("[")) return JSONArray(trimmed)
        val objectValue = JSONObject(trimmed)
        return objectValue.optJSONArray("data") ?: JSONArray()
    }

    private fun requestText(address: String): String {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 25000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "IPTV-Ultimate/1.0")
        }
        try {
            val code = connection.responseCode
            require(code in 200..299) { "Xtream sunucusu HTTP $code hatası döndürdü." }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun encodePath(value: String): String =
        encode(value).replace("+", "%20")
}
