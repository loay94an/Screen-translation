package com.gameocr.app.translate

import org.junit.Assert.assertEquals
import org.junit.Test

class HyMt15PromptPolicyTest {

    @Test
    fun arabicTarget_usesOfficialEnglishTemplateAndFullLanguageName() {
        assertEquals(
            "Translate the following segment into Arabic, without additional explanation.\n\nHello world",
            HyMt15PromptPolicy.build("  Hello world  ", "en", "ar"),
        )
    }

    @Test
    fun chineseSource_usesOfficialChineseTemplateAndChineseTargetName() {
        assertEquals(
            "将以下文本翻译为阿拉伯语，注意只需要输出翻译后的结果，不要额外解释：\n\n你好",
            HyMt15PromptPolicy.build("你好", "zh-CN", "ar"),
        )
    }

    @Test
    fun chineseTarget_usesOfficialChineseTemplate() {
        assertEquals(
            "将以下文本翻译为中文，注意只需要输出翻译后的结果，不要额外解释：\n\nHello",
            HyMt15PromptPolicy.build("Hello", "en", "zh-CN"),
        )
    }

    @Test
    fun autoSourceWithNonChineseTarget_usesEnglishTemplate() {
        assertEquals(
            "Translate the following segment into Japanese, without additional explanation.\n\nHello",
            HyMt15PromptPolicy.build("Hello", "auto", "ja"),
        )
    }

    @Test
    fun regionalLanguageTags_resolveToOfficialLanguageName() {
        assertEquals("Traditional Chinese", HyMt15PromptPolicy.languageName("zh-TW", chinese = false))
        assertEquals("Arabic", HyMt15PromptPolicy.languageName("ar-JO", chinese = false))
    }
}
