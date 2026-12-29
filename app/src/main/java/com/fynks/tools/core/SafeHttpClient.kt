package com.fynks.tools.core

import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * The one OkHttp client for app-started fetches (Markdown download, page
 * metadata). Its DNS refuses any lookup landing on a non-public address, so
 * a checked host cannot be rebound to a private one between check and
 * connect. Redirects are off by default; callers that need them use
 * [followingRedirects] (metadata) or follow hops manually with a
 * safety check per hop (Markdown fetch).
 */
object SafeHttpClient {

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .dns(SafeDns)
        .build()

    /** Short-timeout variant that follows redirects (each hop still hits SafeDns). */
    fun followingRedirects(): OkHttpClient = client.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}

/** OkHttp DNS that refuses any lookup landing on a non-public address. */
private object SafeDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = Dns.SYSTEM.lookup(hostname)
        if (addresses.any { !UrlSafety.isPublicAddress(it) }) {
            throw UnknownHostException("Blocked non-public address for $hostname")
        }
        return addresses
    }
}
