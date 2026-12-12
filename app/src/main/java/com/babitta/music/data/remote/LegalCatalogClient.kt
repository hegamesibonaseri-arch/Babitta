package com.babitta.music.data.remote

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class LegalCatalogItem(
    val id: String,
    val title: String,
    val artist: String,
    val license: String,
    val provider: String,
    val mp3Url: String?,
    val flacUrl: String?,
    val artworkUrl: String?
) {
    fun preferredUrl(preferLossless: Boolean): String? =
        if (preferLossless) flacUrl ?: mp3Url else mp3Url ?: flacUrl

    fun preferredFormat(preferLossless: Boolean): String =
        if (preferLossless && flacUrl != null) "FLAC" else "MP3"
}

/**
 * Legal open-license music discovery client backed by the Internet Archive public API
 * (Creative Commons & Public Domain audio — zero API keys required).
 */
@Singleton
class LegalCatalogClient @Inject constructor(
    private val ioDispatcher: CoroutineDispatcher
) {
    suspend fun searchInternetArchive(query: String, limit: Int = 12): Result<List<LegalCatalogItem>> =
        withContext(ioDispatcher) {
            runCatching {
                val cleanQuery = query.trim().ifBlank { "ambient electronic instrumental" }
                val encodedQ = URLEncoder.encode(
                    "mediatype:(audio) AND (collection:(opensource_audio) OR collection:(netlabels)) AND ($cleanQuery)",
                    "UTF-8"
                )
                val searchUrl =
                    "https://archive.org/advancedsearch.php?q=$encodedQ&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=licenseurl&rows=$limit&output=json"

                val searchJson = fetchText(searchUrl)
                val docs = JSONObject(searchJson)
                    .optJSONObject("response")
                    ?.optJSONArray("docs")
                    ?: return@runCatching emptyList()

                val results = mutableListOf<LegalCatalogItem>()
                for (i in 0 until docs.length()) {
                    val doc = docs.optJSONObject(i) ?: continue
                    val identifier = doc.optString("identifier").takeIf { it.isNotBlank() } ?: continue
                    val title = doc.optString("title").takeIf { it.isNotBlank() } ?: identifier
                    val creator = doc.optString("creator").takeIf { it.isNotBlank() } ?: "Internet Archive Artist"
                    val licenseUrl = doc.optString("licenseurl").takeIf { it.isNotBlank() } ?: "Creative Commons / Public Domain"

                    val meta = resolveAudioFiles(identifier)
                    if (meta.first != null || meta.second != null) {
                        results.add(
                            LegalCatalogItem(
                                id = "ia_$identifier",
                                title = title,
                                artist = creator,
                                license = licenseUrl.substringAfterLast('/').ifBlank { "Open License" },
                                provider = "Internet Archive",
                                mp3Url = meta.first,
                                flacUrl = meta.second,
                                artworkUrl = "https://archive.org/services/img/$identifier"
                            )
                        )
                    }
                    if (results.size >= 8) break
                }
                results
            }
        }

    private fun resolveAudioFiles(identifier: String): Pair<String?, String?> {
        return runCatching {
            val metaJson = fetchText("https://archive.org/metadata/$identifier/files")
            val files = JSONObject(metaJson).optJSONArray("result") ?: return@runCatching null to null
            var mp3: String? = null
            var flac: String? = null

            for (i in 0 until files.length()) {
                val file = files.optJSONObject(i) ?: continue
                val name = file.optString("name")
                if (name.isBlank()) continue
                val lower = name.lowercase()
                val encodedName = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
                val url = "https://archive.org/download/$identifier/$encodedName"
                if (mp3 == null && lower.endsWith(".mp3")) mp3 = url
                if (flac == null && lower.endsWith(".flac")) flac = url
                if (mp3 != null && flac != null) break
            }
            mp3 to flac
        }.getOrDefault(null to null)
    }

    private fun fetchText(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 12_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "BabittaAudioPlayer/1.0 (Android)")
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
