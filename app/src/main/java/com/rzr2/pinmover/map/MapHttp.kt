package com.rzr2.pinmover.map

import android.content.Context
import com.rzr2.pinmover.BuildConfig
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil

object MapHttp {
    fun userAgent(): String =
        "PinMover/${BuildConfig.VERSION_NAME} (com.rzr2.pinmover)"

    fun install(context: Context) {
        MapLibre.getInstance(context.applicationContext)
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", userAgent())
                    .build()
                chain.proceed(request)
            }
            .build()
        HttpRequestUtil.setOkHttpClient(client)
    }
}
