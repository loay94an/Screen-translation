package com.gameocr.app.translate

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class HyMt15TranslatorWiringTest {

    @Test
    fun translatorUsesDedicatedModelAndOfficialLanguageAwarePrompt() {
        val source = source("app/src/main/java/com/gameocr/app/translate/HyMt15Translator.kt")
        assertTrue(source.contains("LlmModelKind.HY_MT1_5_1_8B_Q4_K_M"))
        assertTrue(source.contains("HyMt15PromptPolicy.build("))
        assertTrue(source.contains("sourceLang = settings.sourceLang"))
        assertTrue(source.contains("targetLang = settings.targetLang"))
        assertTrue(source.contains("override val systemPrompt: String? = null"))
        assertTrue(source.contains("override fun runtimePrompt(basePrompt: String, settings: Settings): String = basePrompt"))
    }

    @Test
    fun routingAndPromptPreviewExposeTheDedicatedModel() {
        val routing = source("app/src/main/java/com/gameocr/app/translate/RoutingTranslator.kt")
        val preview = source("app/src/main/java/com/gameocr/app/translate/OfficialPromptTemplate.kt")
        assertTrue(routing.contains("TranslatorEngine.LOCAL_HY_MT1_5 ->"))
        assertTrue(routing.contains("LlmModelKind.HY_MT1_5_1_8B_Q4_K_M"))
        assertTrue(preview.contains("LlmModelKind.HY_MT1_5_1_8B_Q4_K_M -> HyMt15PromptPolicy.build("))
    }

    private fun source(path: String): String = listOf(
        File("../$path"),
        File(path),
    ).firstOrNull(File::isFile)?.readText() ?: error("Source not found: $path")
}
