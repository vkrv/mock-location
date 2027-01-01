# PinMover release shrinking. Keep rules cover MapLibre, Room, Compose,
# Play services location, OkHttp, and the app entry points R8 cannot see.

-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# App entry points
-keep class io.github.vkrv.pinmover.PinMoverApplication { *; }
-keep class io.github.vkrv.pinmover.MainActivity { *; }
-keep class io.github.vkrv.pinmover.service.MockLocationService { *; }
-keep class io.github.vkrv.pinmover.tile.PinMoverTileService { *; }

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class io.github.vkrv.pinmover.data.** { *; }
-dontwarn androidx.room.paging.**

# MapLibre Native (OpenGL)
-keep class org.maplibre.** { *; }
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.**
-keepclasseswithmembernames class * {
    native <methods>;
}

# Play services location / fused mock mode
-keep class com.google.android.gms.location.** { *; }
-keep class com.google.android.gms.common.** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-dontwarn com.google.android.gms.**

# OkHttp / Okio used by Photon and MapLibre
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }

# Compose and AndroidX
-keep class androidx.compose.** { *; }
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# Kotlin
-dontwarn kotlin.**
-dontwarn kotlinx.**
-keep class kotlin.Metadata { *; }

# Overlay dump uses Compose semantics reflection on debuggable qa/debug builds.
-keep class androidx.compose.ui.platform.AndroidComposeView { *; }
-keepclassmembers class androidx.compose.ui.platform.AndroidComposeView {
    public *** getSemanticsOwner();
    public *** updateSemanticsForTest();
}
