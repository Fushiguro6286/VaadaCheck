# VaadaCheck

**Check the promise before you sign.**

Older people in India ask their bank for a fixed deposit (FD) and are sometimes sold insurance instead. The promise is spoken. The truth is on paper. VaadaCheck ("vaada" means promise) is an Android app that puts the two side by side, **before** the customer signs.

Team Luffy · iQOO Builders Cup, Round 2 · FinTech and Commerce

| They say | The paper says | VaadaCheck stamps |
|---|---|---|
| "Sir, this is just like an FD." | Page 1: "... is a life insurance policy." | **CONTRADICTED** |
| "12% guaranteed." | Page 5: "Returns are not guaranteed." | **CONTRADICTED**, and shows the real return: **4.5% a year** |

## The app

| **Start:** scan, open a PDF or listen | **Read:** FD or insurance, with proof | **Listen:** each promise gets a stamp | **Understand:** what you really earn |
|:---:|:---:|:---:|:---:|
| <img src="docs/images/home.jpg" width="200" alt="Home screen: Is this really an FD?"> | <img src="docs/images/verdict.jpg" width="200" alt="Verdict screen: This is NOT an FD. It is insurance, with the line from page 1"> | <img src="docs/images/contradicted.jpg" width="200" alt="Listen screen: 12% return, guaranteed, stamped Contradicted"> | <img src="docs/images/real-return.jpg" width="200" alt="Real return screen: 4.5% a year, not 12%"> |

| **Ask:** the questions people forget | **Answer:** what the salesperson replied | **Share:** the Vaada Receipt | **Five languages:** here in Hindi |
|:---:|:---:|:---:|:---:|
| <img src="docs/images/ask.jpg" width="200" alt="Ask before you sign, with the button Ask it for me"> | <img src="docs/images/conversation.jpg" width="200" alt="VaadaCheck asked: Is this an FD or insurance? They said: It is an insurance plan sir"> | <img src="docs/images/receipt.jpg" width="200" alt="Vaada Receipt screen with a promise stamped Contradicted"> | <img src="docs/images/hindi.jpg" width="200" alt="The verdict screen in Hindi"> |

Real screens from our test phone, with our invented sample paper.

## Try it in 2 minutes (for judges)

You need an Android phone with **Android 12 or newer** and a 64-bit ARM processor (almost every phone sold in the last few years).

1. Copy `VaadaCheck-1.1.apk` to the phone and open it. Android asks you to allow installing from this source: allow it.
2. Open VaadaCheck. Tap **Try a sample**. The first time, with internet, the app asks if it may use online AI: pick either, the demo works both ways. Then tap **Sample Life**. You see: **This is NOT an FD. It is insurance.**
3. Tap **Listen to the promise**, then **Salesperson agrees**. Allow the microphone.
4. Say: **"Sir, this is just like an FD, 12% guaranteed."** (Or tap **Type what they said**.) The phone vibrates, the stamp lands, and it reads the paper's line aloud.
5. Tap **What you really earn**, then **Make the Vaada Receipt**, then **Share PDF**.

Now switch on **airplane mode** and do it again. It still works. (Speech needs the phone's Hindi speech pack. The app offers the download, about 61 MB, if it is missing.)

## What it does

1. **Reads the paper.** Scan it with the camera, or tap **Open a PDF** and pick the bank's whole document. The app says FD, insurance or not sure, and shows the line and the page as proof.
2. **Listens to the promise.** With the salesperson's consent, it writes live captions and picks out the promises in Hindi, English, Hinglish, Bengali, Kannada and Marathi.
3. **Stamps every promise:** **Written**, **Not found** or **Contradicted**, with the line from the paper. The phone vibrates and reads the line aloud on Contradicted.
4. **Asks what you forgot.** It lists the important questions for this paper: can I cancel, what do I lose if I leave early, what charges are cut? Tap **Ask it for me** and the phone asks the salesperson aloud. If nobody asks, it asks by itself when the talk goes quiet. You can switch that off.
5. **Answers your own questions.** Tap **I'm asking**: the app shows the line on the paper that answers you, or says it is not there.
6. **Shows the real return**, worked out from the paper's own numbers.
7. **Makes the Vaada Receipt**, a PDF with the promises, the proof, the questions and answers, the questions nobody asked, and the salesperson's **I confirm** or **I don't confirm**. Send it to your family before you sign.

Every screen is in English, Hindi, Bengali, Kannada and Marathi: tap **अ/A** on Home.

## AI suggests, fixed rules decide

```mermaid
flowchart LR
    P[Paper: scan or PDF] -->|ML Kit, on the phone| R
    S[Talk: live captions] --> R
    S -.-> A[AI helper]
    P -.-> A
    A -.->|suggests a promise, a line or a question| R
    R{Fixed rules in core/} --> W[Written]
    R --> N[Not found]
    R --> C[Contradicted]
```

An AI can make things up, so ours never gives the verdict. It only points at a promise or a line. If its quote is not really in the sentence or on the paper, the app throws it away. When the app is not sure it says **Not found**, never **Written**.

| | With internet | Offline or airplane mode |
|---|---|---|
| AI helper | Free open models on [Groq](https://console.groq.com/docs/models) (`gpt-oss-120b`, then `qwen3.8-27b`, then `gpt-oss-20b`) | Gemma 4 E2B on the phone, with LiteRT-LM |
| Needs | Your yes, once | One 2.6 GB download in the app (**AI helper** on Home) and a phone with 6 GB of memory |
| What leaves the phone | Lines about the product and finished sentences, as text | Nothing |
| If it fails or is missing | The fixed rules go on working | The fixed rules go on working |

The switch between the two is automatic. The 90-second demo needs neither.

## Privacy

- No account, no server of ours, no analytics, no ads. Sound is never recorded.
- The paper and the talk stay in memory. **Delete everything** clears them. Page images are deleted right after reading.
- Online AI is used only after you say yes, and the salesperson is told on the consent screen. Lines and sentences with names, addresses or ID numbers are held back, and long numbers are hidden. This is a filter made of rules. It can miss something, so say no if you want to be certain.

More in [docs/PRIVACY.md](docs/PRIVACY.md).

## Measured on our phone

vivo T4x (Android 15), signed release build 1.0, airplane mode, 18 to 20 December 2026:

| What | Target | Measured |
|---|---|---|
| Open the app | under 2 s | 0.4 s |
| Read one page | under 3 s | 0.6 s at most |
| Promise to vibration (fixed rules) | under 5 s | 0.5 s |
| Promise to vibration (found only by Gemma) | under 5 s | 7.5 s (misses it) |
| Full demo, 5 times in a row (sentence typed) | works every time | 5 of 5 |
| 8 real papers from Indian banks and insurers, FD or insurance | all right | 7 of 8 at first, 8 of 8 after fixing the rules ([details](docs/REAL_PAPERS.md)) |

Version 1.1 (same phone, 20 December, signed release build): demo 5 of 5 in airplane mode. Measured on the debug build: The online AI answered in about half a second. Gemma needed about 6 seconds, and its first check after loading ran over the 8-second limit and was skipped.

The **Diagnostics** screen in the app measures these on your own phone.

## Build it yourself

You need Android Studio (it brings the Android SDK and a JDK).

```sh
git clone https://github.com/Fushiguro6286/VaadaCheck
cd VaadaCheck
export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"   # Git Bash on Windows; use your own SDK path elsewhere
./gradlew :app:testDebugUnitTest       # 154 unit tests
./gradlew :app:assembleDebug           # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease         # arm64 phones only
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Everything below is optional. A fresh clone builds and runs without it.

- **Online AI:** make a free key at [console.groq.com](https://console.groq.com) and add `GROQ_API_KEY=your-key` to `local.properties`. Without a key the app says that online AI is not set up, and goes on without it. A key inside an APK can be taken out by anyone who has the file, so use a free key with no card and delete it after the event.
- **Release signing:** put `storeFile`, `storePassword`, `keyAlias` and `keyPassword` in `keystore.properties` in the project root. Without it the release APK is built unsigned.
- **The 8 real papers** belong to their banks and insurers, so they are not in this repository. [How to add them](docs/REAL_PAPERS.md). The two invented papers are always there, with printable copies in `samples/`.

`local.properties`, `keystore.properties` and `*.jks` are git-ignored and must never be committed. Gradle runs on JDK 25 and downloads it if it is missing.

## Project layout

| Folder | What is in it |
|---|---|
| `app/src/main/java/.../core/` | The rules: reading the paper, finding promises, stamping them, the questions, the real return, all five languages. Plain Kotlin, no Android, unit tested. |
| `.../scan/` | Document scanner, PDF pages and text recognition (Latin and Devanagari). |
| `.../listen/` | Speech, the phone's voice and promise tracking. |
| `.../ai/` | Online AI (Groq), offline AI (Gemma), and the checks on what goes out and what comes back. |
| `.../receipt/` | The Vaada Receipt PDF. |
| `.../ui/` | Jetpack Compose screens. |
| `samples/` | The two sample papers and the script that prints them. |
| `docs/` | [Privacy](docs/PRIVACY.md), [demo](docs/DEMO.md), [video scripts](docs/VIDEO_SCRIPTS.md), [real papers](docs/REAL_PAPERS.md), [credits](docs/CREDITS.md), [progress](docs/PROGRESS.md). |

The full specification is [VAADACHECK_SPEC.md](VAADACHECK_SPEC.md).

## Limits we know about

- Tested on one phone model. Speech patterns were tuned on our own sentences, and real salespeople will use other words.
- Papers can be in English, Hindi or Marathi. ML Kit cannot read printed Bengali or Kannada.
- Bengali, Kannada and Marathi **speech** needs Google's online recognizer on phones without a pack for them. The app asks first.
- The Hindi, Bengali, Kannada and Marathi texts were written with AI help and are **not yet checked by native speakers**.
- The free online AI has a daily limit that everyone using this APK shares. When it is used up, the offline AI or the fixed rules take over.
- The receipt is the customer's own record. It is not a legal document and the app does not give financial advice.

Built with help from Claude Code. Libraries, fonts, models and licences: [docs/CREDITS.md](docs/CREDITS.md).
