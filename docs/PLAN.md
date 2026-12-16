# VaadaCheck build plan

Spec: [../VAADACHECK_SPEC.md](../VAADACHECK_SPEC.md). Deadline 20 Dec 2026, 11:59 PM IST. Target: submit by 6 PM.

## Order of priority
1. The 90-second demo (spec 16) works every time, in airplane mode.
2. Honest results. "Not found" when unsure.
3. Memorable, easy design for a 70-year-old (bank form + rubber stamp).
4. Privacy (spec 11).
5. Fast and stable on the real phone (spec 12).

## Steps

| Step | Day | What gets built | Checkpoint |
|---|---|---|---|
| 0 | 17 Dec | Tools check, CLAUDE.md, .gitignore, docs, git | You approve this plan |
| 1 | 17 Dec | Theme tokens, Anek fonts, Stamp component, Navigation, Home screen | Opens on your phone and looks good |
| 2 | 17 Dec | `core/`: TextNormalizer, DocumentAnalyzer, PromiseFinder, PromiseChecker, ReturnCalculator + unit tests (30 promise lines, 8 safe lines, 10 document fixtures, 4 return values) | Test counts shown |
| 3 | 17 Dec | Two sample PDFs, ML Kit scanner, text recognition (Latin + Devanagari), Verdict screen, "Try a sample" | A printed sample gives the right answer and page |
| 4 | 18 Dec | Consent, Listen (on-device speech, restart loop, captions), promise cards, stamps, vibration, typed input, delete a promise | "Sir, 12% guaranteed milega" vibrates within 5 s |
| 5 | 18 Dec | Questions (+ read aloud), Real return (editable), Receipt (confirm / don't confirm), PDF + share | The PDF opens in another app |
| 6 | 19 Dec | Gemma 4 E2B layer with on/off switch, Diagnostics screen with measured numbers | Airplane mode works with Gemma on and off |
| 7 | 19 Dec | All error/empty/permission states, 200% text, TalkBack, rotation, app icon, security review, signed release APK | Full demo 5 times in a row in airplane mode |
| 8 | 20 Dec | README, CREDITS, PRIVACY, demo script, fresh-clone build | Builds from a fresh clone |

If we fall behind: skip step 6 first. Never skip step 7.

## Key design choices
- **One `SessionViewModel`** holds the scanned document facts, promises and confirmations in memory only. "Delete everything" clears it.
- **`core/` is plain Kotlin** with no Android imports, so every rule is unit tested on the computer.
- **"Try a sample" is not a shortcut.** The app opens the bundled sample PDF, turns each page into an image (`PdfRenderer`), and runs the same text recognition and analysis as a camera scan.
- **Sample PDFs** are made from HTML with Microsoft Edge in headless mode (already on Windows, nothing to install). Hindi text uses Windows' Nirmala UI font.
- **Speech:** on-device `SpeechRecognizer` in `hi-IN`, restarted after each silence. Partial results feed captions and early promise finding, so the vibration can come before the sentence ends.
- **Vibration and stamp** start in the same frame. The stamp animation follows the system "remove animations" setting.
- **Library versions:** AGP, Gradle and Kotlin stay as the template made them. The template's AndroidX libraries (core-ktx 1.10.1, activity-compose 1.8.0, lifecycle 2.6.1) are old; I will raise only these when Navigation Compose and ViewModel need newer ones.

## Main risks

| Risk | Effect | Plan |
|---|---|---|
| LiteRT-LM 0.18.0 needs Kotlin 2.4. Tested today: with the template's Kotlin 2.2.10 the build **fails**; with Kotlin 2.4.0 (AGP stays 9.3.3) it **builds**. | No Gemma without a Kotlin change | Needs your decision. Change only at step 6, so steps 1 to 5 are not at risk. |
| On-device Hindi speech may be missing on your phone (it depends on the maker). | The airplane-mode demo would have no live captions | Check on your phone as soon as it is connected. "Type what they said" always works. |
| The ML Kit document scanner downloads itself through Google Play services the first time. | Scanning fails in airplane mode if it was never used online | Open the scanner once online before the demo. Diagnostics will show if it is ready. |
| Hindi speech pack must be downloaded once (Android 13+). | Same as above | Download button in the app, then check again. |
| Gemma 4 E2B is about 2.6 GB and needs a lot of memory. | Slow load or out of memory | Load only when switched on, release on leaving Listen. Skip step 6 if needed. |
| OCR on a printed page under bank lights | Wrong or missing facts | Large clear print in samples. Unsure always becomes "Not found". |
| The recognizer may write English words in Devanagari ("एफडी", "गारंटीड"). | Missed promises | Patterns in all three forms, tested with the spec's 30 lines. |
| Four days | Unfinished steps | Stop at every checkpoint, keep PROGRESS.md current, skip step 6 first. |
