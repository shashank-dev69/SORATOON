package com.soratoon.app.data

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object CloudflareDns : Dns {

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    // Dedicated bootstrap client using system DNS only for 1.1.1.1 / 1.0.0.1 IP literals
    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .dns(Dns.SYSTEM)
            .build()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val provider = AppSettings.dohProvider.value
        val endpoint = provider.endpoint ?: return Dns.SYSTEM.lookup(hostname)

        // Skip DoH for IP literals or localhost
        if (hostname.equals("localhost", ignoreCase = true) || isIpLiteral(hostname)) {
            return Dns.SYSTEM.lookup(hostname)
        }

        val now = System.currentTimeMillis()
        cache[hostname]?.let { cached ->
            if (cached.expiresAtMs > now && cached.addresses.isNotEmpty()) {
                return cached.addresses
            }
        }

        val resolved = queryCloudflare(endpoint, hostname)
            ?: if (provider == AppSettings.DohProvider.CLOUDFLARE) {
                queryCloudflare("https://1.0.0.1/dns-query", hostname)
            } else {
                null
            }

        if (!resolved.isNullOrEmpty()) {
            cache[hostname] = CacheEntry(
                addresses = resolved,
                expiresAtMs = now + 5 * 60 * 1000L // 5 min cache
            )
            return resolved
        }

        return Dns.SYSTEM.lookup(hostname)
    }

    private fun queryCloudflare(endpoint: String, hostname: String): List<InetAddress>? {
        return runCatching {
            val url = "$endpoint?name=$hostname&type=A"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-json")
                .build()
            dohClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching null
                val json = JSONObject(body)
                val answers = json.optJSONArray("Answer") ?: return@runCatching null
                val list = mutableListOf<InetAddress>()
                for (i in 0 until answers.length()) {
                    val obj = answers.optJSONObject(i) ?: continue
                    if (obj.optInt("type") == 1) { // A record
                        val ip = obj.optString("data")
                        if (ip.isNotBlank()) {
                            runCatching { list.add(InetAddress.getByName(ip)) }
                        }
                    }
                }
                list.takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    private fun isIpLiteral(host: String): Boolean {
        val ipv4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
        return ipv4.matches(host) || host.contains(":")
    }

    fun clearCache() {
        cache.clear()
    }
}
