# VaadaCheck

**Check the promise before you sign.**

Older people in India ask their bank for a fixed deposit (FD) and are sometimes sold insurance instead. VaadaCheck ("vaada" means promise) is an Android app that compares what the salesperson **says** with what the paper **says**, before the customer signs.

Team Luffy, iQOO Builders Cup Round 2, FinTech and Commerce track.

## What it does

1. **Scan.** The camera reads the form. The app says FD, insurance or not sure, and shows the page and the line it found.
2. **Listen.** With the salesperson's consent, it shows live captions and finds promises in Hindi, English, Hinglish, Bengali, Kannada and Marathi. Tap **I'm asking** and ask your own question: the app shows the line on the paper that answers it, or says it is not there.
3. **Check.** Each promise is stamped **Written**, **Not found** or **Contradicted**, with the line from the paper. The phone vibrates on Contradicted.
4. **Understand.** It works out the real yearly return from the paper's own numbers, and gives three questions to ask.
5. **Share.** It makes a PDF "Vaada Receipt" that the salesperson confirms or refuses, to send to a family member.

The screens are in English, Hindi, Bengali, Kannada and Marathi: tap **अ/A** on Home.

Everything runs on the phone and works in airplane mode with Hindi and English speech. Bengali, Kannada and Marathi speech need Google's online recognizer on phones that have no on-device pack for them; the app asks first. Fixed rules decide every stamp. AI (Gemma, optional) can only suggest a promise. When the app is unsure it says "Not found", never "Written".

## Build

You need Android Studio (it brings the Android SDK and a JDK) and an Android phone with **Android 12 or newer**.

1. Clone this repository and open the folder in Android Studio. It writes `local.properties` with your SDK path.
2. On the command line instead, tell Gradle where the SDK is first:
   ```sh
   export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"   # Git Bash on Windows; use your own SDK path elsewhere
   ./gradlew :app:assembleDebug           # app/build/outputs/apk/debug/app-debug.apk
   ./gradlew :app:testDebugUnitTest       # 143 unit tests, most of them for the rules in core/
   ./gradlew :app:assembleRelease         # arm64 phones only, about 72 MB with the 8 real papers
   ```
3. Install on a connected phone: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

**Release signing.** Without a key file the release APK is built unsigned, so a fresh clone still builds. To sign it, put your own `keystore.properties` in the project root:
```
storeFile=your-key.jks
storePassword=...
keyAlias=...
keyPassword=...
```
`keystore.properties`, `*.jks` and `local.properties` are git-ignored and must never be committed.

Gradle runs on JDK 25 (`gradle/gradle-daemon-jvm.properties`). If that JDK is missing, Gradle downloads it.

## First run on a phone

- **Hindi speech:** the first time you open Listen, the app checks for Android's on-device Hindi speech pack. If it is missing, it shows a download button (about 61 MB, needs internet once).
- **Scanner:** the document scanner comes from Google Play services and is downloaded once while online. "Try a sample" does not need it.
- **Quick open:** swipe down twice from the top, tap the pencil (edit) button, and drag the **VaadaCheck** tile into Quick Settings. Tapping it opens the app. On a locked phone it asks you to unlock first.
- **Try a sample:** pick one of 8 real papers from Indian banks and insurers (4 fixed deposit, 4 insurance), then listen and say a promise. They are read live by the phone, first 10 pages; no answer is stored. The PDFs belong to those companies, so they are not in this repository: a fresh clone shows only the two invented papers until you add them ([how](docs/REAL_PAPERS.md)). Two invented papers are also built in ("Sample Life", "Sample Bank"). They go through the same text reading and rules as a camera scan. Printable copies are in `samples/`.

## Optional: Gemma (extra AI check)

The app works fully without it. Gemma 4 E2B looks only at finished sentences the fixed patterns did not understand, and can suggest a promise. The same rules still decide the stamp.

1. Download `gemma-4-E2B-it.litertlm` (about 2.6 GB) from [litert-community/gemma-4-E2B-it-litert-lm](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) on Hugging Face. It is never put in the APK or in git.
2. Copy it into the app's private folder. This works with the **debug** build only, because `run-as` needs a debuggable app:
   ```sh
   adb shell run-as com.luffy.vaadacheck mkdir -p files
   adb push gemma-4-E2B-it.litertlm /data/local/tmp/
   adb shell run-as com.luffy.vaadacheck cp /data/local/tmp/gemma-4-E2B-it.litertlm files/
   adb shell rm /data/local/tmp/gemma-4-E2B-it.litertlm
   ```
   In Git Bash, put `MSYS_NO_PATHCONV=1` before each `adb` command so the phone paths are not changed.
3. In the app: Home, then **Diagnostics**, then switch on **Extra AI check**. It says "Gemma file found" when the file is in place.

## Measured on our phone

vivo T4x (Android 15), signed release build, airplane mode:

| What | Target | Measured |
|---|---|---|
| Open the app | under 2 s | 0.4 s |
| Read one page | under 3 s | 0.6 s at most |
| Promise to vibration (fixed rules) | under 5 s | 0.5 s |
| Promise to vibration (found only by Gemma) | under 5 s | 7.5 s (misses it) |
| Full demo, 5 times in a row | works every time | 5 of 5 |

The Diagnostics screen in the app measures these on your own phone.

## Project layout

| Folder | What is in it |
|---|---|
| `app/src/main/java/.../core/` | The rules: reading the paper, finding promises, stamping them, the real return. Plain Kotlin, no Android, fully unit tested. |
| `.../scan/` | ML Kit document scanner and text recognition (Latin and Devanagari). |
| `.../listen/` | On-device speech and promise tracking. |
| `.../ai/` | Optional Gemma layer (LiteRT-LM). |
| `.../receipt/` | The Vaada Receipt PDF. |
| `.../ui/` | Jetpack Compose screens. |
| `samples/` | The two sample papers and the script that prints them. |
| `docs/` | [Privacy](docs/PRIVACY.md), [demo script](docs/DEMO.md), [credits](docs/CREDITS.md), [plan](docs/PLAN.md), [progress](docs/PROGRESS.md). |

The full specification is [VAADACHECK_SPEC.md](VAADACHECK_SPEC.md).

## Limits we know about

- Papers can be in English, Hindi or Marathi. ML Kit cannot read printed Bengali or Kannada.
- The Hindi, Bengali, Kannada and Marathi texts were written with AI help and are **not yet checked by native speakers**. They are side by side in `core/Translations.kt` to make that easy. Diagnostics is in English only.
- Bengali, Kannada and Marathi speech and the Marathi paper rules were tested with typed sentences and made-up papers only.
- Speech patterns were tuned on our own test sentences. Real salespeople will use other words.
- Tested on one phone (vivo T4x). With Gemma on, the app used about 1.4 GB of memory.
- The sample papers are invented. The app was also tried on 8 public bank and insurance papers ([results](docs/REAL_PAPERS.md)), not on filled-in forms from real customers.
