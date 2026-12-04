package com.gameocr.app.llm

/** Conservative, advisory compatibility check for a GGUF model on the current device. */
data class LocalModelDeviceProfile(val apiLevel: Int, val supportedAbis: List<String>, val totalMemoryBytes: Long, val availableMemoryBytes: Long, val availableStorageBytes: Long)

enum class LocalModelFitStatus { COMPATIBLE, ANDROID_UNSUPPORTED, ABI_UNSUPPORTED, MEMORY_UNKNOWN, LOW_MEMORY, STORAGE_UNKNOWN, LOW_STORAGE }

data class LocalModelFit(val status: LocalModelFitStatus, val estimatedMemoryBytes: Long, val requiredMemoryBytes: Long, val requiredStorageBytes: Long) {
    val compatible: Boolean get() = status == LocalModelFitStatus.COMPATIBLE
}

object LocalModelDevicePolicy {
    private const val MIB = 1024L * 1024L
    private const val MIN_RAM_RESERVE = 512L * MIB
    private const val INSTALL_STORAGE_RESERVE = 512L * MIB
    private const val REQUIRED_API = 33
    fun evaluate(entry: LocalModelEntry, device: LocalModelDeviceProfile): LocalModelFit {
        val estimate = LocalModelMemoryPolicy.estimate(entry).conservativeTotalBytes
        val reserve = maxOf(MIN_RAM_RESERVE, device.totalMemoryBytes.coerceAtLeast(0L) / 16L)
        val requiredRam = saturatedAdd(estimate, reserve)
        val requiredStorage = if (entry.installed) 0L else saturatedAdd(entry.sizeBytes.coerceAtLeast(0L), INSTALL_STORAGE_RESERVE)
        val status = when {
            device.apiLevel < REQUIRED_API -> LocalModelFitStatus.ANDROID_UNSUPPORTED
            "arm64-v8a" !in device.supportedAbis -> LocalModelFitStatus.ABI_UNSUPPORTED
            device.totalMemoryBytes <= 0L || device.availableMemoryBytes <= 0L -> LocalModelFitStatus.MEMORY_UNKNOWN
            device.availableMemoryBytes < requiredRam -> LocalModelFitStatus.LOW_MEMORY
            !entry.installed && entry.sizeBytes <= 0L -> LocalModelFitStatus.STORAGE_UNKNOWN
            !entry.installed && device.availableStorageBytes <= 0L -> LocalModelFitStatus.STORAGE_UNKNOWN
            !entry.installed && device.availableStorageBytes < requiredStorage -> LocalModelFitStatus.LOW_STORAGE
            else -> LocalModelFitStatus.COMPATIBLE
        }
        return LocalModelFit(status, estimate, requiredRam, requiredStorage)
    }
    /** Prefer a specialized translation model when it fits; otherwise recommend the lightest fit. */
    fun recommend(entries: List<LocalModelEntry>, device: LocalModelDeviceProfile): LocalModelEntry? = entries.asSequence()
        .filter { evaluate(it, device).compatible }
        .sortedWith(compareBy<LocalModelEntry> { if (it.specialized) 0 else 1 }
            .thenBy { LocalModelMemoryPolicy.estimate(it).conservativeTotalBytes }
            .thenByDescending { it.installed })
        .firstOrNull()
    private fun saturatedAdd(a: Long, b: Long): Long = if (Long.MAX_VALUE - a < b) Long.MAX_VALUE else a + b
}
