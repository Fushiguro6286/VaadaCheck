# VaadaCheck

Native Kotlin + Jetpack Compose app that compares what a bank salesperson **says** with what the paper **says**.
**Source of truth: [VAADACHECK_SPEC.md](VAADACHECK_SPEC.md).** If chat and spec disagree, ask the user.
Plan: [docs/PLAN.md](docs/PLAN.md). Status and known problems: [docs/PROGRESS.md](docs/PROGRESS.md). Read PROGRESS first in a new session.

## Commands (Git Bash, from the project root)

```sh
ADB="$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"         # adb is not on PATH
./gradlew :app:assembleDebug            # build
./gradlew :app:testDebugUnitTest        # unit tests (core/ lives here)
./gradlew :app:installDebug             # install on the connected phone
"$ADB" install -r app/build/outputs/apk/debug/app-debug.apk   # install (CLI 1.0 has no `android install`)
"$ADB" shell am start -S -W -n com.luffy.vaadacheck/.MainActivity  # open, prints start time
android screen capture -o screenshots/<name>.png               # screenshot (look at it!)
android layout --pretty                 # UI tree as JSON
"$ADB" shell settings put system font_scale 2.0                # 200% text check (set back to 1.0)
```

Test results: `app/build/test-results/testDebugUnitTest/*.xml`. Always report pass/fail counts.

## Versions (keep them)
AGP 9.3.3 (built-in Kotlin, no `kotlin.android` plugin), Gradle 9.5.0, compile/target SDK 37, min SDK 31, Java 11 bytecode, Gradle daemon JDK 25.
Kotlin 2.4.0 (raised from the template's 2.2.10 with user approval, for LiteRT-LM): set in BOTH `gradle/libs.versions.toml` and the root `build.gradle.kts` buildscript.

## Rules that matter most
- The 90-second demo (spec section 16) must work every time, in airplane mode.
- Fixed rules in `core/` decide every status. AI only finds promises. Unsure means "Not found". Never "Written" without a document line.
- No fake or hard-coded results, even for samples. No TODOs, dead buttons or empty screens.
- Never log spoken words, document text or amounts. Never save audio. Delete scan images after reading.
- Never say something works unless you ran it. Say what you could not test.
- Check official docs (Context7, `android docs search`, spec section 18) before using ML Kit, SpeechRecognizer or LiteRT-LM.
- After every screen change: run on the phone, screenshot, check against spec section 8, and again at 200% text.
- Stop at each checkpoint in spec section 15. Update `docs/PROGRESS.md` and `docs/CREDITS.md`. Commit after each step.
- Never rewrite git history, force push, or push without asking. Don't install tools or plugins without asking.
- Talk to the user in simple English.
