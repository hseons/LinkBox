package com.linkbox.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

/**
 * 用户提供 URL 的安全校验。
 *
 * 即使 LinkBox 没有云服务器，客户端直接请求用户提供的地址也存在风险：
 * 可能被用来探测本机、局域网设备或云元数据端点，因此必须校验。
 */
object UrlValidator {

    private val ALLOWED_SCHEMES = setOf("http", "https")

    private val BLOCKED_HOSTS = setOf(
        "localhost", "localhost.localdomain", "ip6-localhost", "ip6-loopback",
        "metadata.google.internal", "metadata", "instance-data"
    )

    private val BLOCKED_SUFFIXES = listOf(".local", ".internal", ".localhost", ".home.arpa", ".lan")

    sealed interface Result {
        data class Valid(val url: String) : Result
        data class Invalid(val reason: String) : Result
    }

    suspend fun validate(rawUrl: String): Result = withContext(Dispatchers.IO) { validateBlocking(rawUrl) }

    fun validateBlocking(rawUrl: String): Result {
        val candidate = rawUrl.trim()
        if (candidate.isEmpty()) return Result.Invalid("链接为空")

        val uri = runCatching { URI(if (candidate.contains("://")) candidate else "https://$candidate") }
            .getOrNull() ?: return Result.Invalid("链接格式不正确")

        val scheme = uri.scheme?.lowercase()
        if (scheme == null || scheme !in ALLOWED_SCHEMES) return Result.Invalid("只支持 http 或 https 链接")

        val host = uri.host?.lowercase()
        if (host.isNullOrBlank()) return Result.Invalid("链接缺少有效域名")
        if (host in BLOCKED_HOSTS) return Result.Invalid("不允许访问本机地址")
        if (BLOCKED_SUFFIXES.any { host.endsWith(it) }) return Result.Invalid("不允许访问本地网络地址")

        val addresses = runCatching { InetAddress.getAllByName(host) }.getOrNull()
            ?: return Result.Invalid("域名无法解析")

        if (addresses.isEmpty()) return Result.Invalid("域名无法解析")
        if (addresses.any { isBlocked(it) }) return Result.Invalid("目标地址位于私有或本地网络")

        return Result.Valid(uri.toString())
    }

    /** IP 是否属于不应被访问的地址范围。 */
    fun isBlocked(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress) return true
        if (address.isLoopbackAddress) return true
        if (address.isLinkLocalAddress) return true
        if (address.isSiteLocalAddress) return true
        if (address.isMulticastAddress) return true

        val bytes = address.address
        return when (address) {
            is Inet4Address -> isBlockedV4(bytes)
            is Inet6Address -> isBlockedV6(bytes)
            else -> true
        }
    }

    private fun isBlockedV4(b: ByteArray): Boolean {
        if (b.size != 4) return true
        val b0 = b[0].toInt() and 0xFF
        val b1 = b[1].toInt() and 0xFF
        // 0.0.0.0/8
        if (b0 == 0) return true
        // 100.64.0.0/10 运营商级 NAT
        if (b0 == 100 && b1 in 64..127) return true
        // 127.0.0.0/8
        if (b0 == 127) return true
        // 169.254.0.0/16 链路本地（含云元数据）
        if (b0 == 169 && b1 == 254) return true
        // 172.16.0.0/12
        if (b0 == 172 && b1 in 16..31) return true
        // 192.0.0.0/24
        if (b0 == 192 && b1 == 0 && (b[2].toInt() and 0xFF) == 0) return true
        // 192.168.0.0/16
        if (b0 == 192 && b1 == 168) return true
        // 198.18.0.0/15
        if (b0 == 198 && b1 in 18..19) return true
        // 224.0.0.0/4 组播 + 240.0.0.0/4 保留 + 广播
        if (b0 >= 224) return true
        return false
    }

    private fun isBlockedV6(b: ByteArray): Boolean {
        if (b.size != 16) return true
        // fc00::/7 唯一本地地址
        val b0 = b[0].toInt() and 0xFF
        if (b0 and 0xFE == 0xFC) return true
        // ::ffff:x.x.x.x IPv4 映射
        val isMapped = (0..9).all { b[it].toInt() == 0 } && (b[10].toInt() and 0xFF) == 0xFF && (b[11].toInt() and 0xFF) == 0xFF
        if (isMapped) return isBlockedV4(b.copyOfRange(12, 16))
        return false
    }
}
