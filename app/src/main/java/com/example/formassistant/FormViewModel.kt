package com.example.formassistant

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.formassistant.form.FormExtractor
import com.example.formassistant.form.PersonForm
import com.example.formassistant.llm.LocalLlm
import java.io.File
import kotlinx.coroutines.launch

class FormViewModel(application: Application) : AndroidViewModel(application) {

    /**
     * Model dosyası uygulamanın dahili depolamasında beklenir:
     * files/model.litertlm  (kurulum adımları README'de)
     */
    private val llm = LocalLlm(
        modelFile = File(application.filesDir, MODEL_FILE_NAME),
        cacheDir = application.cacheDir,
    )

    var sourceText by mutableStateOf("")
    var form by mutableStateOf(PersonForm())
    var status by mutableStateOf("Model yükleniyor...")
    var busy by mutableStateOf(false)
        private set

    init {
        loadModel()
    }

    fun loadModel() {
        viewModelScope.launch {
            busy = true
            status = "Model yükleniyor..."
            runCatching { llm.load() }
                .onSuccess { status = "Model hazır." }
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
                .onSuccess {
                    form = it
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
    }
}
