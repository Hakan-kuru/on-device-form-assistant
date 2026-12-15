package com.example.formassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.formassistant.form.PersonForm
import com.example.formassistant.llm.InferenceStats
import com.example.formassistant.stats.DeviceSnapshot
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FormAssistantScreen()
                }
            }
        }
    }
}

@Composable
fun FormAssistantScreen(vm: FormViewModel = viewModel()) {
    val form = vm.form

    fun update(transform: (PersonForm) -> PersonForm) {
        vm.form = transform(vm.form)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiveStatsCard(vm.live, vm.loadTimeMs)

        Text("Kendinizi serbestçe yazın, model formu doldursun.", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(
            value = vm.sourceText,
            onValueChange = { vm.sourceText = it },
            label = { Text("Bilgileriniz") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            minLines = 4
        )

        Button(
            onClick = { vm.fillForm() },
            enabled = !vm.busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Formu doldur")
        }

        if (vm.busy) {
            CircularProgressIndicator()
        }
        Text(vm.status, style = MaterialTheme.typography.bodySmall)

        vm.lastStats?.let { RunStatsCard(it) }
        if (vm.history.size > 1) HistoryCard(vm.history.drop(1))

        OutlinedTextField(value = form.name, onValueChange = { v -> update { it.copy(name = v) } }, label = { Text("Ad") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = form.surname, onValueChange = { v -> update { it.copy(surname = v) } }, label = { Text("Soyad") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = form.address, onValueChange = { v -> update { it.copy(address = v) } }, label = { Text("Adres") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedTextField(value = form.phone, onValueChange = { v -> update { it.copy(phone = v) } }, label = { Text("Telefon") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = form.email, onValueChange = { v -> update { it.copy(email = v) } }, label = { Text("E-posta") }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun LiveStatsCard(s: DeviceSnapshot, loadTimeMs: Long?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Canlı durum", style = MaterialTheme.typography.titleSmall)
            StatRow("Uygulama CPU", "${fmt(s.appCpuPercent, 1)} %")
            StatRow("Uygulama bellek (PSS)", "${fmt(s.appMemoryMb, 0)} MB")
            StatRow("Sistem RAM", "${s.systemUsedMb} / ${s.systemTotalMb} MB")
            StatRow(
                "Pil",
                "%${s.batteryPercent.takeIf { it >= 0 } ?: "-"}" +
                    " · ${s.batteryTempC?.let { fmt(it, 1) + " °C" } ?: "-"}" +
                    " · ${s.batteryCurrentMa?.let { "$it mA" } ?: "-"}",
            )
            loadTimeMs?.let { StatRow("Model yükleme", "${fmt(it / 1000.0, 1)} s") }
        }
    }
}

@Composable
private fun RunStatsCard(st: InferenceStats) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Son çıkarım", style = MaterialTheme.typography.titleSmall)
            StatRow("Toplam süre", "${fmt(st.wallMs / 1000.0, 2)} s")
            StatRow("İlk token", st.timeToFirstTokenMs?.let { "${fmt(it, 0)} ms" } ?: "-")
            StatRow("Prefill", "${st.prefillTokens ?: "-"} token · ${st.prefillTokensPerSecond?.let { fmt(it, 1) } ?: "-"} tok/s")
            StatRow("Decode", "${st.decodeTokens ?: "-"} token · ${st.decodeTokensPerSecond?.let { fmt(it, 1) } ?: "-"} tok/s")
            StatRow("Ortalama CPU", "${fmt(st.avgCpuPercent, 1)} %")
            StatRow("Bellek", "${fmt(st.memoryBeforeMb, 0)} → ${fmt(st.memoryAfterMb, 0)} MB")
            StatRow("Pil sıcaklığı", st.batteryTempEndC?.let { "${fmt(it, 1)} °C" } ?: "-")
        }
    }
}

@Composable
private fun HistoryCard(runs: List<InferenceStats>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Önceki çıkarımlar", style = MaterialTheme.typography.titleSmall)
            runs.forEachIndexed { index, st ->
                if (index > 0) HorizontalDivider()
                Text(
                    "${fmt(st.wallMs / 1000.0, 2)} s · " +
                        "${st.decodeTokensPerSecond?.let { fmt(it, 1) } ?: "-"} tok/s · " +
                        "CPU ${fmt(st.avgCpuPercent, 1)} % · " +
                        "${fmt(st.memoryAfterMb, 0)} MB",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

private fun fmt(value: Double, decimals: Int): String =
    String.format(Locale.US, "%.${decimals}f", value)
