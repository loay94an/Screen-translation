package com.gameocr.app.llm

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelDevicePolicyTest {
    private val mib = 1024L * 1024L
    private fun device(api: Int = 34, abis: List<String> = listOf("arm64-v8a"), totalRam: Long = 8L * 1024 * mib, freeRam: Long = 7L * 1024 * mib, freeStorage: Long = 8L * 1024 * mib) =
        LocalModelDeviceProfile(api, abis, totalRam, freeRam, freeStorage)
    private fun model(size: Long = 512L * mib, kind: LlmModelKind? = null, installed: Boolean = false) =
        LocalModelEntry("test-" + (kind?.name ?: "general") + "-" + installed, "test", kind, if (installed) File("already-installed.gguf") else null, size, "", "Q4_K_M", "", LocalModelConfig(), null)

    @Test fun rejectsUnsupportedAndroidAndAbi() {
        assertEquals(LocalModelFitStatus.ANDROID_UNSUPPORTED, LocalModelDevicePolicy.evaluate(model(), device(api = 32)).status)
        assertEquals(LocalModelFitStatus.ABI_UNSUPPORTED, LocalModelDevicePolicy.evaluate(model(), device(abis = listOf("armeabi-v7a"))).status)
    }
    @Test fun rejectsLowRamAndUnknownRam() {
        assertEquals(LocalModelFitStatus.LOW_MEMORY, LocalModelDevicePolicy.evaluate(model(), device(freeRam = 256 * mib)).status)
        assertEquals(LocalModelFitStatus.MEMORY_UNKNOWN, LocalModelDevicePolicy.evaluate(model(), device(freeRam = 0)).status)
    }
    @Test fun rejectsLowStorageOnlyWhenModelIsNotInstalled() {
        val candidate = model(size = 2L * 1024 * mib)
        assertEquals(LocalModelFitStatus.LOW_STORAGE, LocalModelDevicePolicy.evaluate(candidate, device(freeStorage = 1024 * mib)).status)
        val installed = model(size = 2L * 1024 * mib, installed = true)
        assertEquals(LocalModelFitStatus.COMPATIBLE, LocalModelDevicePolicy.evaluate(installed, device(freeStorage = 1L)).status)
    }
    @Test fun recommendationPrefersCompatibleSpecializedThenFallsBackToSmallerGeneralModel() {
        val general = model(size = 256 * mib)
        val specialized = model(size = 512 * mib, kind = LlmModelKind.HY_MT1_5_1_8B_Q4_K_M)
        assertEquals(specialized.id, LocalModelDevicePolicy.recommend(listOf(general, specialized), device())?.id)
        assertEquals(general.id, LocalModelDevicePolicy.recommend(listOf(general, specialized), device(freeRam = 1900 * mib))?.id)
        assertNull(LocalModelDevicePolicy.recommend(listOf(general, specialized), device(freeRam = 256 * mib)))
    }
    @Test fun reportsConservativeMemoryAndStorageBudgets() {
        val candidate = model(size = 1024 * mib)
        val fit = LocalModelDevicePolicy.evaluate(candidate, device())
        assertTrue(fit.estimatedMemoryBytes > candidate.sizeBytes)
        assertTrue(fit.requiredMemoryBytes > fit.estimatedMemoryBytes)
        assertEquals(candidate.sizeBytes + 512 * mib, fit.requiredStorageBytes)
        assertTrue(fit.compatible)
    }
}
