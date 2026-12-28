# Keep CloudStream3 plugin API classes intact for dynamically loaded .cs3 plugins
-keep class com.lagradost.cloudstream3.** { *; }
-keep class com.lagradost.nicehttp.** { *; }
-keep class com.lagradost.api.** { *; }
-keep class org.jsoup.** { *; }
-dontwarn com.lagradost.**
