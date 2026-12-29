package com.soratoon.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppSettings {
    private const val PREFS = "soratoon_settings"
    private const val KEY_DEFAULT_QUALITY = "default_quality" // "1080", "720", "480", "auto"
    private const val KEY_RESIZE_MODE = "resize_mode" // "fit", "zoom", "fill"
    private const val KEY_DIRECT_PLAY = "direct_play"
    private const val KEY_DEFAULT_VOLUME = "default_volume_high"
    private const val KEY_ASMR_SOUND = "asmr_sound"
    private const val KEY_CLOUDFLARE_DNS = "cloudflare_dns"
    private const val KEY_DOH_PROVIDER = "doh_provider"

    enum class DohProvider(val key: String, val label: String, val endpoint: String?) {
        NONE("none", "None", null),
        GOOGLE("google", "Google", "https://dns.google/resolve"),
        CLOUDFLARE("cloudflare", "Cloudflare", "https://1.1.1.1/dns-query"),
        ADGUARD("adguard", "AdGuard", "https://dns.adguard-dns.com/dns-query"),
        DNS_WATCH("dnswatch", "DNS.WATCH", "https://resolver2.dns.watch/dns-query"),
        QUAD9("quad9", "Quad9", "https://dns.quad9.net:5053/dns-query"),
        DNS_SB("dnssb", "DNS.SB", "https://doh.dns.sb/dns-query"),
        CANADIAN_SHIELD("canadianshield", "Canadian Shield", "https://private.canadianshield.cira.ca/dns-query");

        companion object {
            fun fromKey(key: String?): DohProvider =
                entries.firstOrNull { it.key == key } ?: CLOUDFLARE
        }
    }

    private val _defaultQuality = MutableStateFlow("1080")
    val defaultQuality: StateFlow<String> = _defaultQuality.asStateFlow()

    private val _resizeMode = MutableStateFlow("fit")
    val resizeMode: StateFlow<String> = _resizeMode.asStateFlow()

    private val _directPlay = MutableStateFlow(false)
    val directPlay: StateFlow<Boolean> = _directPlay.asStateFlow()

    private val _highVolumeBoost = MutableStateFlow(false)
    val highVolumeBoost: StateFlow<Boolean> = _highVolumeBoost.asStateFlow()

    private val _asmrSound = MutableStateFlow(true)
    val asmrSound: StateFlow<Boolean> = _asmrSound.asStateFlow()

    private val _cloudflareDns = MutableStateFlow(true)
    val cloudflareDns: StateFlow<Boolean> = _cloudflareDns.asStateFlow()

    private val _dohProvider = MutableStateFlow(DohProvider.CLOUDFLARE)
    val dohProvider: StateFlow<DohProvider> = _dohProvider.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _defaultQuality.value = prefs.getString(KEY_DEFAULT_QUALITY, "1080") ?: "1080"
        _resizeMode.value = prefs.getString(KEY_RESIZE_MODE, "fit") ?: "fit"
        _directPlay.value = prefs.getBoolean(KEY_DIRECT_PLAY, false)
        _highVolumeBoost.value = prefs.getBoolean(KEY_DEFAULT_VOLUME, false)
        _asmrSound.value = prefs.getBoolean(KEY_ASMR_SOUND, true)
        _dohProvider.value = DohProvider.CLOUDFLARE
        _cloudflareDns.value = true
    }

    fun setDohProvider(context: Context, provider: DohProvider) {
        _dohProvider.value = provider
        _cloudflareDns.value = provider != DohProvider.NONE
        CloudflareDns.clearCache()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DOH_PROVIDER, provider.key)
            .putBoolean(KEY_CLOUDFLARE_DNS, provider != DohProvider.NONE)
            .apply()
    }

    fun setCloudflareDns(context: Context, enabled: Boolean) {
        setDohProvider(context, if (enabled) DohProvider.CLOUDFLARE else DohProvider.NONE)
    }

    fun setAsmrSound(context: Context, enabled: Boolean) {
        _asmrSound.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ASMR_SOUND, enabled).apply()
    }

    fun setDefaultQuality(context: Context, value: String) {
        _defaultQuality.value = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_DEFAULT_QUALITY, value).apply()
    }

    fun setResizeMode(context: Context, value: String) {
        _resizeMode.value = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_RESIZE_MODE, value).apply()
    }

    fun setDirectPlay(context: Context, enabled: Boolean) {
        _directPlay.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DIRECT_PLAY, enabled).apply()
    }

    fun setHighVolumeBoost(context: Context, enabled: Boolean) {
        _highVolumeBoost.value = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DEFAULT_VOLUME, enabled).apply()
    }
}
