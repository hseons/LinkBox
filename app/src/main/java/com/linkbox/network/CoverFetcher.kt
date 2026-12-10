package com.linkbox.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * 封面下载：只接受图片，限制 4MB，同样经过 URL 安全校验。
 */
class CoverFetcher(
    private val maxBytes: Long = 4L * 1024 * 1024
) {

    sealed interface Result {
        data class Ok(val bytes: ByteArray) : Result
        data class Error(val reason: String) : Result
    }

    suspend fun fetch(imageUrl: String): Result = withContext(Dispatchers.IO) {
        when (val check = UrlValidator.validate(imageUrl)) {
            is UrlValidator.Result.Invalid -> return@withContext Result.Error(check.reason)
            is UrlValidator.Result.Valid -> Unit
        }
        val request = Request.Builder()
            .url(imageUrl)
            .header("User-Agent", NetworkClient.USER_AGENT)
            .header("Accept", "image/avif,image/webp,image/*,*/*;q=0.8")
            .build()
        runCatching {
            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use Result.Error("图片返回 ${response.code}")
                val contentType = response.header("Content-Type").orEmpty()
                if (contentType.isNotEmpty() && !contentType.startsWith("image/")) {
                    return@use Result.Error("不是图片")
                }
                val body = response.body ?: return@use Result.Error("图片内容为空")
                if (body.contentLength() > maxBytes) return@use Result.Error("图片过大")
                val source = body.source()
                source.request(maxBytes)
                val size = minOf(source.buffer.size, maxBytes)
                if (size <= 0L) return@use Result.Error("图片内容为空")
                Result.Ok(source.buffer.readByteArray(size))
            }
        }.getOrElse { Result.Error("图片下载失败") }
    }
}
