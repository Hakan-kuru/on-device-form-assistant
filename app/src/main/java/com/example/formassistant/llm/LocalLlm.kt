package com.example.formassistant.llm

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * LiteRT-LM üzerinden cihaz içinde çalışan yerel modelin sarmalayıcısı.
 * Model dosyası (.litertlm) [modelFile] yolunda bulunmalıdır. İnternet gerekmez.
 */
class LocalLlm(private val modelFile: File, private val cacheDir: File) {

    private var engine: Engine? = null

    val isLoaded: Boolean
        get() = engine?.isInitialized() == true

    /** Modeli belleğe yükler. Birkaç saniye sürebilir, bu yüzden arka planda çalışır. */
    suspend fun load() = withContext(Dispatchers.IO) {
        if (isLoaded) return@withContext
        require(modelFile.exists()) { "Model bulunamadı: ${modelFile.absolutePath}" }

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
     * Verilen sistem talimatıyla tek bir kullanıcı metni için yanıt üretir.
     * Her çağrı kendi konuşmasını açar, böylece önceki istekler birbirine karışmaz.
     */
    suspend fun generate(systemPrompt: String, userText: String): String = withContext(Dispatchers.IO) {
        val currentEngine = checkNotNull(engine) { "Model yüklenmedi." }

        val config = ConversationConfig(
            systemInstruction = Contents.of(systemPrompt),
            // Form çıkarımı deterministik olmalı: sıcaklık 0.
            samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.0),
        )

        currentEngine.createConversation(config).use { conversation ->
            conversation.sendMessage(userText).toString()
        }
    }

    fun close() {
        engine?.close()
        engine = null
    }
}
