# রুটভয়েস (RootVoice)

রুট অ্যাক্সেসসহ Android ফোনের জন্য একটি কণ্ঠ-সহকারী — Jetpack Compose-এ লেখা, GitHub Actions-এ
বিল্ড হওয়ার জন্য সাজানো। LLM দূরের API (Groq বা Gemini), কথা বোঝা Vosk-এ অফলাইন, আর কথা বলা
Piper ভয়েসে (sherpa-onnx রানটাইম) — যেটা ইনস্টল না থাকলে ফোনের নিজের TTS ব্যবহার হয়।

```
ব্যবহারকারী → (লেখা/মাইক) → Vosk STT → LLM (Groq/Gemini) → প্রস্তাবিত শেল কমান্ড
                                                              ↓ ব্যবহারকারীর অনুমতি
                                                          su -c … → আউটপুট
                                                              ↓
                                                   উত্তর (TTS: Piper / Android)
```

## যা আছে

| অংশ | কী দিয়ে |
|---|---|
| UI | Jetpack Compose + Material 3, বাংলা স্ট্রিং, ডার্ক থিম |
| রুট শেল | `su -c` (Magisk/KernelSU) — বাইনারি ও আর্গুমেন্ট ফর্ম অটো-প্রোব, ২০ সেকেন্ড টাইমআউট |
| LLM | Groq (OpenAI-সদৃশ endpoint) ও Gemini (`generateContent`) — একটি `LlmClient` ইন্টারফেস; 429/5xx-এ ৩ বার পর্যন্ত রিট্রাই |
| STT | Vosk 0.3.x, ১৬ kHz PCM, partial + final হাইপোথিসিস, মডেল অন-ডিমান্ড ডাউনলোড |
| TTS | Piper/VITS মডেল sherpa-onnx দিয়ে (অফলাইন), ইনস্টল না থাকলে Android `TextToSpeech` |
| সেটিংস | DataStore — API কী, মডেল, প্রম্পট, কণ্ঠ, নিরাপত্তা টগল |

নিরাপত্তা: মডেল কমান্ড *প্রস্তাব* করে, চালায় না। প্রতিটি কমান্ড কার্ডে আলাদা "চালান" ট্যাপ লাগে,
"শুধু-পাঠ্য মোড" চালু থাকলে `rm`, `dd`, `mkfs`, `pm uninstall`, `reboot`-জাতীয় প্যাটার্ন আটকে যায়,
আর ঝুঁকি প্রতি কার্ডে দেখানো হয় (`CommandGuard`)।

## মডিউল

```
:app                  Compose UI, নেভিগেশন, AppContainer (হাতে লেখা DI)
:core:root            RootShell, ShellResult, CommandGuard
:core:data            AppSettings, SettingsRepository (DataStore), HttpFiles, Archives
:ai:llm               LlmClient, GroqClient, GeminiClient, ReplyParser
:speech:stt           VoskModelManager, VoskSpeech
:speech:tts           AndroidTtsEngine, PiperTtsEngine, PiperVoiceStore, TtsRouter
```

কোনো KSP/Hilt নেই — বিল্ডে জেনারেটেড কোডের ধাপ নেই, তাই নতুন রানারেও একই ফল।

## বিল্ড

CI (প্রস্তাবিত): `main`-এ পুশ করলেই `.github/workflows/android.yml` চলে, APK আর্টিফ্যাক্ট নামায়
`rootvoice-debug-apk`।

লোকাল:

```bash
./gradlew :app:assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` লাগে না — AGP `ANDROID_HOME`/`ANDROID_SDK_ROOT` থেকেই SDK খুঁজে নেয়। যন্ত্রাংশ
পিন করা: Gradle 8.11.1, AGP 8.7.3, Kotlin 2.0.21, compileSdk 35, minSdk 26।

CI-তে বিল্ড হওয়া APK **AOSP-র ডেমো টেস্টকি** (`ci/testkey.pk8` + `ci/testkey.x509.pem`) দিয়ে
সাইন করা হয়। কারণ AGP প্রতি রানারে নতুন ডিবাগ কী বানায় — তাতে প্রতিবার সিগনেচার বদলে
`INSTALL_FAILED_UPDATE_INCOMPATIBLE` হতো। এই কী প্রকাশ্য, তাই পার্শ্ব-ইনস্টলের জন্য ঠিক, Play-এর জন্য নয়।

APK-তে শুধু `arm64-v8a` আর `armeabi-v7a` নেটিভ লাইব্রেরি রাখা হয় (sherpa-onnx, onnxruntime, vosk) —
এতে ফাইল প্রায় ১০০ MB কমে। এমুলেটরে চালাতে চাইলে `app/build.gradle.kts`-এ `abiFilters`-এ
`x86_64` যোগ করুন।

### sherpa-onnx কোথা থেকে আসে

Maven Central-এ sherpa-onnx নেই; AAR শুধু GitHub রিলিজে আছে। তাই `settings.gradle.kts`-এ একটি
artifact-only Ivy রেপো:

```kotlin
ivy {
    url = uri("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4")
    patternLayout { artifact("[artifact]-[revision].[ext]") }
    metadataSources { artifact() }
}
```

## প্রথম চালুতে

1. **সেটিংস → মডেল**: Groq বা Gemini বেছে নিন, API কী দিন, মডেলের নাম যাচাই করুন, সংরক্ষণ করুন।
2. **রুট যাচাই**: সুপারইউজার ডায়ালগে অনুমতি দিন (একবারই)।
3. **STT মডেল ডাউনলোড**: ডিফল্ট `vosk-model-small-en-us-0.15` (~৪০ MB)। অন্য ভাষার মডেলের URL
   বসিয়ে দিলেও চলে।
4. **Piper ভয়েস** (ঐচ্ছিক): `en_US-amy-low` (~৬৩ MB)। ভয়েস + লেক্সিকন দুটোই অ্যাপ নামায়।

Piper-এ বাংলা ভয়েস নেই, তাই বাংলা লেখা "স্বয়ংক্রিয়" মোডে ফোনের নিজের TTS-এ যায়। ফোনে বাংলা
কণ্ঠ ইনস্টল না থাকলে Android TTS ব্যর্থতার বার্তা দেবে — তখন `bn-IN` চেষ্টা করা হয়।

## মডেল বদলালে

Google মাঝেমধ্যে মডেল বন্ধ করে (পুরোনো `gemini-2.0-flash` এখন 404 দেয়)। সেটিংসে নতুন নাম বসিয়ে
**সংরক্ষণ** করলেই চলে; অ্যাপের ডিফল্ট এখন `gemini-3.8-flash`, আর সেভ করা পুরোনো নাম স্বয়ংক্রিয়ভাবে
নতুন ডিফল্টে বদলে যায়। 429/503 এলে অ্যাপ নিজেই ২ ও ৬ সেকেন্ড পরে আবার চেষ্টা করে; তাতেও না হলে
এরর কার্ডে **আবার চেষ্টা** বোতাম থাকে।

## সীমাবদ্ধতা

- `su` ফর্ম প্রতি ডিভাইসে আলাদা; প্রথম কলে চারটি প্রচলিত ফর্ম পরীক্ষা করা হয়, একটিও না মিললে
  `su নেই` দেখায় (মিথ্যা সাফল্য দেখায় না)।
- শুধু-পাঠ্য মোড প্যাটার্ন-ভিত্তিক — চতুর কমান্ড এড়িয়ে যেতে পারে। এটি sandbox নয়।
- API কী অ্যাপের প্রাইভেট স্টোরেজে প্লেইন টেক্সটে থাকে। রুট থাকা ডিভাইসে সেটি পড়া সম্ভব।
- Piper ভয়েস মডেল ও sherpa-onnx-এর লাইসেন্স আলাদা (মডেল কার্ড দেখুন); অ্যাপের কোড Apache-2.0।

## লাইসেন্স

কোড: Apache License 2.0 (`LICENSE`)। ডাউনলোড করা মডেল (Vosk, Piper, sherpa-onnx AAR) নিজ নিজ
লাইসেন্সের অধীন।
