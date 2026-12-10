package com.linkbox.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

/**
 * 用户提供 URL 的安全校验，分成两层：
 *
 * 1. [validateFormat]：只校验协议与域名格式，**不查 DNS**。保存链接时用这一层——
 *    收藏是本地操作，断网、DNS 被劫持、用 Clash fake-ip 都不该让人存不下东西。
 * 2. [validate]：格式 + DNS 解析 + 私有地址拦截。真正发起网络请求（抓网页、抓封面）前用这一层，
 *    防的是「用户给的网址把 App 引向内网/本机」。
 *
 * 注意：RFC 2544 的 198.18.0.0/15 属于基准测试网段，但很多代理（Clash / Surge 的 fake-ip 模式）
 * 会把所有域名解析到 198.18.x.x。它既不是本机也不是局域网，因此在手机上不拦截，
 * 否则开了代理的用户会「所有链接都报私有地址」。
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

    /** 保存用：只校验协议与域名，不访问网络。 */
    fun validateFormat(rawUrl: String): Result {
        val candidate = rawUrl.trim()
        if (candidate.isEmpty()) return Result.Invalid("链接为空")

        val uri = runCatching { URI(if (candidate.contains("://")) candidate else "https://$candidate") }
            .getOrNull() ?: return Result.Invalid("链接格式不正确")

        val scheme = uri.scheme?.lowercase()
        if (scheme == null || scheme !in ALLOWED_SCHEMES) return Result.Invalid("只支持 http 或 https 链接")

        val host = uri.host?.lowercase()
        if (host.isNullOrBlank()) return Result.Invalid("链接缺少有效域名")
        if (host in BLOCKED_HOSTS) return Result.Invalid("不允许保存本机地址")
        if (BLOCKED_SUFFIXES.any { host.endsWith(it) }) return Result.Invalid("不允许保存本地网络地址")

        return Result.Valid(uri.toString())
    }

    /** 抓取用：格式 + DNS + 私有地址。 */
    suspend fun validate(rawUrl: String): Result = withContext(Dispatchers.IO) { validateBlocking(rawUrl) }

    fun validateBlocking(rawUrl: String): Result {
        val formatted = validateFormat(rawUrl)
        val url = when (formatted) {
            is Result.Invalid -> return formatted
            is Result.Valid -> formatted.url
        }
        val host = runCatching { URI(url).host }.getOrNull() ?: return Result.Invalid("链接缺少有效域名")

        val addresses = runCatching { InetAddress.getAllByName(host) }.getOrNull()
            ?: return Result.Invalid("域名无法解析")
        if (addresses.isEmpty()) return Result.Invalid("域名无法解析")

        // 只要还能解析出至少一个可访问的地址就放行：
        // 多 A 记录里有个别内网地址是常见情况，不应因此拒绝整条链接。
        if (addresses.all { isBlocked(it) }) {
            return Result.Invalid("目标地址位于本地网络，已拦截")
        }
        return Result.Valid(url)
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
        // 224.0.0.0/4 组播 + 240.0.0.0/4 保留 + 广播
        if (b0 >= 224) return true
        // 198.18.0.0/15 不拦截：代理 fake-ip 常用该段（见类注释）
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
