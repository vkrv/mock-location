package io.github.vkrv.pinmover.map

import android.content.Context
import io.github.vkrv.pinmover.BuildConfig
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil

object MapHttp {
    fun userAgent(): String =
        "PinMover/${BuildConfig.VERSION_NAME} (io.github.vkrv.pinmover)"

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
