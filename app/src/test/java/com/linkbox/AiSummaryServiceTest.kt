package com.linkbox

import com.linkbox.network.AiSummaryService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSummaryServiceTest {

    private val service = AiSummaryService()

    @Test
    fun `base 地址补全 chat completions`() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            service.endpointOf("https://api.openai.com/v1")
        )
    }

    @Test
    fun `已经完整的地址不会被重复拼接`() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            service.endpointOf("https://api.openai.com/v1/chat/completions/")
        )
    }

    @Test
    fun `配置齐全才算可用`() {
        assertTrue(!AiSummaryService.Config("", "gpt-4o-mini", "sk-x").isReady)
        assertTrue(!AiSummaryService.Config("https://api.openai.com/v1", "", "sk-x").isReady)
        assertTrue(!AiSummaryService.Config("https://api.openai.com/v1", "gpt-4o-mini", "").isReady)
        assertTrue(AiSummaryService.Config("https://api.openai.com/v1", "gpt-4o-mini", "sk-x").isReady)
    }
}
