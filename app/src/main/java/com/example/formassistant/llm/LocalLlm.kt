package com.example.formassistant.llm

import com.example.formassistant.stats.DeviceMonitor
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.BenchmarkInfo
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Tek bir çıkarımın ölçümleri. */
data class InferenceStats(
    val wallMs: Long,
    val timeToFirstTokenMs: Double?,
    val prefillTokens: Int?,
    val decodeTokens: Int?,
    val prefillTokensPerSecond: Double?,
    val decodeTokensPerSecond: Double?,
    val avgCpuPercent: Double,
    val memoryBeforeMb: Double,
    val memoryAfterMb: Double,
    val batteryTempEndC: Double?,
)

data class GenerationResult(val text: String, val stats: InferenceStats)

/**
 * LiteRT-LM üzerinden cihaz içinde çalışan yerel modelin sarmalayıcısı.
 * Model dosyası (.litertlm) [modelFile] yolunda bulunmalıdır. İnternet gerekmez.
 */
class LocalLlm(
    private val modelFile: File,
    private val cacheDir: File,
    private val monitor: DeviceMonitor,
) {

    private var engine: Engine? = null

    val isLoaded: Boolean
        get() = engine?.isInitialized() == true

    /** Modeli belleğe yükler. Birkaç saniye sürebilir, bu yüzden arka planda çalışır. */
    @OptIn(ExperimentalApi::class)
    suspend fun load() = withContext(Dispatchers.IO) {
        if (isLoaded) return@withContext
        require(modelFile.exists()) { "Model bulunamadı: ${modelFile.absolutePath}" }

        // Benchmark bilgisi (TTFT, token hızları) yalnızca Engine oluşturulurken açılabilir.
        ExperimentalFlags.enableBenchmark = true

        val newEngine = Engine(
            EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = Backend.CPU(),
                cacheDir = cacheDir.absolutePath,
            )
        )
        newEngine.initialize()
        engine = newEngine
    }

    /**
     * Verilen sistem talimatıyla tek bir kullanıcı metni için yanıt üretir ve ölçümleri döndürür.
     * Her çağrı kendi konuşmasını açar, böylece önceki istekler birbirine karışmaz.
     */
    @OptIn(ExperimentalApi::class)
    suspend fun generate(systemPrompt: String, userText: String): GenerationResult = withContext(Dispatchers.IO) {
        val currentEngine = checkNotNull(engine) { "Model yüklenmedi." }

        val config = ConversationConfig(
            systemInstruction = Contents.of(systemPrompt),
            // Form çıkarımı deterministik olmalı: sıcaklık 0.
            samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.0),
        )

        val memBefore = monitor.appMemoryMb()
        val cpuStart = monitor.cpuSample()
        val startNs = System.nanoTime()

        currentEngine.createConversation(config).use { conversation ->
            val text = conversation.sendMessage(userText).toString()

            val wallMs = (System.nanoTime() - startNs) / 1_000_000
            val cpuEnd = monitor.cpuSample()
            val benchmark: BenchmarkInfo? = runCatching { conversation.getBenchmarkInfo() }.getOrNull()
            val batteryTemp = monitor.snapshot(0.0).batteryTempC

            GenerationResult(
                text = text,
                stats = InferenceStats(
                    wallMs = wallMs,
                    timeToFirstTokenMs = benchmark?.timeToFirstTokenInSecond?.times(1000.0),
                    prefillTokens = benchmark?.lastPrefillTokenCount,
                    decodeTokens = benchmark?.lastDecodeTokenCount,
                    prefillTokensPerSecond = benchmark?.lastPrefillTokensPerSecond,
                    decodeTokensPerSecond = benchmark?.lastDecodeTokensPerSecond,
                    avgCpuPercent = monitor.cpuPercent(cpuStart, cpuEnd),
                    memoryBeforeMb = memBefore,
                    memoryAfterMb = monitor.appMemoryMb(),
                    batteryTempEndC = batteryTemp,
                ),
            )
        }
    }

    fun close() {
        engine?.close()
        engine = null
    }
}
