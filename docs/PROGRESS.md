# Progress

Update this after every step, so a new session can continue.

## Done
- **Step 0 (17 Dec):** checked tools, created CLAUDE.md, .gitignore, .claude/settings.json, docs/, first git commit.
  - Template build (`assembleDebug`) and its example unit test pass.
  - Versions: AGP 9.3.3, Gradle 9.5.0, Kotlin 2.2.10, compile/target SDK 37, min SDK 31, Gradle daemon JDK 25 (auto-downloaded by Gradle), system JDK 24.
  - Android CLI 1.0 installed (1.1 available, not updated). adb 36.0.0 at `%LOCALAPPDATA%\Android\Sdk\platform-tools`.

- **Step 1 (17 Dec):** Kotlin 2.4.0 (user approved), AndroidX raised (core-ktx 1.20.0, activity-compose 1.13.0, lifecycle 2.11.1), Navigation Compose 2.10.2.
  - Anek Latin + Anek Devanagari in `res/font/`, chained with `Typeface.CustomFallbackBuilder` (Theme: `ui/theme/Type.kt`). OFL text in `assets/licenses/`.
  - Theme from spec tokens, light only, `forceDarkAllowed=false`, dark system-bar icons always.
  - `ui/components/Stamp.kt`: double border, tilt, 250 ms press, `onLanded` callback for vibration, snaps when "Remove animations" is on. Stamp text grows with system text only up to 1.2x so CONTRADICTED is never cut.
  - `ui/HomeScreen.kt`, `ui/VaadaNavHost.kt`. `core/Models.kt` written from spec section 5.
  - Tested on the phone: Home at 100% and 200% text, stamps at 200%, no-animation mode, Back. Cold start 0.65-1.46 s (`am start -W`, debug build).

- **Step 2 (17 Dec):** all of `core/` with unit tests. 92 tests, 92 pass.
  - PromiseFinder: 30/30 spec promise lines, 0/8 safe lines alerted (targets 24 and 0). Also the demo sentence in English and as the Hindi recognizer writes it in Devanagari.
  - DocumentAnalyzer: 10/10 fixtures typed (target 9). Fixtures in `app/src/test/.../core/Fixtures.kt`; SAMPLE_LIFE and SAMPLE_BANK are the exact text for the step 3 sample PDFs.
  - ReturnCalculator: the 4 spec rows and the 61.04 lakh check pass. Sample Life gives 4.5%.
  - PromiseChecker follows the spec table. Tested: WRITTEN and CONTRADICTED always carry a document line; no "fraud", "scam" or "don't buy" in any explanation.
  - FORCED_ADDON: with no document it says "Scan the paper to check this" (spec); with a document, the rule card. `PromiseChecker.FORCED_ADDON_RULE_CARD` is there for the UI to show at any time.
  - Checked the tests can fail: turning off negation and moving payments to year end made 10 tests fail.

- **Step 3 (17 Dec):** sample papers, scan, text recognition, Verdict. 96 tests, 96 pass (4 new: OCR line order).
  - `samples/sample-life.txt` and `sample-bank.txt` are the ONE source of the sample text: the unit tests read them, and `python samples/make_samples.py` prints them to PDF with Edge headless and copies the PDFs to `assets/samples/`.
  - `scan/DocumentScanner.kt` (ML Kit scanner, up to 10 pages, gallery import on, asks Play services to download it early), `scan/TextReader.kt` (Latin + Devanagari bundled models in parallel; samples rendered with PdfRenderer at 1240 px wide), `scan/OcrLayout.kt` (pure Kotlin: Hindi lines replace Latin nonsense at the same spot; pieces on one row joined).
  - `ui/SessionViewModel.kt` keeps the document in memory only; scan images are deleted after reading (only files inside the app's own storage). `ui/PaperScreen.kt`: reading progress, Verdict, no-words / can't-read / scanner-didn't-open / empty states, Delete everything. `ui/SampleScreen.kt`.
  - Tested on the phone: Sample Life -> "This is NOT an FD. It is insurance." with page 1 proof and "You must pay every year for 10 years." page 3. Sample Bank -> "This is an FD.", page 1. Both also in airplane mode. Scanner opens (no camera permission asked) online and in airplane mode; cancel returns to the same screen. Delete everything goes Home. 200% text: no cut-off text. Error screens checked with temporary builds that opened on each state.
  - Reading speed (sample PDFs, debug build): 215-620 ms per page (target under 3 s). Logged as numbers only.
  - Merged manifest: no CAMERA. INTERNET + ACCESS_NETWORK_STATE come from ML Kit / Play services. Exported in debug: MainActivity, plus PreviewActivity and ComponentActivity from debug-only tooling, and ProfileInstallReceiver (needs DUMP). Recheck in the release build in step 7.

## Phone
vivo T4x 5G (V2437), Android 15 / API 35, Funtouch OS 15, Dimensity 7300 (MT6878), ~6 GB RAM, 1080x2408 @ 440 dpi, serial 10MF8XFZDD0007C.
Has Android System Intelligence (`com.google.android.as`) with an on-device speech service. Hindi offline support not yet checked.
`android install` does not exist in CLI 1.0: use `adb install -r` or `android run --apks=...`.

## Next
- Step 3 checkpoint: user prints `samples/sample-life.pdf`, scans it, and checks the answer and page.
- Then step 4: Consent, Listen, captions, promise cards, stamps, vibration, typed input. Delete `NotBuiltYetScreen` there.

## Open decisions
- **Kotlin 2.4.0 for LiteRT-LM: approved and done in step 1.** Tested in a throwaway copy on 17 Dec: LiteRT-LM 0.18.0 fails to compile with Kotlin 2.2.10 ("metadata is 2.4.0, expected 2.2.0"). With Kotlin 2.4.0 (toml `kotlin = "2.4.0"` plus `classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")` in the root `buildscript`) and AGP 9.3.3, `assembleDebug` passes. Only compiled, not run on a phone.

## Known problems
- Patterns are tuned on the spec's lines. Real speech will bring other wordings: test with real people in step 4 and add lines to the tests.
- User still has to check the RBI rule card wording against the RBI document before submitting.
- `ui/NotBuiltYetScreen.kt` now stands in only for Listen. Delete it in step 4.
- Not yet tested: scanning a real printed page with the camera (user does this at the checkpoint), a real bank paper, a gallery photo (only files in our own storage are deleted, gallery photos are left alone).
- Debug APK is 79 MB (text models for every CPU type). Limit to arm64-v8a for the release build in step 7.
- The scanner needs one download by Play services while online. On this phone it is already there (it opened in airplane mode).
- Context7 plugin shows only sign-in tools, so it needs sign-in before use.
