package com.gameocr.app.translate

import java.util.Locale

/**
 * Builds the plain translation prompts documented by Tencent for HY-MT1.5.
 *
 * Unlike Hy-MT2, HY-MT1.5 uses a short segment prompt. Chinese-involved pairs use the
 * Chinese instruction and Chinese language names; other pairs use the English instruction
 * and English language names. Runtime page/history context is intentionally not injected here.
 */
internal object HyMt15PromptPolicy {
    private val englishNames = mapOf(
        "zh" to "Chinese", "en" to "English", "fr" to "French", "pt" to "Portuguese",
        "es" to "Spanish", "ja" to "Japanese", "tr" to "Turkish", "ru" to "Russian",
        "ar" to "Arabic", "ko" to "Korean", "th" to "Thai", "it" to "Italian",
        "de" to "German", "vi" to "Vietnamese", "ms" to "Malay", "id" to "Indonesian",
        "tl" to "Filipino", "hi" to "Hindi", "zh-hant" to "Traditional Chinese",
        "pl" to "Polish", "cs" to "Czech", "nl" to "Dutch", "km" to "Khmer",
        "my" to "Burmese", "fa" to "Persian", "gu" to "Gujarati", "ur" to "Urdu",
        "te" to "Telugu", "mr" to "Marathi", "he" to "Hebrew", "bn" to "Bengali",
        "ta" to "Tamil", "uk" to "Ukrainian", "bo" to "Tibetan", "kk" to "Kazakh",
        "mn" to "Mongolian", "ug" to "Uyghur", "yue" to "Cantonese",
    )

    private val chineseNames = mapOf(
        "zh" to "中文", "en" to "英语", "fr" to "法语", "pt" to "葡萄牙语",
        "es" to "西班牙语", "ja" to "日语", "tr" to "土耳其语", "ru" to "俄语",
        "ar" to "阿拉伯语", "ko" to "韩语", "th" to "泰语", "it" to "意大利语",
        "de" to "德语", "vi" to "越南语", "ms" to "马来语", "id" to "印尼语",
        "tl" to "菲律宾语", "hi" to "印地语", "zh-hant" to "繁体中文",
        "pl" to "波兰语", "cs" to "捷克语", "nl" to "荷兰语", "km" to "高棉语",
        "my" to "缅甸语", "fa" to "波斯语", "gu" to "古吉拉特语", "ur" to "乌尔都语",
        "te" to "泰卢固语", "mr" to "马拉地语", "he" to "希伯来语", "bn" to "孟加拉语",
        "ta" to "泰米尔语", "uk" to "乌克兰语", "bo" to "藏语", "kk" to "哈萨克语",
        "mn" to "蒙古语", "ug" to "维吾尔语", "yue" to "粤语",
    )

    fun build(source: String, sourceLang: String, targetLang: String): String {
        val target = normalizeLanguageCode(targetLang)
        val normalizedSource = normalizeLanguageCode(sourceLang)
        val chineseInvolved = normalizedSource.startsWith("zh") || target.startsWith("zh")
        val targetName = languageName(target, chinese = chineseInvolved)
        return if (chineseInvolved) {
            "将以下文本翻译为$targetName，注意只需要输出翻译后的结果，不要额外解释：\n\n${source.trim()}"
        } else {
            "Translate the following segment into $targetName, without additional explanation.\n\n${source.trim()}"
        }
    }

    fun languageName(languageTag: String, chinese: Boolean): String {
        val normalized = normalizeLanguageCode(languageTag)
        val names = if (chinese) chineseNames else englishNames
        return names[normalized]
            ?: names[normalized.substringBefore('-')]
            ?: Locale.forLanguageTag(normalized).getDisplayLanguage(
                if (chinese) Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH,
            ).takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
            ?: normalized
    }

    private fun normalizeLanguageCode(raw: String): String {
        val value = raw.trim().replace('_', '-').lowercase(Locale.ROOT)
        return when {
            value.isBlank() || value == "auto" || value == "und" -> "auto"
            value == "zh-cn" || value == "zh-sg" || value == "zh-hans" -> "zh"
            value == "zh-tw" || value == "zh-hk" || value == "zh-mo" -> "zh-hant"
            else -> value
        }
    }
}
