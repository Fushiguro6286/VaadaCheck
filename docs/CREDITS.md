# Credits

Every library, font, model and AI tool used, with its licence. Update when something is added.

## In use now

| What | Version | Licence |
|---|---|---|
| Android Gradle plugin, AndroidX Core, Activity Compose, Lifecycle, Jetpack Compose (BOM 2026.02.01), Material 3 | see `gradle/libs.versions.toml` | Apache 2.0 |
| Kotlin | 2.4.0 | Apache 2.0 |
| Navigation Compose | 2.10.2 | Apache 2.0 |
| Lifecycle ViewModel Compose | 2.11.1 | Apache 2.0 |
| ML Kit Document Scanner (`play-services-mlkit-document-scanner`) | 16.0.0 | Google ML Kit Terms of Service |
| ML Kit Text Recognition v2, Latin and Devanagari, bundled models (`text-recognition`, `text-recognition-devanagari`) | 16.0.1 | Google ML Kit Terms of Service |
| Microsoft Edge (headless), used only on the computer to print the sample PDFs | system | not shipped |
| Anek Latin, Anek Devanagari, Anek Bangla, Anek Kannada fonts (EkType, github.com/EkType/Anek), from github.com/google/fonts | variable, wdth + wght | SIL Open Font License 1.1 (copy in `app/src/main/assets/licenses/OFL-Anek.txt`) |
| Android platform: TextToSpeech (Read aloud), PdfDocument (receipt), AndroidX Core FileProvider (sharing) | part of Android / AndroidX Core | Apache 2.0 |
| pypdf, used only on the computer to read back the receipt text in tests | installed | BSD 3-Clause, not shipped |
| Gradle | 9.5.0 | Apache 2.0 |
| JUnit | 4.13.2 | Eclipse Public License 1.0 |
| AndroidX Test, Espresso | 1.1.5 / 3.5.1 | Apache 2.0 |
| LiteRT-LM (`com.google.ai.edge.litertlm:litertlm-android`) | 0.18.0 | Apache 2.0 |
| Gemma 4 E2B (`gemma-4-E2B-it.litertlm` from `litert-community/gemma-4-E2B-it-litert-lm`), optional, runs on the phone | E2B instruction-tuned | Apache 2.0 (model card of `google/gemma-4-E2B-it`). Not shipped in the app or the repository: each user downloads it in the app from Hugging Face. |
| Groq API, free plan (online AI, optional) | OpenAI-compatible chat API | Groq Terms of Use. Called with Android's own `HttpsURLConnection`, no library. |
| `openai/gpt-oss-120b`, `openai/gpt-oss-20b`, `qwen/qwen3.8-27b`, run by Groq | hosted | Open-weight models, see each model card. Not shipped. |
| Android platform: PdfRenderer (Open a PDF), DownloadManager (Gemma download) | part of Android | Apache 2.0 |
| Python, used only on the computer to make the sample PDFs (`samples/make_samples.py`) | 3.13 | PSF License, not shipped |

## AI tools
- Claude Code (Anthropic), used to write code, tests, documents, the pitch deck, the video scripts and the Hindi, Bengali, Kannada and Marathi texts of the app (not yet checked by native speakers). Every change is built and tested before it is called done.
