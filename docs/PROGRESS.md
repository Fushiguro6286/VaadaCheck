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

- **Step 4 (17 Dec):** Consent, Listen, captions, promise cards, stamps, vibration, typed input. 101 tests, 101 pass (5 new: PromiseTracker).
  - `listen/SpeechListener.kt`: on-device SpeechRecognizer first, hi-IN, partial results, prefer offline, language switch hi-IN/en-IN high precision (API 34+). Checks Hindi with `checkRecognitionSupport` (33+), offers download, checks again after. Restarts after silence; no-match/timeout are normal. Busy/client errors: fresh recognizer, give up after 5. Online recognizer only after the user agrees on screen; badge then says "Online". API levels checked in the SDK's api-versions.xml; rules (main thread, `<queries>`, destroy) from the SpeechRecognizer reference page.
  - `listen/PromiseTracker.kt` (pure Kotlin, tested): growing partial results give one card per promise; a repeated promise shows again only if its number changes; removed promises can be heard again.
  - `ui/ConsentScreen.kt` (every time, spec wording), RECORD_AUDIO asked only after "Salesperson agrees". `ui/ListenScreen.kt`: badge, 28sp captions, cards (said bubble, stamp, reason, written strip with page), "Heard wrongly? Remove", typing, every problem state. `NotBuiltYetScreen` deleted.
  - Vibration: two strong pulses when a CONTRADICTED stamp lands, once per promise (ViewModel keeps the set, so scrolling or coming back does not buzz again).
  - Tested on the phone: Hindi speech pack was missing -> "Download Hindi speech" screen -> user tapped Google's 61 MB download -> installed=[en-US, hi-IN]. Typed demo sentence with Sample Life scanned: 2 cards, both CONTRADICTED (page 5 "not guaranteed", page 1 "life insurance policy"), vibration 0.47 s after the promise was found. Mic stops on Home and on Stop (checked in `dumpsys audio`: the recording is by `com.google.android.as`, the on-device service). Listening in airplane mode: "On this phone", no errors. Consent and Listen at 200% text.
  - Not tested by me: real spoken words (the computer's voice did not reach the phone). **User tested on 17 Dec: real speech gave captions and the phone vibrated (checkpoint passed).** en-IN is not installed on the phone, only en-US, so the language switch may skip English. 10-minute memory test not done yet.
- **Step 5 (17 Dec):** Questions, Real return, Vaada Receipt PDF, sharing. 105 tests, 105 pass (4 new: receipt content).
  - `core/PlainWords.kt`: verdict, promise titles, status words and "4.5% a year" in one place, so screens and the PDF always say the same thing.
  - `ui/QuestionsScreen.kt`: the 3 spec questions, each answered from the paper with the page strip, or "This paper does not say. Ask the bank...". **Read aloud** with Android TextToSpeech (en-IN, else English), "Stop reading" while it speaks, engine shut down when leaving.
  - `ui/RealReturnScreen.kt`: filled from the paper (yearly payment p4, years p3, payout year p3, maturity p4), each says which page; editable (digits only); "Changed by you. The paper says ...". Sample Life gives **4.5% a year**; with a heard 12% promise: "At 12% a year you would get ₹61,04,415, not ₹20,00,000" (= ₹61.04 lakh, spec). Shows the "not guaranteed" line under the result. Label sits above each box (floating labels broke at 200%); the box being edited stays on screen while the result above changes size.
  - `ui/ReceiptScreen.kt`: each promise with stamp, page strip and **I confirm / I don't confirm** (radio buttons, chosen one filled and ticked, not colour alone). Answers kept in memory only. Works with no promises ("No promises were heard").
  - `receipt/ReceiptContent.kt` (pure, tested) + `receipt/ReceiptPdf.kt`: A4 PdfDocument, Anek font (Hindi fallback), date, time, document type, each promise with what they said, status, reason, page line and the salesperson's answer, spec footer on every page. Written to `cache/receipts/vaada-receipt.pdf` (one file, replaced each time). Shared with `ACTION_SEND` through a FileProvider: not exported, only `cache/receipts/`, temporary read grant. **Delete everything** also deletes the receipt.
  - Entry points: Paper screen ("Questions to ask", "What you really earn"), each money-promise card on Listen, "Make the Vaada Receipt" under the cards and on Real return.
  - Tested on the phone: all screens at 100% and 200% text; sample flow in airplane mode; PDF made (71 KB, 1 page); share sheet opened with `vaada-receipt.pdf`; PDF text read back on the computer and matches (statuses, pages, answers, footer); Read aloud started and stopped; Delete everything leaves only `files/profileInstalled`; mic stops when leaving Listen; Back goes Receipt -> Real return -> Paper -> Home.
  - Not tested: opening the PDF in another app (the checkpoint, for the user); how the PDF looks (no PDF renderer on this computer, only its text was checked); the Read aloud voice (I can't hear the phone).
- **Step 5 checkpoint passed (17 Dec):** user shared the receipt; it opened in Google Drive and looked right.
- **Step 6, part 1 (17 Dec):** Gemma layer and Diagnostics, everything except running the model. 114 tests, 114 pass (8 new: Gemma reply check; 1 new: AI promise in the tracker).
  - `litertlm-android` 0.18.0 added; `uses-native-library` libvndksupport.so and libOpenCL.so (optional). API checked with javap on the 0.18.0 AAR and the official LiteRT-LM skill. No new permissions or exported components (merged manifest checked).
  - `ai/GemmaEngine.kt`: one thread owns the engine; load off the main thread, GPU then CPU; engine stored only after `initialize()` returns; new conversation per check, temperature 0.1, thinking off, 120 tokens max, 8 s limit then `cancelProcess()`; conversation closed before engine; a lock keeps check and release apart. If the GPU fails at the first reply, the next load uses the CPU.
  - `ai/GemmaPromiseFinder.kt` (pure, tested): spec instruction word for word; reply accepted only if it is one flat JSON object, the type is known, and the quote is in the sentence. A rate or years is kept only if that number is in the sentence.
  - Gemma runs only on finished sentences (and typed text) where the patterns found nothing. Off by default; loads only while the switch is on and Listen is open; released when Listen closes, when the switch goes off, and on `onTrimMemory` (background or low memory). Cards and the PDF say "Found by the AI on this phone. The same fixed rules checked it."
  - `ui/DiagnosticsScreen.kt` (link at the bottom of Home): app open (process start to first frame), slowest page of the last paper, spoken promise to vibration (from the start of that promise's sentence), memory every 30 s while Listen is open (start, now, highest), Gemma state, load time, backend and check counts. Each row says "Meets the target", "Misses the target" or "Not measured yet".
  - Tested on the phone, airplane mode: Gemma off: demo works. Gemma on without the model file: Listen says "the Gemma file is not on this phone. Checking works without it", demo still gives 2 CONTRADICTED. Measured: open 1.6 s, slowest page 0.6 s (5 pages: 625, 305, 320, 297, 347 ms), promise to vibration 0.45 s. Diagnostics at 100% and 200%.
  - Fixed: speech-to-vibration used the start of the latest speech, so room noise after typing made it look shorter than "found to vibration". Now it uses the start of the sentence that held the promise.
  - Not tested yet: Gemma itself (no model file yet), GPU vs CPU on this phone, Gemma memory use, 10-minute listening run. Debug APK is now 132 MB (LiteRT-LM native code for every CPU type); arm64 only in step 7.
- **Step 6, part 2 (18 Dec):** Gemma tested on the phone with the real model file, airplane mode. 115 tests, 115 pass (1 new: stop at the first whole JSON object).
  - Laptop shutdown had filled the Gradle 9.5.0 download with zeros ("Failed to bootstrap Gradle"). Deleted `~/.gradle/wrapper/dists/gradle-9.5.0-bin`, Gradle downloaded it again, clean build passes. `git fsck` clean, no zeroed source files.
  - Measured: **GPU** loads in 38 s, then 2 of 2 checks over 8 s (first piece after 2.3-3.6 s, ~0.18 s per piece, a reply needs ~35-40 pieces). **CPU** loads in 7.4 s; 11 checks (typed + room noise), 9 within 8 s, 2 skipped, 2 promises found, 0 replies thrown away, last check 5.5 s. Memory with Gemma loaded: 1415 MB (309 MB at start).
  - **User decision: CPU first, then GPU; 8 s limit kept.** Spec section 10 updated.
  - Reading the reply stops at the first whole JSON object (Gemma wraps it in ```json and sometimes adds text after it), then `cancelProcess()`. Log keeps timing and counts only.
  - Demo sentence with Sample Life, airplane mode: Gemma on and Gemma off both give CONTRADICTED "returns are not guaranteed", vibration 0.5 s after the sentence. **Step 6 checkpoint passed (tested by me with typed text).**
  - A promise only Gemma found ("government backed, nothing can go wrong" -> Guaranteed return) vibrated 7.5 s after the sentence: misses the 5 s target, expected for Gemma; the demo promises are caught by the fixed rules.
  - On this phone the app's own log lines sometimes stop showing in logcat (vivo); read the Diagnostics screen instead.
  - Not tested: Gemma with real speech, CPU thread counts (`Backend.CPU(numOfThreads)` exists, not tried), 10-minute run with Gemma on.

- **Step 7, part 1 (18 Dec):** security, release build, icon, rotation, TalkBack check, error states. 115 tests, 115 pass.
  - Security: `allowBackup="false"`; data extraction rules exclude root, device_root and external from cloud backup AND device transfer (Auto Backup doc: some makers still transfer with allowBackup off); `usesCleartextTraffic="false"`; old Android-11 backup file removed (min SDK 31). Release manifest checked with aapt2: not debuggable; exported = MainActivity only (ProfileInstallReceiver removed with `tools:node="remove"`; the startup initializer still installs the profile). Permissions: RECORD_AUDIO, VIBRATE, plus INTERNET and ACCESS_NETWORK_STATE from ML Kit/Play services. Logs checked: times, counts and error class names only.
  - **For PRIVACY.md (step 8):** ML Kit brings Google's datatransport library (`CctBackendFactory`), which can send ML Kit usage statistics to Google when online. We did not add it.
  - Release build: arm64-v8a only, 67 MB (debug 132 MB). R8 stays off (risk to ML Kit/LiteRT-LM native code). Signed from `keystore.properties` when the file exists, else unsigned, so a fresh clone builds.
  - Icon: adaptive vector, white tilted double-border stamp with a tick on stamp-pad blue, also the themed icon. Template webp icons deleted. Checked on the phone in App info.
  - Rotation: `configChanges` for orientation/size (Compose docs: Compose-only apps can do this), so turning the phone does not restart the mic, reload Gemma or stop Read aloud. Tested: rotating during Listen keeps captions, cards and "On this phone". `BottomPanel` puts its buttons in one row, equal height, when the screen is wider than tall; Home now uses `BottomPanel`. Every screen checked sideways at 100% and Home/Paper/Consent/Listen at 200%: nothing cut off. Tightest: Paper sideways at 200% (panel ~45% of the height, rest scrolls).
  - Accessibility: script check of the UI tree on every screen (each tappable has a label and is at least 48 dp): 0 problems. Stamp reads "Contradicted", paper strip "Written on page 1: ...", new cards are a polite live region. A live TalkBack run was not possible: TalkBack opened its first-run tutorial; turned it off again. **User to do a TalkBack pass by ear.**
  - Error states: Questions showed "Read aloud" before the voice was ready (a tap was lost): now "Getting Read aloud ready." until it is. Others already there (Paper, Listen, Real return, Receipt, Gemma lines).
- **Step 7, part 2 (18 Dec):** signed release APK and the checkpoint.
  - User made the release key (`vaadacheck-release.jks`, alias vaadacheck) and `keystore.properties` (both git-ignored, not opened by Claude). The build now trims the values: Notepad had left trailing spaces, which made the key file "not found". apksigner prints the user's certificate; release manifest re-checked: exported = MainActivity only, not debuggable, allowBackup false, cleartext off. Installed flags: no DEBUGGABLE, no ALLOW_BACKUP. App start 0.36-0.41 s.
  - **Checkpoint: full spec-16 demo 5 times in a row in airplane mode on the signed release APK, all 5 passed** (fresh app start each time, Gemma off): "This is NOT an FD" -> typed "Sir, this is just like an FD, 12% guaranteed" -> caption, CONTRADICTED, page 5, vibration (vibrator log) -> 4.5% a year -> "I don't confirm" checked -> share sheet with `vaada-receipt.pdf`. Also once by hand with screenshots. The sentence was typed, not spoken. Earlier tries failed only because of the test script (share sheet left open, swipes that flung too far, a text match on the instructions, once the app did not start: likely the screen had turned off, not confirmed); screen kept on for the final 5.
  - Gemma: adb can't copy into a release app's private folder, so the check ran with Gemma off (user decision). Debug app and Gemma file put back afterwards; Diagnostics says "Gemma file found (2.5 GB)".
- **Addition 1, spoken reply (19 Dec, spec 19):** on Contradicted the phone says "They said: <promise>. The paper says, on page N: <line>." (`core/PlainWords.spokenReply`, `listen/Speaker.kt`, queued TTS en-IN). The microphone is held while it speaks (`SpeechListener.hold`: cancels the recognizer, badge unchanged, restarts after). Listen shows "Reading aloud what the paper says. Listening again after that." and **Stop reading aloud**. 116 tests, 116 pass (1 new).
  - Tested on the phone, airplane mode: the phone's own speaker next to its mic, typed demo sentence: captions held only the typed sentence (no TTS words). `dumpsys audio`: recognition stopped while speaking (about 20 s for the 2 replies) and restarted after; Stop reading aloud restarted it within 1 s. 200% text checked. Full demo script 3 of 3 passed.
  - Not tested: hearing the voice (Claude can't hear the phone; the mic timing matches it), a salesperson talking over the voice.
- **Addition 2, Quick Settings tile (19 Dec, spec 19):** `OpenTile` (TileService). Android 14+ uses `startActivityAndCollapse(PendingIntent)` (the Intent version throws for apps targeting 14, per the Android 14 behaviour-changes page); locked phone: `unlockAndRun`. Exported only with `BIND_QUICK_SETTINGS_TILE`. White stamp-and-tick icon.
  - Tested on the phone: tile added with `cmd statusbar add-tile`; it shows at the top of Quick Settings. Tapping it opened MainActivity 5 of 6 times: the very first tap, right after adding the tile and force-stopping the app, showed the home screen; then 5 in a row worked (app killed each time, once force-stopped).
  - Not tested: tapping the tile on a locked phone (would need a screen lock on the user's phone).
- **Addition 3, real-paper tests (19 Dec, spec 19):** 8 public papers (4 FD, 4 insurance) in git-ignored `real-docs/`; sources and results in `docs/REAL_PAPERS.md`. Phone test `RealPaperTest` (same page-image + ML Kit + rules path as Try a sample, max 10 pages), runner `scripts/real-papers.sh`, computer test `RealPaperRulesTest` on the words the phone read (skipped without `real-docs/phone`). 124 tests, 124 pass.
  - First run 7 of 8 right, after 7 rule fixes 8 of 8 (`DocumentAnalyzer`: line counts, exit-penalty, certificate hand-in, ₹1,000 floor, maturity not from a premium line, two-term table header, "at least" limits). Each new test fails on the old rules (checked).
  - **Phone freeze found:** vivo freezes a process with no visible screen (`cgroup.freeze` = 1): the instrumented test stopped half-way at random pages. The test now opens MainActivity while it reads. The app itself is on screen while reading, so it is not affected (not seen in any app run).
  - **Demo check after the rule changes: NOT yet run on the phone** — the phone locked itself (PIN) during the test runs. Sample unit tests pass.
- **Step 8 (18 Dec):** README, PRIVACY, DEMO, CREDITS; fresh-clone build.
  - `README.md` (what it does, build, first run, Gemma setup, measured numbers, layout, limits), `docs/PRIVACY.md` (spec 11 in simple English), `docs/DEMO.md` (prep checklist, 90-second table, backups if something goes wrong, what was and was not tested).
  - ML Kit data disclosure page read (developers.google.com/ml-kit/android-data-disclosure): device info, package/version, latency, error codes, settings; HTTPS; no images or text listed; no opt-out given. In PRIVACY.md.
  - Gemma 4 E2B licence is **Apache 2.0** (Hugging Face model cards), not the Gemma Terms of Use: CREDITS fixed. Gemma moved to "In use". `samples/__pycache__` taken out of git and ignored.
  - Fresh clone (git clone into a temp folder): needs the SDK path (`ANDROID_HOME` or Android Studio's `local.properties`), as the README says. Then `assembleDebug`, `testDebugUnitTest` (115 tests, 115 pass) and `assembleRelease` (unsigned, no key in the clone) all pass.

## Phone
vivo T4x 5G (V2437), Android 15 / API 35, Funtouch OS 15, Dimensity 7300 (MT6878), ~6 GB RAM, 1080x2408 @ 440 dpi, serial 10MF8XFZDD0007C.
Has Android System Intelligence (`com.google.android.as`) with an on-device speech service. Hindi on-device pack installed on 17 Dec (installed=[en-US, hi-IN]).
`android install` does not exist in CLI 1.0: use `adb install -r` or `android run --apks=...`.

## Next
- Step 3 checkpoint still open: user prints `samples/sample-life.pdf`, scans it, and checks the answer and page.
- User: TalkBack pass by ear (step 7). Back up `vaadacheck-release.jks` and its password.
- User: rehearse the demo with the sentence spoken out loud (`docs/DEMO.md`); videos and pitch deck.
- Repo is public at https://github.com/Fushiguro6286/VaadaCheck (pushed 18 Dec, user decision). Push again only when the user asks.

## Open decisions
- **Kotlin 2.4.0 for LiteRT-LM: approved and done in step 1.** Tested in a throwaway copy on 17 Dec: LiteRT-LM 0.18.0 fails to compile with Kotlin 2.2.10 ("metadata is 2.4.0, expected 2.2.0"). With Kotlin 2.4.0 (toml `kotlin = "2.4.0"` plus `classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")` in the root `buildscript`) and AGP 9.3.3, `assembleDebug` passes. Only compiled, not run on a phone.

## Known problems
- Patterns are tuned on the spec's lines. Real speech will bring other wordings: test with real people in step 4 and add lines to the tests.
- User still has to check the RBI rule card wording against the RBI document before submitting.
- Not yet tested: scanning a real printed page with the camera (user does this at the checkpoint), a real bank paper, a gallery photo (only files in our own storage are deleted, gallery photos are left alone).
- The scanner needs one download by Play services while online. On this phone it is already there (it opened in airplane mode).
- Context7 plugin shows only sign-in tools, so it needs sign-in before use.
