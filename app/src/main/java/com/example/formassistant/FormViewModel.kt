package com.example.formassistant

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.formassistant.form.FormExtractor
import com.example.formassistant.form.PersonForm
import com.example.formassistant.llm.InferenceStats
import com.example.formassistant.llm.LocalLlm
import com.example.formassistant.stats.DeviceMonitor
import com.example.formassistant.stats.DeviceSnapshot
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FormViewModel(application: Application) : AndroidViewModel(application) {

    private val monitor = DeviceMonitor(application)

    /**
     * Model dosyası uygulamanın dahili depolamasında beklenir:
     * files/model.litertlm  (kurulum adımları README'de)
     */
    private val llm = LocalLlm(
        modelFile = File(application.filesDir, MODEL_FILE_NAME),
        cacheDir = application.cacheDir,
        monitor = monitor,
    )

    var sourceText by mutableStateOf("")
    var form by mutableStateOf(PersonForm())
    var status by mutableStateOf("Model yükleniyor...")
    var busy by mutableStateOf(false)
        private set

    /** Canlı sistem durumu, her saniye güncellenir. */
    var live by mutableStateOf(DeviceSnapshot())
        private set

    /** Son çıkarımın ölçümleri. */
    var lastStats by mutableStateOf<InferenceStats?>(null)
        private set

    /** Model yükleme süresi (ms). */
    var loadTimeMs by mutableStateOf<Long?>(null)
        private set

    /** Bu oturumdaki çıkarımlar, en yenisi başta. */
    val history = mutableStateListOf<InferenceStats>()

    init {
        startLiveMonitor()
        loadModel()
    }

    private fun startLiveMonitor() {
        viewModelScope.launch {
            var previous = monitor.cpuSample()
            while (isActive) {
                delay(1000)
                val now = monitor.cpuSample()
                live = monitor.snapshot(monitor.cpuPercent(previous, now))
                previous = now
            }
        }
    }

    fun loadModel() {
        viewModelScope.launch {
            busy = true
            status = "Model yükleniyor..."
            val startNs = System.nanoTime()
            runCatching { llm.load() }
                .onSuccess {
                    loadTimeMs = (System.nanoTime() - startNs) / 1_000_000
                    status = "Model hazır."
                }
                .onFailure { status = "Model yüklenemedi: ${it.message}" }
            busy = false
        }
    }

    fun fillForm() {
        if (sourceText.isBlank()) {
            status = "Önce bilgilerinizi yazın."
            return
        }
        viewModelScope.launch {
            busy = true
            status = "Form dolduruluyor..."
            runCatching { FormExtractor.extract(llm, sourceText) }
                .onSuccess { extraction ->
                    form = extraction.form
                    lastStats = extraction.stats
                    history.add(0, extraction.stats)
                    if (history.size > MAX_HISTORY) history.removeAt(history.lastIndex)
                    status = "Form dolduruldu. Kontrol edip gönderebilirsiniz."
                }
                .onFailure { status = "Hata: ${it.message}" }
            busy = false
        }
    }

    override fun onCleared() {
        llm.close()
        super.onCleared()
    }

    companion object {
        const val MODEL_FILE_NAME = "model.litertlm"
        private const val MAX_HISTORY = 10
    }
}
