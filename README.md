# on-device-form-assistant

Yerel (on-device) bir dil modeliyle çalışan Android form doldurma asistanı.

Kişisel bilgilerinizi (ad, soyad, adres, telefon, e-posta) serbest bir metin kutusuna yazarsınız.
Uygulama bu metinden bilgileri çıkarıp form alanlarını doldurur. Model cihazın içinde çalışır:
**internet bağlantısı gerekmez ve veriler cihazdan çıkmaz.**

> Durum: Erken aşama. Uçtan uca akış cihazda test edildi, ancak çıkarım yalnızca CPU'da çalıştığı için yavaştır (bkz. [Bilinen sınırlamalar](#bilinen-sınırlamalar)).

---

## İçindekiler

- [Özellikler](#özellikler)
- [Nasıl çalışır](#nasıl-çalışır)
- [Gereksinimler](#gereksinimler)
- [Teknoloji ve sürümler](#teknoloji-ve-sürümler)
- [Kurulum](#kurulum)
- [Model dosyası](#model-dosyası)
- [Derleme ve çalıştırma](#derleme-ve-çalıştırma)
- [Canlı sistem istatistikleri](#canlı-sistem-istatistikleri)
- [Proje yapısı](#proje-yapısı)
- [Mimari ayrıntıları](#mimari-ayrıntıları)
- [Bilinen sınırlamalar](#bilinen-sınırlamalar)
- [Yol haritası](#yol-haritası)
- [Katkı ve lisans](#katkı-ve-lisans)

---

## Özellikler

- **Serbest metinden form doldurma:** Bilgilerinizi nasıl yazarsanız yazın (cümle, liste, karışık sıra) model alanları çıkarır.
- **Tamamen çevrimdışı:** Uygulama `INTERNET` izni istemez. Model, Gemma 3n E2B (LiteRT-LM formatında) cihazda çalışır.
- **Uydurmaya karşı doğrulama:** Model bir alanı kaynak metinde geçmeyen bir değerle doldurursa o alan boş bırakılır.
- **Canlı sistem istatistikleri:** Uygulamanın CPU kullanımı, bellek (PSS), sistem RAM'i, pil seviyesi, sıcaklığı ve akımı ekranda sürekli güncellenir.
- **Çıkarım özeti:** Her doldurmadan sonra süre, ilk token süresi, token hızları, ortalama CPU, bellek değişimi ve pil sıcaklığı gösterilir.
- **Oturum geçmişi:** Son 10 çıkarımın özeti listelenir.

## Nasıl çalışır

```
 ┌─────────────────────┐     ┌──────────────────────┐     ┌────────────────────────┐
 │ Serbest metin       │ ──▶ │ LiteRT-LM (yerel)    │ ──▶ │ JSON çıktısı           │
 │ "Ad: Ayşe, tel..."  │     │ Gemma 3n E2B, CPU    │     │ {"name": "Ayşe", ...}  │
 └─────────────────────┘     └──────────────────────┘     └───────────┬────────────┘
                                                                     │
                             ┌──────────────────────┐                │
                             │ Form alanları        │ ◀── doğrulama ─┘
                             │ (kaynak metinde      │     (değer metinde
                             │  geçmeyen → boş)     │      geçmiyorsa boşalt)
                             └──────────────────────┘
```

1. Kullanıcı bilgilerini metin kutusuna yazar ve **Formu doldur**'a basar.
2. `FormExtractor`, sabit bir sistem talimatı ve JSON şeması ile modeli çağırır. Sıcaklık `0` olarak ayarlıdır, çıktı deterministik olur.
3. Model yanıtından ilk `{` ile son `}` arasındaki JSON ayrıştırılır.
4. Her alan, kaynak metinde (büyük/küçük harf ve boşluk farkı yok sayılarak) geçiyorsa kabul edilir. Geçmiyorsa boş bırakılır.
5. Sonuç formda gösterilir. Kullanıcı kontrol edip düzenleyebilir.

## Gereksinimler

| Gereksinim | Not |
|---|---|
| Android 14 (API 34) veya üstü | `minSdk = 34` |
| Fiziksel cihaz | LiteRT-LM emülatörde güvenilir çalışmaz |
| Bellek | Testler 5.8 GB RAM'li cihazda yapıldı. Uygulama çıkarım sırasında ~2 GB PSS kullanıyor |
| Depolama | Model dosyası için yaklaşık 3.7 GB boş alan |
| Geliştirme | Android Studio, JDK 17+ (Android Studio'nun JBR'ı yeterli), Android SDK 36 |
| Model erişimi | Hugging Face hesabı ve Gemma lisansı onayı (gated model) |

## Teknoloji ve sürümler

| Bileşen | Sürüm |
|---|---|
| Android Gradle Plugin | 8.7.3 |
| Gradle | 8.12 |
| Kotlin | 2.4.0 |
| Jetpack Compose BOM | 2024.12.01 (Material 3) |
| AndroidX Activity Compose | 1.9.3 |
| AndroidX Lifecycle ViewModel Compose | 2.8.7 |
| LiteRT-LM (`com.google.ai.edge.litertlm:litertlm-android`) | 0.19.1 |
| compileSdk / targetSdk / minSdk | 36 / 36 / 34 |
| Java hedef sürümü | 17 |

Sürüm notları:

- **LiteRT-LM 0.20.x kullanılmıyor:** Sınıfları Java 25 bytecode ile derlenmiş. AGP 8.7.3'ün D8 aracı bunu işleyemiyor.
- **Kotlin 2.4.0:** LiteRT-LM'in bağımlılığı (`kotlin-reflect` 2.4.0) Kotlin 2.1.x derleyicisiyle uyumsuz.
- **MediaPipe LLM Inference API kullanılmıyor:** Google bu API'yi bakım moduna aldı ve yeni projeler için LiteRT-LM önerdi.

## Kurulum

```bash
git clone https://github.com/Hakan-kuru/on-device-form-assistant.git
cd on-device-form-assistant
```

1. Android Studio'da proje klasörünü açın. Gradle senkronizasyonu otomatik başlar.
2. Telefonunuzda **Geliştirici seçenekleri** ve **USB hata ayıklama** açık olmalı. Telefonu USB ile bağlayın ve `adb devices` ile göründüğünü doğrulayın.
3. Uygulamayı çalıştırın (Run) veya [Derleme ve çalıştırma](#derleme-ve-çalıştırma) bölümündeki komutları kullanın.
4. Modeli [Model dosyası](#model-dosyası) bölümündeki adımlarla telefona kopyalayın.

## Model dosyası

Uygulama `.litertlm` formatında bir model bekler. Varsayılan model:

**Gemma 3n E2B (int4):** `gemma-3n-E2B-it-int4.litertlm` (≈ 3.66 GB)

### İndirme

Resmi kaynak: <https://huggingface.co/google/gemma-3n-E2B-it-litert-lm>

- Depo **gated**'dır. Hugging Face hesabınızla giriş yapıp Gemma lisansını kabul etmeniz ve erişim talebi göndermeniz gerekir. Onay genelde kısa sürer.
- Doğru dosyayı seçin: `gemma-3n-E2B-it-int4.litertlm`.
  - `-Web.litertlm` tarayıcı için,
  - `.mediatek.mt6993.litertlm` MediaTek NPU için derlenmiştir. Bu uygulama bunları kullanmaz.

### Telefona kopyalama

Uygulama modeli **dahili depolamada** `files/model.litertlm` yolunda arar. Debug derlemeler `run-as` ile bu dizine yazılabilir:

```bash
adb push gemma-3n-E2B-it-int4.litertlm /data/local/tmp/model.litertlm
adb shell run-as com.example.formassistant cp /data/local/tmp/model.litertlm files/model.litertlm
```

Windows Git Bash kullanıyorsanız yol dönüşümünü kapatın:

```bash
export MSYS_NO_PATHCONV=1
```

Kopyalamanın tamam olduğunu doğrulamak için:

```bash
adb shell run-as com.example.formassistant ls -la files/model.litertlm
```

Kopyalama tamamlanınca uygulamayı yeniden başlatın. Durum satırı **"Model hazır."** yazmalıdır. İlk yükleme yaklaşık 6 saniye sürer. Model dosyası eksikse durum satırında `Model bulunamadı: ...` hatası görünür.

> Not: `run-as` yalnızca `debuggable` derlemelerde çalışır. Release derlemesi için modeli uygulama içinden indirmek ya da kullanıcıdan seçtirmek gerekir (bkz. [Yol haritası](#yol-haritası)).

## Derleme ve çalıştırma

Ortam değişkenleri (Windows örneği):

```bash
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
export ANDROID_HOME="C:/Users/<kullanıcı>/AppData/Local/Android/Sdk"
```

Debug APK üretmek:

```bash
./gradlew :app:assembleDebug
# çıktı: app/build/outputs/apk/debug/app-debug.apk
```

Telefona kurmak (verileri koruyarak, model dosyası silinmez):

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.example.formassistant/.MainActivity
```

## Canlı sistem istatistikleri

İstatistikler `stats/DeviceMonitor.kt` tarafından üretilir ve ek izin gerektirmez.

**Canlı durum kartı** (her saniye güncellenir):

| Gösterge | Kaynak |
|---|---|
| Uygulama CPU % | `/proc/self/stat` (utime + stime), çekirdek sayısına göre normalize |
| Uygulama bellek (PSS) | `Debug.getMemoryInfo()` |
| Sistem RAM | `ActivityManager.getMemoryInfo()` |
| Pil yüzdesi, sıcaklık, akım | `ACTION_BATTERY_CHANGED` ve `BATTERY_PROPERTY_CURRENT_NOW` |
| Model yükleme süresi | Uygulama tarafında ölçülür |

**Son çıkarım kartı** (her doldurmadan sonra):

| Gösterge | Kaynak |
|---|---|
| Toplam süre | Çıkarım çağrısının duvar saati süresi |
| İlk token süresi (TTFT) | LiteRT-LM `BenchmarkInfo` |
| Prefill / decode token sayısı ve hızı | LiteRT-LM `BenchmarkInfo` |
| Ortalama CPU % | Çıkarım başı ve sonu CPU sayaçlarından |
| Bellek öncesi → sonrası | PSS ölçümleri |
| Pil sıcaklığı | Çıkarım sonunda |

**Sınırlamalar:**
- Sistem genelindeki CPU kullanımı Android 8+ sürümlerinde uygulamalara kapalıdır. Bu yüzden yalnızca uygulamanın kendi CPU kullanımı gösterilir.
- Pil akımının işareti cihaza göre değişebilir. Değer olduğu gibi gösterilir.
- Geçmiş yalnızca uygulama açıkken tutulur, uygulama kapanınca silinir.
- `ExperimentalFlags.enableBenchmark` açıldığı için benchmark verileri Engine oluşturulurken etkinleşir.

## Proje yapısı

```
on-device-form-assistant/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml          INTERNET izni yok
│       └── java/com/example/formassistant/
│           ├── MainActivity.kt          Compose arayüzü, kartlar ve alanlar
│           ├── FormViewModel.kt         Model yükleme, doldurma, canlı izleme, geçmiş
│           ├── llm/
│           │   └── LocalLlm.kt          Engine/Conversation sarmalayıcısı, çıkarım ölçümleri
│           ├── form/
│           │   └── FormExtractor.kt     Prompt, JSON ayrıştırma, kaynak metinle doğrulama
│           └── stats/
│               └── DeviceMonitor.kt     CPU, bellek ve pil okuyucuları
├── gradle/
│   ├── libs.versions.toml               Sürüm kataloğu
│   └── wrapper/                         Gradle 8.12 wrapper
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── .gitignore                           build çıktıları, model dosyaları (*.litertlm), .idea/
```

## Mimari ayrıntıları

### Model katmanı (`llm/LocalLlm.kt`)

- `load()`: `Engine` oluşturur ve `initialize()` çağırır. `Dispatchers.IO` üzerinde çalışır. Backend olarak **CPU** kullanılır.
- `generate(systemPrompt, userText)`: Her çağrı için yeni bir `Conversation` açar, işini bitirince kapatır. Böylece önceki istekler birbirine karışmaz. Sıcaklık `0`, `topK = 40`, `topP = 0.95`.
- Çıkarım sonunda `GenerationResult` (metin + `InferenceStats`) döner.

### Çıkarım ve doğrulama (`form/FormExtractor.kt`)

Sistem talimatı modelden yalnızca JSON istemektedir:

```
Anahtarlar: "name", "surname", "address", "phone", "email".
Metinde bir bilgi yoksa değerini "" yap. Bilgi uydurma; değerleri metinde geçtiği gibi kopyala.
```

Ayrıştırma ve doğrulama `parse()` fonksiyonunda yapılır:

- JSON bulunamazsa hata fırlatılır.
- Her alan için: değer boş değilse ve kaynak metnin normalize edilmiş hali (küçük harf, tek boşluk) değeri içeriyorsa alan kabul edilir.

Bu kural bir güvenlik ağıdır. Modelin tamamen uydurduğu değerleri yakalar. Ancak modelin metinden alıp yanlış alana yazdığı değerleri yakalamaz. Örneğin telefon numarasını ad alanına koyması bu kontrolden geçer.

### ViewModel (`FormViewModel.kt`)

- Her saniye `DeviceMonitor` ile canlı durum günceller.
- Model yüklemeyi ve form doldurmayı arka planda yapar, `busy` durumuyla düğmeyi kilitler.
- Her çıkarımın istatistiğini `history` listesine ekler (en fazla 10).

## Bilinen sınırlamalar

- **Yavaş çıkarım (CPU):** Gemma 3n E2B, CPU backend'inde test cihazda ilk token için ~39 saniye, decode için ~1 token/saniye hızında çalıştı. Toplam süre ~110 saniye. Bu, uzun girdilerde daha da artar.
- **Yükleme:** İlk model yüklemesi XNNPACK önbelleğini oluşturduğu için 6 saniyeden uzun sürebilir (test cihazında 5.8 saniye).
- **Bellek:** Çıkarım sırasında uygulama ~2 GB PSS kullanıyor. 4 GB altı RAM'li cihazlarda sorun çıkabilir.
- **Emülatör:** LiteRT-LM emülatörde güvenilir çalışmaz.
- **Model dağıtımı:** Model uygulamaya gömülü değil. Şu an yalnızca debug derlemelerde `run-as` ile kopyalanabiliyor.
- **Alan eşleştirme:** Doğrulama değerin kaynak metinde geçip geçmediğine bakar, değerin doğru alana ait olup olmadığına bakmaz.
- **Testler:** Birim testi yok. `FormExtractor.parse` için JSON senaryoları (Robolectric ile) eklenmeli.
- **Dil:** Prompt ve arayüz Türkçe. Model farklı dillerdeki metinlerde de çalışabilir, ama test edilmedi.

## Yol haritası

- [ ] GPU backend'i (`Backend.GPU()`) ve gerekli `uses-native-library` manifest girdileri ile hız testi
- [ ] Modeli kullanıcıdan seçtirme (SAF / dosya seçici) veya uygulama içinden indirme
- [ ] Release derlemesi için model yolu ve imzalama
- [ ] `FormExtractor.parse` için birim testleri
- [ ] Geçmişi ve istatistikleri dosyaya kaydetme
- [ ] Alanların değerlerini doğru alana eşleyen doğrulama
- [ ] Form gönderme (şu an yalnızca doldurma yapılıyor)

## Katkı ve lisans

Proje özel bir repo olarak geliştiriliyor. Lisans henüz belirlenmedi.

Kullanılan açık kaynak bileşenler:

- [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) (Apache 2.0)
- [Gemma 3n](https://huggingface.co/google/gemma-3n-E2B-it-litert-lm) modeli, [Gemma Terms of Use](https://ai.google.dev/gemma/terms) kapsamında

Model dosyası repoda bulunmaz. Kullanım koşulları için model sayfasını inceleyin.
