package com.linkbox.network

import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * 统一的 HTTP 客户端。
 * 关闭自动重定向：每一跳都要重新做地址安全校验。
 */
object NetworkClient {

    const val CONNECT_TIMEOUT_SECONDS = 8L
    const val READ_TIMEOUT_SECONDS = 12L
    const val TOTAL_PARSE_TIMEOUT_MS = 20_000L
    const val MAX_BODY_BYTES = 3L * 1024L * 1024L
    const val MAX_REDIRECTS = 5

    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Mobile Safari/537.36 LinkBox/1.0"

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(TOTAL_PARSE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            // 纵深防御：即便前面的校验被绕过，连接阶段也不允许打到私有地址
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    val addresses = InetAddress.getAllByName(hostname)
                    val safe = addresses.filterNot { UrlValidator.isBlocked(it) }
                    if (safe.isEmpty()) {
                        throw UnknownHostException("$hostname 解析到私有或本地地址，已拦截")
                    }
                    return safe
                }
            })
            .retryOnConnectionFailure(true)
            .build()
    }
}
