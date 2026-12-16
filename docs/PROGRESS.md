# Progress

Update this after every step, so a new session can continue.

## Done
- **Step 0 (17 Dec):** checked tools, created CLAUDE.md, .gitignore, .claude/settings.json, docs/, first git commit.
  - Template build (`assembleDebug`) and its example unit test pass.
  - Versions: AGP 9.3.3, Gradle 9.5.0, Kotlin 2.2.10, compile/target SDK 37, min SDK 31, Gradle daemon JDK 25 (auto-downloaded by Gradle), system JDK 24.
  - Android CLI 1.0 installed (1.1 available, not updated). adb 36.0.0 at `%LOCALAPPDATA%\Android\Sdk\platform-tools`.

## Next
- Waiting for the user to approve the plan (step 0 checkpoint).
- Then step 1: theme, fonts, stamp, navigation, Home screen.

## Open decisions
- **Kotlin 2.4.0 for LiteRT-LM.** Tested in a throwaway copy on 17 Dec: LiteRT-LM 0.18.0 fails to compile with Kotlin 2.2.10 ("metadata is 2.4.0, expected 2.2.0"). With Kotlin 2.4.0 (toml `kotlin = "2.4.0"` plus `classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")` in the root `buildscript`) and AGP 9.3.3, `assembleDebug` passes. Only compiled, not run on a phone.
- Demo step 1 says "page 3". Page 1 will hold the insurance title; page 3 holds the 10-year payment line. Confirm what the Verdict should show for "page 3".

## Known problems
- No phone was connected during step 0, so nothing has been run on a device yet.
- Context7 plugin shows only sign-in tools, so it needs sign-in before use.
