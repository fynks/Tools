package com.fynks.tools

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.fynks.tools.core.SafeHttpClient

/**
 * Configures Coil 3 to fetch remote Markdown images through [SafeHttpClient],
 * so every HTTP/HTTPS image load works and passes through SafeDns.
 */
class ToolsApplication : Application(), SingletonImageLoader.Factory {
    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { SafeHttpClient.followingRedirects() }
                    )
                )
            }
            .build()
}
