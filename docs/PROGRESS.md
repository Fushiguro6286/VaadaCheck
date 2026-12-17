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

## Phone
vivo T4x 5G (V2437), Android 15 / API 35, Funtouch OS 15, Dimensity 7300 (MT6878), ~6 GB RAM, 1080x2408 @ 440 dpi, serial 10MF8XFZDD0007C.
Has Android System Intelligence (`com.google.android.as`) with an on-device speech service. Hindi offline support not yet checked.
`android install` does not exist in CLI 1.0: use `adb install -r` or `android run --apks=...`.

## Next
- Step 2 checkpoint: user sees the test counts.
- Then step 3: sample PDFs (from Fixtures SAMPLE_LIFE / SAMPLE_BANK text), ML Kit scanner, text recognition, Verdict.
  Verdict shows the type proof line with its page AND "You must pay every year for N years" with its page (user confirmed, 17 Dec).

## Open decisions
- **Kotlin 2.4.0 for LiteRT-LM: approved and done in step 1.** Tested in a throwaway copy on 17 Dec: LiteRT-LM 0.18.0 fails to compile with Kotlin 2.2.10 ("metadata is 2.4.0, expected 2.2.0"). With Kotlin 2.4.0 (toml `kotlin = "2.4.0"` plus `classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")` in the root `buildscript`) and AGP 9.3.3, `assembleDebug` passes. Only compiled, not run on a phone.

## Known problems
- Patterns are tuned on the spec's lines. Real speech will bring other wordings: test with real people in step 4 and add lines to the tests.
- User still has to check the RBI rule card wording against the RBI document before submitting.
- `ui/NotBuiltYetScreen.kt` stands in for Scan, Sample and Listen. It must be deleted when steps 3 and 4 replace it.
- Context7 plugin shows only sign-in tools, so it needs sign-in before use.
