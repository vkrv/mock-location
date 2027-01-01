# PinMover release shrinking. Library AARs already ship consumer rules for
# MapLibre JNI/reflection, Room, Compose, Play services, and OkHttp. These
# app rules stay narrow so unused Material icons and dead code can shrink.

-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# JNI entry points used by MapLibre Native and AndroidX graphics.
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# MapLibre loads GeoJSON and rendering types from native code. The AAR
# consumer file already keeps those packages; keep the MapLibre singleton
# and HTTP module that PinMover initializes by class name at map open.
-keep class org.maplibre.android.MapLibre { *; }
-keep class org.maplibre.android.module.http.HttpRequestUtil { *; }
-dontwarn org.maplibre.**

# Room generates _Impl classes that are constructed reflectively.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class * extends androidx.room.RoomDatabase_Impl { *; }
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-dontwarn androidx.room.paging.**

# kotlinx.serialization is unused. Keep the generated serializer lookup
# names only if a future dependency starts using it.
-dontwarn kotlinx.serialization.**

# Play services fused mock mode is reached through the public client APIs.
-dontwarn com.google.android.gms.**

# OkHttp / Okio used by Photon and MapLibre.
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Overlay dump on qa/debug-hook builds reflects Compose semantics by name.
-keep class androidx.compose.ui.platform.AndroidComposeView
-keepclassmembers class androidx.compose.ui.platform.AndroidComposeView {
    public *** getSemanticsOwner();
    public *** updateSemanticsForTest();
}
