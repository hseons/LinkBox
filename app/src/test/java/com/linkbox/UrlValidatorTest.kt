package com.linkbox

import com.linkbox.network.UrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class UrlValidatorTest {

    private fun v4(ip: String): InetAddress = InetAddress.getByName(ip)

    @Test
    fun `保存时只校验格式 不查 DNS`() {
        val result = UrlValidator.validateFormat("https://mp.weixin.qq.com/s/abcdef")
        assertTrue(result is UrlValidator.Result.Valid)
    }

    @Test
    fun `缺少 scheme 时按 https 处理`() {
        val result = UrlValidator.validateFormat("example.com/a")
        assertEquals("https://example.com/a", (result as UrlValidator.Result.Valid).url)
    }

    @Test
    fun `非 http 协议被拒绝`() {
        assertTrue(UrlValidator.validateFormat("ftp://example.com/a") is UrlValidator.Result.Invalid)
        assertTrue(UrlValidator.validateFormat("file:///etc/passwd") is UrlValidator.Result.Invalid)
        assertTrue(UrlValidator.validateFormat("javascript:alert(1)") is UrlValidator.Result.Invalid)
    }

    @Test
    fun `本机与本地域名被拒绝`() {
        assertTrue(UrlValidator.validateFormat("http://localhost:8080/x") is UrlValidator.Result.Invalid)
        assertTrue(UrlValidator.validateFormat("http://router.local/x") is UrlValidator.Result.Invalid)
        assertTrue(UrlValidator.validateFormat("http://foo.internal/x") is UrlValidator.Result.Invalid)
    }

    @Test
    fun `代理 fake-ip 网段不再被拦截`() {
        // Clash / Surge 的 fake-ip 会把域名解析到 198.18.x.x，
        // 这里必须放行，否则开了代理的用户所有链接都存不进去。
        assertFalse(UrlValidator.isBlocked(v4("198.18.0.1")))
        assertFalse(UrlValidator.isBlocked(v4("198.19.255.254")))
    }

    @Test
    fun `私网与回环仍然被拦截`() {
        assertTrue(UrlValidator.isBlocked(v4("127.0.0.1")))
        assertTrue(UrlValidator.isBlocked(v4("10.1.2.3")))
        assertTrue(UrlValidator.isBlocked(v4("172.16.0.1")))
        assertTrue(UrlValidator.isBlocked(v4("192.168.1.1")))
        assertTrue(UrlValidator.isBlocked(v4("169.254.169.254")))
        assertTrue(UrlValidator.isBlocked(v4("100.64.0.1")))
        assertTrue(UrlValidator.isBlocked(v4("0.0.0.0")))
        assertTrue(UrlValidator.isBlocked(v4("224.0.0.1")))
    }

    @Test
    fun `公网地址放行`() {
        assertFalse(UrlValidator.isBlocked(v4("1.1.1.1")))
        assertFalse(UrlValidator.isBlocked(v4("8.8.8.8")))
        assertFalse(UrlValidator.isBlocked(v4("203.0.113.5")))
    }

    @Test
    fun `IPv6 回环与唯一本地地址被拦截`() {
        assertTrue(UrlValidator.isBlocked(InetAddress.getByName("::1")))
        assertTrue(UrlValidator.isBlocked(InetAddress.getByName("fd00::1")))
        assertFalse(UrlValidator.isBlocked(InetAddress.getByName("2400:3200::1")))
    }
}
