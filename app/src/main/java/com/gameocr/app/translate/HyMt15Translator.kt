package com.gameocr.app.translate

import com.gameocr.app.data.Settings
import com.gameocr.app.llm.LlamaEngineHolder
import com.gameocr.app.llm.LlmModelKind
import com.gameocr.app.util.RuntimePerformanceDiagnostics
import javax.inject.Inject
import javax.inject.Singleton

/** Tencent HY-MT1.5-1.8B Q4_K_M using the official segment-translation prompt. */
@Singleton
class HyMt15Translator @Inject constructor(
    holder: LlamaEngineHolder,
    cache: TranslationCache,
    performanceDiagnostics: RuntimePerformanceDiagnostics,
) : LocalLlamaTranslator(holder, cache, performanceDiagnostics) {

    override val modelKind = LlmModelKind.HY_MT1_5_1_8B_Q4_K_M

    override val systemPrompt: String? = null

    override fun buildUserPrompt(source: String, settings: Settings): String =
        HyMt15PromptPolicy.build(
            source = source,
            sourceLang = settings.sourceLang,
            targetLang = settings.targetLang,
        )

    /** HY-MT1.5's official template is the complete user prompt; do not wrap it in generic context. */
    override fun runtimePrompt(basePrompt: String, settings: Settings): String = basePrompt
}
