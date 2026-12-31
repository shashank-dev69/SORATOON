package com.soratoon.app.data

import com.lagradost.cloudstream3.USER_AGENT
import com.soratoon.app.ui.StreamOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class M3uChannel(
    val name: String,
    val group: String,
    val logoUrl: String? = null,
    val language: String? = null,
    val streams: List<StreamOption>
)

data class M3uPlaylistResult(
    val categories: List<String>,
    val channelsByCategory: Map<String, List<M3uChannel>>,
    val allChannels: List<M3uChannel>
)

object M3uPlaylistLoader {

    private val http = OkHttpClient.Builder()
        .dns(CloudflareDns)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun loadPlaylist(url: String): Result<M3uPlaylistResult> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url.trim())
                .header("User-Agent", "TiviMate/4.7.0")
                .build()
            val body = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code} loading M3U")
                resp.body.string()
            }
            parse(body)
        }
    }

    fun parse(content: String): M3uPlaylistResult {
        val groupedChannels = LinkedHashMap<String, MutableMap<String, M3uChannelBuilder>>()

        var pendingName = ""
        var pendingGroup = "General"
        var pendingLogo: String? = null
        var pendingLang: String? = null
        var pendingUserAgent: String? = null
        var pendingReferer: String? = null
        var pendingHeaders = mutableMapOf<String, String>()
        var pendingDrmType: String? = null
        var pendingDrmKey: String? = null

        fun resetPending() {
            pendingName = ""
            pendingGroup = "General"
            pendingLogo = null
            pendingLang = null
            pendingUserAgent = null
            pendingReferer = null
            pendingHeaders = mutableMapOf()
            pendingDrmType = null
            pendingDrmKey = null
        }

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                    val prop = line.substringAfter(":")
                    val key = prop.substringBefore("=").trim()
                    val value = prop.substringAfter("=", "").trim()
                    when {
                        key.equals("inputstream.adaptive.license_type", ignoreCase = true) -> {
                            pendingDrmType = value
                        }
                        key.equals("inputstream.adaptive.license_key", ignoreCase = true) -> {
                            pendingDrmKey = value
                        }
                        key.equals("inputstream.adaptive.stream_headers", ignoreCase = true) -> {
                            value.split("&").forEach { pair ->
                                val hKey = pair.substringBefore("=").trim()
                                val hVal = pair.substringAfter("=", "").trim()
                                if (hKey.isNotBlank() && hVal.isNotBlank()) {
                                    pendingHeaders[hKey] = hVal
                                }
                            }
                        }
                    }
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(":")
                    val key = opt.substringBefore("=").trim().lowercase()
                    val value = opt.substringAfter("=", "").trim()
                    when (key) {
                        "http-user-agent" -> if (value.isNotBlank()) pendingUserAgent = value
                        "http-referrer", "http-referer" -> if (value.isNotBlank()) pendingReferer = value
                    }
                }
                line.startsWith("#EXTHTTP:", ignoreCase = true) -> {
                    val jsonStr = line.substringAfter(":").trim()
                    runCatching {
                        val obj = JSONObject(jsonStr)
                        obj.keys().forEach { k ->
                            val v = obj.optString(k)
                            if (v.isNotBlank()) {
                                pendingHeaders[k] = v
                            }
                        }
                    }
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val afterComma = line.substringAfterLast(",", "").trim()
                    val attrPart = line.substringBeforeLast(",", line)
                    pendingName = extractAttr(attrPart, "tvg-name")?.takeIf { it.isNotBlank() }
                        ?: afterComma.ifBlank { "Live Channel" }
                    pendingGroup = extractAttr(attrPart, "group-title")?.takeIf { it.isNotBlank() } ?: "General"
                    pendingLogo = extractAttr(attrPart, "tvg-logo")?.takeIf { it.isNotBlank() }
                    pendingLang = extractAttr(attrPart, "tvg-language")?.takeIf { it.isNotBlank() }
                }
                !line.startsWith("#") -> {
                    val streamUrl = line
                    val isDash = streamUrl.contains(".mpd", ignoreCase = true)
                    val formatTag = if (isDash) "DASH" else "HLS"
                    val mergedHeaders = buildMap {
                        if (!pendingUserAgent.isNullOrBlank()) put("User-Agent", pendingUserAgent!!)
                        pendingHeaders.forEach { (k, v) ->
                            val normalizedKey = when (k.lowercase()) {
                                "cookie" -> "Cookie"
                                "user-agent" -> "User-Agent"
                                "referer", "referrer" -> "Referer"
                                else -> k
                            }
                            put(normalizedKey, v)
                        }
                        val isJioOrSliv = streamUrl.contains("__hdnea__=", ignoreCase = true) ||
                            streamUrl.contains("jio.com", ignoreCase = true) ||
                            streamUrl.contains("slivcdn.com", ignoreCase = true)
                        if (isJioOrSliv && !containsKey("User-Agent")) {
                            put("User-Agent", "plaYtv/7.1.4 (Linux;Android 10) 1.0")
                        }
                        if (!containsKey("Cookie")) {
                            val hdneaMatch = Regex("(__hdnea__=[^&\\s]+)").find(streamUrl)?.groupValues?.getOrNull(1)
                            if (!hdneaMatch.isNullOrBlank()) {
                                put("Cookie", hdneaMatch)
                            }
                        }
                    }

                    var drmKeysJson: String? = null
                    var drmKid: String? = null
                    var drmKey: String? = null
                    var drmLicenseUrl: String? = null

                    val rawLicense = pendingDrmKey
                    if (!rawLicense.isNullOrBlank()) {
                        when {
                            rawLicense.trim().startsWith("{") -> {
                                drmKeysJson = rawLicense.trim()
                            }
                            rawLicense.contains(":") && !rawLicense.startsWith("http", ignoreCase = true) -> {
                                val pairs = rawLicense.split(",").mapNotNull { entry ->
                                    val p = entry.split(":", limit = 2)
                                    val kId = p.getOrNull(0)?.trim().orEmpty()
                                    val kVal = p.getOrNull(1)?.trim().orEmpty()
                                    if (kId.isNotBlank() && kVal.isNotBlank()) kId to kVal else null
                                }
                                if (pairs.size == 1) {
                                    drmKid = pairs[0].first
                                    drmKey = pairs[0].second
                                } else if (pairs.size > 1) {
                                    drmKid = pairs[0].first
                                    drmKey = pairs[0].second
                                    val keysArr = org.json.JSONArray()
                                    pairs.forEach { (kidHex, keyHex) ->
                                        val kidB64 = hexToBase64Url(kidHex)
                                        val keyB64 = hexToBase64Url(keyHex)
                                        if (kidB64 != null && keyB64 != null) {
                                            keysArr.put(
                                                JSONObject()
                                                    .put("kty", "oct")
                                                    .put("kid", kidB64)
                                                    .put("k", keyB64)
                                            )
                                        }
                                    }
                                    if (keysArr.length() > 0) {
                                        drmKeysJson = JSONObject()
                                            .put("keys", keysArr)
                                            .put("type", "temporary")
                                            .toString()
                                    }
                                }
                            }
                            rawLicense.startsWith("http", ignoreCase = true) -> {
                                drmLicenseUrl = rawLicense.trim()
                            }
                        }
                    }

                    val channelTitle = pendingName.ifBlank { "Live Channel" }
                    val option = StreamOption(
                        url = streamUrl,
                        label = "$channelTitle ($formatTag)",
                        quality = if (isDash) 1080 else 720,
                        referer = pendingReferer,
                        headers = mergedHeaders,
                        drmKid = drmKid,
                        drmKey = drmKey,
                        drmLicenseUrl = drmLicenseUrl,
                        drmKeysJson = drmKeysJson,
                        isDash = isDash
                    )

                    val catMap = groupedChannels.getOrPut(pendingGroup) { LinkedHashMap() }
                    val key = "${pendingGroup}::$channelTitle"
                    val builder = catMap.getOrPut(key) {
                        M3uChannelBuilder(
                            name = channelTitle,
                            group = pendingGroup,
                            logoUrl = pendingLogo,
                            language = pendingLang
                        )
                    }
                    if (builder.logoUrl.isNullOrBlank() && !pendingLogo.isNullOrBlank()) {
                        builder.logoUrl = pendingLogo
                    }
                    builder.streams.add(option)
                    resetPending()
                }
            }
        }

        val channelsByCategory = LinkedHashMap<String, List<M3uChannel>>()
        val allChannels = mutableListOf<M3uChannel>()
        for ((cat, map) in groupedChannels) {
            val list = map.values.map { it.build() }
            channelsByCategory[cat] = list
            allChannels.addAll(list)
        }

        return M3uPlaylistResult(
            categories = channelsByCategory.keys.toList(),
            channelsByCategory = channelsByCategory,
            allChannels = allChannels
        )
    }

    private fun extractAttr(line: String, attr: String): String? {
        val regex = Regex("""$attr="([^"]*)"""", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)
    }

    private fun hexToBase64Url(hex: String): String? = runCatching {
        val clean = hex.trim()
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        val bytes = ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        android.util.Base64.encodeToString(
            bytes,
            android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
        )
    }.getOrNull()

    private class M3uChannelBuilder(
        val name: String,
        val group: String,
        var logoUrl: String?,
        val language: String?
    ) {
        val streams = mutableListOf<StreamOption>()
        fun build(): M3uChannel {
            // Lock/prefer DASH (.mpd) first when available, keeping HLS as fallback
            val sorted = streams.sortedByDescending { it.isDash }
            return M3uChannel(
                name = name,
                group = group,
                logoUrl = logoUrl,
                language = language,
                streams = sorted
            )
        }
    }
}
