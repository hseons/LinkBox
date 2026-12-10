package com.linkbox.domain.category

/**
 * 本地规则分类引擎（不使用 AI）。
 *
 * 评分规则（PRD 3.3）：
 * - 域名命中 60 分
 * - 标题关键词命中 25 分
 * - 描述关键词命中 15 分
 * 最高分 >= 60 才自动分类，否则归入「其他收藏」。
 */
class AutoCategoryEngine(private val rules: List<CategoryRule> = DEFAULT_RULES) {

    data class CategoryRule(
        val categoryName: String,
        val domains: List<String>,
        val titleKeywords: List<String>,
        val descriptionKeywords: List<String>
    )

    data class Result(val categoryName: String, val score: Int, val matchedByDomain: Boolean)

    /** 返回命中的分类名；无法判定时返回 null（由调用方落「其他收藏」）。 */
    fun classify(host: String, title: String?, description: String?): Result? {
        val scores = scoreAll(host, title, description)
        val best = scores.maxByOrNull { it.value } ?: return null
        if (best.value < DOMAIN_SCORE) return null
        val matchedByDomain = matchedDomain(host, rules.first { it.categoryName == best.key }) != null
        return Result(best.key, best.value, matchedByDomain)
    }

    fun scoreAll(host: String, title: String?, description: String?): Map<String, Int> {
        val lowerHost = host.lowercase()
        val lowerTitle = title.orEmpty().lowercase()
        val lowerDescription = description.orEmpty().lowercase()
        return rules.associate { rule ->
            var score = 0
            if (matchedDomain(lowerHost, rule) != null) score += DOMAIN_SCORE
            if (rule.titleKeywords.any { it.isNotBlank() && lowerTitle.contains(it.lowercase()) }) score += TITLE_SCORE
            if (rule.descriptionKeywords.any { it.isNotBlank() && lowerDescription.contains(it.lowercase()) }) score += DESCRIPTION_SCORE
            rule.categoryName to score
        }
    }

    private fun matchedDomain(host: String, rule: CategoryRule): String? =
        rule.domains.firstOrNull { domain ->
            val d = domain.lowercase()
            host == d || host.endsWith(".$d")
        }

    companion object {
        const val DOMAIN_SCORE = 60
        const val TITLE_SCORE = 25
        const val DESCRIPTION_SCORE = 15

        val DEFAULT_RULES: List<CategoryRule> = listOf(
            CategoryRule(
                categoryName = DefaultCategories.TECH,
                domains = listOf(
                    "github.com", "gitlab.com", "gitee.com", "stackoverflow.com", "stackexchange.com",
                    "developer.mozilla.org", "juejin.cn", "csdn.net", "segmentfault.com", "v2ex.com",
                    "kotlinlang.org", "developer.android.com", "npmjs.com", "pypi.org", "docker.com",
                    "kubernetes.io", "rust-lang.org", "python.org", "nodejs.org", "infoq.cn"
                ),
                titleKeywords = listOf("源码", "开源", "架构", "编译", "部署", "接口", "sdk", "api", "重构", "报错", "踩坑"),
                descriptionKeywords = listOf("代码", "工程", "开发", "程序", "技术")
            ),
            CategoryRule(
                categoryName = DefaultCategories.VIDEO,
                domains = listOf(
                    "youtube.com", "youtu.be", "bilibili.com", "b23.tv", "douyin.com", "vimeo.com",
                    "iqiyi.com", "youku.com", "ixigua.com", "ted.com"
                ),
                titleKeywords = listOf("视频", "直播", "合集", "纪录片", "up主", "mv", "预告"),
                descriptionKeywords = listOf("观看", "播放", "视频")
            ),
            CategoryRule(
                categoryName = DefaultCategories.LEARNING,
                domains = listOf(
                    "arxiv.org", "medium.com", "coursera.org", "udemy.com", "zhihu.com", "wikipedia.org",
                    "open.163.com", "xuetangx.com", "icourse163.org", "scholar.google.com", "sspai.com"
                ),
                titleKeywords = listOf("教程", "课程", "笔记", "论文", "面试", "指南", "入门", "原理", "总结", "学习"),
                descriptionKeywords = listOf("学习", "知识", "方法", "讲解")
            ),
            CategoryRule(
                categoryName = DefaultCategories.NEWS,
                domains = listOf(
                    "36kr.com", "ithome.com", "thepaper.cn", "sina.com.cn", "qq.com", "163.com",
                    "sohu.com", "xinhuanet.com", "reuters.com", "bbc.com", "nytimes.com", "techcrunch.com",
                    "huxiu.com", "geekpark.net"
                ),
                titleKeywords = listOf("新闻", "快讯", "报道", "发布会", "突发", "宣布", "官宣"),
                descriptionKeywords = listOf("记者", "消息", "报道")
            ),
            CategoryRule(
                categoryName = DefaultCategories.SHOPPING,
                domains = listOf(
                    "taobao.com", "tmall.com", "jd.com", "pinduoduo.com", "amazon.com", "ebay.com",
                    "aliexpress.com", "shopify.com", "xiaohongshu.com", "smzdm.com", "m.tb.cn"
                ),
                titleKeywords = listOf("购买", "优惠", "折扣", "价格", "优惠券", "下单", "开箱", "测评"),
                descriptionKeywords = listOf("促销", "到手价", "包邮")
            )
        )
    }
}
