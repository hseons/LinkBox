package com.linkbox.network

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * 网页正文提取（readability 精简版）。
 *
 * 策略：先剔除导航/脚本/广告等噪声，再给候选容器打分（文字量 + 段落数 − 链接密度），
 * 取最高分容器按段落还原成纯文本。正文过短时回退到 body。
 */
object ArticleExtractor {

    data class Article(
        val title: String?,
        val byline: String?,
        val siteName: String?,
        val text: String,
        val paragraphs: Int,
        val units: Int,
        val readingMinutes: Int
    )

    private val NOISE_SELECTORS = listOf(
        "script", "style", "noscript", "iframe", "form", "svg", "canvas",
        "nav", "header", "footer", "aside", "button", "input", "select",
        "figure figcaption", ".comment", ".comments", "#comments",
        ".sidebar", ".side-bar", ".ad", ".ads", ".advert", ".advertisement",
        ".share", ".sharing", ".social", ".related", ".recommend", ".recommended",
        ".breadcrumb", ".toolbar", ".pagination", ".copyright", ".newsletter",
        "[role=navigation]", "[role=banner]", "[aria-hidden=true]"
    )

    private val CANDIDATE_SELECTORS = listOf(
        "article", "main", "[role=main]",
        ".post-content", ".article-content", ".entry-content", ".markdown-body",
        ".post", ".article", ".content", "#content", "#article", "#main",
        ".rich_media_content", "#js_content", ".RichText"
    )

    private const val MIN_BODY_UNITS = 80

    fun extract(html: String, baseUri: String, fallbackTitle: String? = null): Article? {
        val document = runCatching { Jsoup.parse(html, baseUri) }.getOrNull() ?: return null
        NOISE_SELECTORS.forEach { selector ->
            runCatching { document.select(selector).remove() }
        }

        val title = document.selectFirst("meta[property=\"og:title\"]")?.attr("content")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: document.title()?.trim()?.takeIf { it.isNotBlank() }
            ?: fallbackTitle

        val byline = firstNonBlank(
            document.selectFirst("meta[name=author]")?.attr("content"),
            document.selectFirst("[rel=author]")?.text(),
            document.selectFirst(".author")?.text(),
            document.selectFirst(".byline")?.text()
        )

        val siteName = firstNonBlank(
            document.selectFirst("meta[property=\"og:site_name\"]")?.attr("content"),
            UrlNormalizer.hostOf(baseUri)
        )

        val best = pickBestContainer(document)
        var text = renderText(best)
        if (unitsOf(text) < MIN_BODY_UNITS) {
            // 复杂布局提取失败时，用 body 兜底，宁可粗糙也不返回空正文
            text = renderText(document.body() ?: return null)
        }
        val units = unitsOf(text)
        if (units < 20) return null

        return Article(
            title = title,
            byline = byline,
            siteName = siteName,
            text = text,
            paragraphs = text.split("\n\n").count { it.isNotBlank() },
            units = units,
            readingMinutes = maxOf(1, Math.round(units / 350f))
        )
    }

    private fun pickBestContainer(document: Document): Element {
        var best: Element = document.body() ?: document
        var bestScore = Double.NEGATIVE_INFINITY
        val candidates = LinkedHashSet<Element>()
        CANDIDATE_SELECTORS.forEach { selector ->
            runCatching { document.select(selector) }.getOrNull()?.forEach { candidates += it }
        }
        document.body()?.let { candidates += it }

        candidates.forEach { element ->
            val elementText = element.text().trim()
            if (elementText.length < 120) return@forEach
            val linkText = element.select("a").sumOf { it.text().length }
            val density = if (elementText.isEmpty()) 1.0 else linkText.toDouble() / elementText.length
            val paragraphBonus = element.select("p").size * 40
            val score = elementText.length + paragraphBonus - (density * elementText.length * 1.2)
            if (score > bestScore) {
                bestScore = score
                best = element
            }
        }
        return best
    }

    /** 保留段落感，丢弃空行与重复行。 */
    private fun renderText(root: Element): String {
        val blocks = mutableListOf<String>()
        val seen = HashSet<String>()
        root.select("h1, h2, h3, h4, p, li, blockquote, pre").forEach { element ->
            val raw = element.text().trim()
            if (raw.length < 2) return@forEach
            val prefix = when (element.tagName()) {
                "li" -> "· "
                else -> ""
            }
            val line = prefix + raw
            if (seen.add(line)) blocks += line
        }
        if (blocks.isEmpty()) {
            return root.text().trim()
        }
        return blocks.joinToString("\n\n")
    }

    /** 中文字符按字计，英文按词计，用于估算阅读时间。 */
    fun unitsOf(text: String): Int {
        val cjk = text.count { it.code in 0x4E00..0x9FFF || it.code in 0x3400..0x4DBF }
        val latinWords = Regex("[A-Za-z0-9][A-Za-z0-9'\\-]*").findAll(text).count()
        return cjk + latinWords
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()
}
