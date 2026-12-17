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
| Anek Latin, Anek Devanagari fonts (EkType, github.com/EkType/Anek), from github.com/google/fonts | variable, wdth + wght | SIL Open Font License 1.1 (copy in `app/src/main/assets/licenses/OFL-Anek.txt`) |
| Android platform: TextToSpeech (Read aloud), PdfDocument (receipt), AndroidX Core FileProvider (sharing) | part of Android / AndroidX Core | Apache 2.0 |
| pypdf, used only on the computer to read back the receipt text in tests | installed | BSD 3-Clause, not shipped |
| Gradle | 9.5.0 | Apache 2.0 |
| JUnit | 4.13.2 | Eclipse Public License 1.0 |
| AndroidX Test, Espresso | 1.1.5 / 3.5.1 | Apache 2.0 |

| LiteRT-LM (`com.google.ai.edge.litertlm:litertlm-android`) | 0.18.0 | Apache 2.0 |

## Planned (added to this table when they are actually used)
- Gemma 4 E2B (`litert-community/gemma-4-E2B-it-litert-lm`): Gemma Terms of Use. The model file is not shipped in the app or the repository.

## AI tools
- Claude Code (Anthropic), used to write code, tests and documents. Every change is built and tested before it is called done.
