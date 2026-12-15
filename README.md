# on-device-form-assistant

Yerel (on-device) LLM ile metinden form alanlarını otomatik dolduran Android uygulaması.
Kendinizi serbestçe yazarsınız; model adı, soyadı, adres, telefon ve e-postayı çıkarıp formu doldurur.
İnternet gerekmez, veriler cihazdan çıkmaz.

## Gereksinimler

- Android 14 (API 34) veya üstü
- Android Studio (JBR / JDK 17+) ve Android SDK 36
- Gerçek bir cihaz önerilir; emülatörde LiteRT-LM güvenilir çalışmaz

## Teknoloji

- Kotlin 2.4.0, Jetpack Compose (Material 3), AGP 8.7.3, Gradle 8.12
- [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) 0.19.1 (`com.google.ai.edge.litertlm:litertlm-android`)

## Model kurulumu

Uygulama `.litertlm` formatında bir model dosyası bekler (ör. Gemma 3n E2B). Dosya repoya eklenmez (`.gitignore` ile dışarıda tutulur).

1. Modeli Hugging Face'teki LiteRT Community deposundan indirin (`*.litertlm` uzantılı Gemma dosyası).
2. Uygulamayı debug modda cihaza yükleyin (Android Studio'dan Run).
3. Modeli cihaza kopyalayın. Debug derlemeler `run-as` ile uygulamanın dahili dizinine yazabilir:

   ```bash
   adb push model.litertlm /data/local/tmp/model.litertlm
   adb shell run-as com.example.formassistant cp /data/local/tmp/model.litertlm files/model.litertlm
   ```

4. Uygulamayı açın. Durum alanı "Model hazır." yazana kadar bekleyin (ilk yükleme birkaç saniye sürebilir).

Model dosyası `files/model.litertlm` yolunda değilse durum alanında hata gösterilir.

## Yapı

```
app/src/main/java/com/example/formassistant/
├── MainActivity.kt        Compose arayüzü
├── FormViewModel.kt       Model yükleme ve form doldurma durumu
├── llm/LocalLlm.kt        LiteRT-LM Engine/Conversation sarmalayıcısı (CPU backend)
└── form/FormExtractor.kt  Prompt, JSON ayrıştırma, kaynak metinle doğrulama
```

Model çıktısı JSON olarak istenir. Her alan yalnızca kullanıcının metninde gerçekten geçiyorsa kabul edilir. Modelin uydurduğu değerler boş bırakılır.

## Durum

Erken aşama. Model entegrasyonu derleniyor ama henüz cihazda uçtan uca test edilmedi.
