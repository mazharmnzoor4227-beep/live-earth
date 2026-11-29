# kotlinx.serialization: keep generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.liveearth.app.data.**$$serializer { *; }
-keepclassmembers class com.liveearth.app.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp / Okio platform rules ship with the libraries; silence notes
-dontnote okhttp3.**, okio.**, org.maplibre.**

# MapLibre: native lib + telemetry
-keep class org.maplibre.** { *; }
-keep class com.mapbox.** { *; }
-keepattributes Signature
