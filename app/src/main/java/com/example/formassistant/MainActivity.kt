package com.example.formassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.formassistant.form.PersonForm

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

        OutlinedTextField(value = form.name, onValueChange = { v -> update { it.copy(name = v) } }, label = { Text("Ad") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = form.surname, onValueChange = { v -> update { it.copy(surname = v) } }, label = { Text("Soyad") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = form.address, onValueChange = { v -> update { it.copy(address = v) } }, label = { Text("Adres") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedTextField(value = form.phone, onValueChange = { v -> update { it.copy(phone = v) } }, label = { Text("Telefon") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = form.email, onValueChange = { v -> update { it.copy(email = v) } }, label = { Text("E-posta") }, modifier = Modifier.fillMaxWidth())
    }
}
