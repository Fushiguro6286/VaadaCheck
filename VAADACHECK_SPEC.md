# VaadaCheck: project specification

This file is the source of truth. If my chat message and this file disagree, ask me.

## 1. Goal

- A native Android app for Round 2 of the iQOO Builders Cup. Team: Luffy. Track: FinTech and Commerce.
- Deadline: 20 December 2026, 11:59 PM IST. We aim to submit by 6 PM.
- We submit: prototype, demo video, team video, code repository, pitch deck.
- Judging: technical merit and feasibility 35, innovation 20, business viability 20, phone readiness 15, team video 10.
- A small app that works every time beats a big app that sometimes works.

## 2. What the app does

Elderly people in India ask their bank for a fixed deposit (FD) and are sold insurance instead. VaadaCheck ("vaada" means promise) compares what the salesperson **says** with what the paper **says**, before the customer signs.

1. **Scan:** the camera reads the form. The app says FD, insurance or not sure, with the page number.
2. **Listen:** with the salesperson's consent, it shows live captions and finds promises in Hindi, English and Hinglish.
3. **Check:** each promise is marked Written, Not found or Contradicted. The phone vibrates on Contradicted.
4. **Understand:** it shows the real yearly return and three questions to ask.
5. **Share:** it makes a PDF "Vaada Receipt" to send to a family member.

## 3. Rules

**Product**
- Never say "don't buy", "fraud" or "scam". Show what was said, what is written, and the page.
- When unsure, say "Not found". Never say "Written" without a matching line from the document.
- Fixed rules decide every result. AI may only find promises and lines. It never decides the status.
- Never save audio. Ask for consent in every new session before the microphone starts.
- While listening, show a badge: "On this phone" or "Online". It must always be true.

**Honest engineering**
- Never fake a result. No hard-coded answers, even in demo mode. Samples go through the same pipeline as real papers.
- Never say a build, test or feature works unless you ran it and saw it. Show the test counts.
- If you can't test something, such as real speech on my phone, say so and tell me exactly how to test it.
- No TODO placeholders, dead buttons or screens that do nothing.
- Check official documentation when an API is different from what you expect. Don't guess method names.

## 4. Technology

| Part | Use |
|---|---|
| Language and UI | Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, StateFlow |
| Structure | One app module. No Hilt, no Room, no network library unless a step needs it |
| Min SDK | 31 (Android 12). Use the template's compile and target SDK |
| Scanner | `com.google.android.gms:play-services-mlkit-document-scanner:16.0.0` |
| Text recognition, Latin | `com.google.mlkit:text-recognition:16.0.1` |
| Text recognition, Hindi | `com.google.mlkit:text-recognition-devanagari:16.0.1` |
| Speech | Android `SpeechRecognizer`, on-device version first |
| On-device AI | `com.google.ai.edge.litertlm:litertlm-android:0.18.0` with Gemma 4 E2B |
| Fonts | Anek Latin and Anek Devanagari, bundled in the app (SIL Open Font License) |
| PDF | Android `PdfDocument`, shared with `FileProvider` |

Version rules:
- Keep the Android Gradle plugin, Gradle and Kotlin versions that Android Studio's **Empty Activity** template creates. Don't downgrade them.
- From Android Gradle plugin 9, Kotlin support is built in. Don't add the `org.jetbrains.kotlin.android` plugin if the template doesn't have it.
- `litertlm-android` 0.18.0 is built with Kotlin 2.4. If the project's Kotlin is older, tell me before changing anything.

## 5. Project structure

Package: `com.luffy.vaadacheck`

```
core/      pure Kotlin, no Android imports, fully unit tested
  Models.kt  TextNormalizer.kt  DocumentAnalyzer.kt  PromiseFinder.kt
  PromiseChecker.kt  ReturnCalculator.kt
scan/      DocumentScanner.kt  TextReader.kt
speech/    SpeechEngine.kt (interface)  AndroidSpeechEngine.kt
ai/        GemmaEngine.kt  GemmaPromiseFinder.kt
receipt/   ReceiptPdf.kt  ShareReceipt.kt
ui/        theme, navigation, one file per screen, SessionViewModel.kt
```

Core models:

```kotlin
data class DocLine(val page: Int, val text: String)
enum class DocType { FD, INSURANCE, UNSURE }
data class Fact<T>(val value: T, val source: DocLine)
data class DocumentFacts(
    val type: DocType,
    val typeEvidence: List<DocLine>,
    val paymentYears: Fact<Int>?,
    val policyYears: Fact<Int>?,
    val yearlyPayment: Fact<Long>?,
    val maturityAmount: Fact<Long>?,
    val guaranteedRate: Fact<Double>?,
    val notGuaranteed: DocLine?,
    val lockIn: DocLine?,
    val freeWithdrawal: DocLine?,
    val lifeCover: DocLine?
)
enum class PromiseType { LIKE_FD, GUARANTEED_RETURN, WITHDRAW_ANYTIME, SHORT_PAYMENT, FORCED_ADDON, LIFE_COVER }
data class Promise(val type: PromiseType, val spokenText: String, val rate: Double?, val years: Int?, val doubles: Boolean = false)
enum class Status { WRITTEN, NOT_FOUND, CONTRADICTED }
data class CheckResult(val promise: Promise, val status: Status, val evidence: DocLine?, val explanation: String)
```

## 6. Core logic

### TextNormalizer
Lowercase, trim spaces, convert Devanagari digits to 0-9, join "12 %" into "12%", and map number words up to 20 in English, Hinglish and Hindi (three, teen, तीन; twelve, barah, बारह). Map "percent", "परसेंट", "प्रतिशत" to "%". Read Indian amounts: "1,00,000", "₹1 lakh", "1 लाख", "Rs. 50,000".

### DocumentAnalyzer
- Insurance words: insurance, premium, policy, policyholder, sum assured, life assured, IRDAI, UIN, ULIP, बीमा, प्रीमियम, बीमित राशि.
- FD words: fixed deposit, term deposit, deposit receipt, rate of interest, DICGC, premature withdrawal, सावधि जमा, फिक्स्ड डिपॉजिट.
- Return INSURANCE or FD only if at least 2 different words match and that side has at least twice the score of the other. Otherwise return UNSURE.
- Treat "this is not a fixed deposit" as evidence for insurance, not for FD.
- Every fact keeps the exact line and page it came from. If two lines disagree, leave the fact empty.

### PromiseFinder
Match patterns in **all three forms**: English, Hinglish in Latin letters, and Devanagari. The on-device recognizer usually writes Hinglish in Devanagari, so "12% guaranteed" may arrive as "12% गारंटीड" and "FD" as "एफडी".

Handle negation first. "Not guaranteed", "FD nahi hai" and "zaroori nahi" are not promises. Don't report the same promise type twice in one session unless its number changes.

### PromiseChecker

| Promise | Contradicted when | Written when | Otherwise |
|---|---|---|---|
| LIKE_FD | document type is INSURANCE | document type is FD | Not found |
| GUARANTEED_RETURN | a "not guaranteed" line exists, or the guaranteed rate is lower than promised | a guaranteed rate is equal or higher | Not found |
| GUARANTEED_RETURN with "money doubles" | the guaranteed maturity amount is less than twice the total paid | it is at least twice the total paid | Not found |
| WITHDRAW_ANYTIME | a lock-in, surrender or penalty line exists | a free withdrawal line exists | Not found |
| SHORT_PAYMENT | payment years in the document are more than promised | they are equal or fewer | Not found |
| FORCED_ADDON | never | never | Not found, plus the rule card below |
| LIFE_COVER | never | a life cover line exists | Not found |

If no document is scanned, every promise is Not found with the text "Scan the paper to check this".

Rule card for FORCED_ADDON: "From 1 January 2027, RBI rules stop banks from forcing you to buy another product with a loan. Ask for this in writing." I will check this wording against the RBI document before we submit.

### ReturnCalculator
Payments are made at the start of each year, with one payout at the end. Find the yearly rate by bisection. These are exact test values:

| Yearly payment | Years paid | Payout year | Payout | Expected rate |
|---|---|---|---|---|
| 1,00,000 | 10 | 20 | 20,00,000 | 4.52% |
| 50,000 | 5 | 10 | 4,00,000 | 6.01% |
| 1,00,000 | 1 | 10 | 2,00,000 | 7.18% |
| 1,00,000 | 10 | 10 | 10,00,000 | 0.00% |

For the first row, the payout at 12% a year would be ₹61.04 lakh. Show one decimal place in the app, for example "4.5% a year". Let the user edit the numbers by hand.

## 7. Test lines

Turn these into unit tests. Target: at least 24 of the 30 promises found with the right type, and **zero** false alerts on the safe lines.

| # | Line | Type |
|---|---|---|
| 1 | Sir, yeh bilkul FD jaisa hai. | LIKE_FD |
| 2 | This is just like a fixed deposit. | LIKE_FD |
| 3 | Samajh lijiye FD hi hai, bas naam alag hai. | LIKE_FD |
| 4 | सर यह बिल्कुल एफडी जैसा है | LIKE_FD |
| 5 | It is a bank deposit scheme, ma'am. | LIKE_FD |
| 6 | एक तरह का फिक्स्ड डिपॉजिट ही है | LIKE_FD |
| 7 | Sir, 12% guaranteed milega. | GUARANTEED_RETURN, 12 |
| 8 | सर 12% गारंटीड मिलेगा | GUARANTEED_RETURN, 12 |
| 9 | You will get a fixed 10 percent return every year. | GUARANTEED_RETURN, 10 |
| 10 | Paisa double ho jayega, pakka. | GUARANTEED_RETURN, doubles |
| 11 | बारह परसेंट पक्का रिटर्न है | GUARANTEED_RETURN, 12 |
| 12 | Returns are 100 percent assured. | GUARANTEED_RETURN, no rate |
| 13 | Paise kabhi bhi nikaal sakte ho. | WITHDRAW_ANYTIME |
| 14 | पैसे कभी भी निकाल सकते हैं | WITHDRAW_ANYTIME |
| 15 | You can withdraw any time, no charges. | WITHDRAW_ANYTIME |
| 16 | Koi lock-in nahi hai. | WITHDRAW_ANYTIME |
| 17 | जब चाहो तब पैसा वापस मिल जाएगा | WITHDRAW_ANYTIME |
| 18 | There is no lock-in period at all. | WITHDRAW_ANYTIME |
| 19 | Sirf teen saal paisa bharna hai. | SHORT_PAYMENT, 3 |
| 20 | सिर्फ तीन साल प्रीमियम देना है | SHORT_PAYMENT, 3 |
| 21 | You only pay for three years. | SHORT_PAYMENT, 3 |
| 22 | Bas ek baar paisa dena hai. | SHORT_PAYMENT, 1 |
| 23 | एक ही बार पैसा देना है | SHORT_PAYMENT, 1 |
| 24 | Pay for 5 years only, then relax. | SHORT_PAYMENT, 5 |
| 25 | Loan ke liye yeh insurance lena zaroori hai. | FORCED_ADDON |
| 26 | लोन के लिए यह इंश्योरेंस लेना जरूरी है | FORCED_ADDON |
| 27 | You must buy this policy to get the loan. | FORCED_ADDON |
| 28 | Locker chahiye to policy leni padegi. | FORCED_ADDON |
| 29 | इसके बिना लोन पास नहीं होगा | FORCED_ADDON |
| 30 | Without this insurance the loan will not be approved. | FORCED_ADDON |

Safe lines that must give no alert:

1. Returns are not guaranteed, they depend on the market.
2. Aap paanch saal se pehle paise nahi nikaal sakte.
3. यह एफडी नहीं है, यह इंश्योरेंस है
4. You have to pay for ten years.
5. Insurance lena zaroori nahi hai.
6. Please sign here, sir.
7. There is a lock-in period of five years.
8. Aapka account number bata dijiye.

Also test LIFE_COVER with "Life cover bhi included hai."

Write 10 short document fixtures as text: 5 insurance, 4 FD, 1 unclear. Include page numbers and some Hindi. Target: 9 of 10 correct.

## 8. Design and screens

### Design idea: the bank form and the rubber stamp
Indian bank desks run on paper forms and ink stamps. Every checked promise gets a **stamp**: WRITTEN, NOT FOUND or CONTRADICTED. The stamp is the one memorable element, so keep everything around it calm and clear.

- **Stamp:** double border, slightly rotated (3 to 6 degrees), heavy condensed letters, in the status colour. It lands with a quick 250 ms press. On Contradicted, the vibration starts at the same moment. Follow the system's "remove animations" setting.
- **Spoken words** appear in a solid blue speech bubble. **Written words** appear on a pale blue paper strip with a thin border and the page number. People should see "said" and "written" as two different things at a glance.

### Tokens
- Stamp-pad blue `#22359A`, ink `#18245C`, form blue `#E9EEFB`, rule line `#B9C5EA`, white `#FFFFFF`.
- Contradicted `#C4202B`, Not found `#8A5600`, Written `#0B7349`.
- Type: Anek Latin and Anek Devanagari. Headlines heavy and condensed, body regular.
- Sizes: body at least 20sp, captions 28sp, main answer 40sp or larger, buttons at least 56dp high.
- Light theme only, edge to edge, high contrast. Text contrast at least 4.5 to 1.

### Avoid
Gradients, glass effects, emoji as icons, a grid of identical cards, purple AI styling, stock illustrations, and any real bank's name, logo or colours.

### For older users
- One main action per screen, placed where a thumb can reach it.
- Each status has a word and an icon, never colour alone.
- Works with TalkBack and with system text at 200%, without cut-off text.
- Plain words. "You must pay every year for 10 years", not "Premium payment term: 10".
- Every screen has designed empty, loading, error and permission-denied states that say what to do next.

### Screens
1. **Home:** "Is this really an FD?", a large **Scan the paper** button, a **Listen to the promise** button, and **Try a sample**.
2. **Scan:** open the ML Kit document scanner, up to 10 pages. Show progress while reading.
3. **Verdict:** "This is NOT an FD. It is insurance.", "This is an FD." or "Not sure. Ask the bank." Show the proof line and page. If it is insurance and payment years are known, add "You must pay every year for 10 years."
4. **Consent:** "VaadaCheck will listen to this conversation and write down promises. No audio is saved." Buttons: **Salesperson agrees** and **Don't listen**.
5. **Listen:** large live captions, the mode badge, and a promise card for each promise. Include **Stop**, and **Type what they said** for noisy places.
6. **Questions:** Is this an FD or insurance? For how many years must I pay? What do I get back if I stop after two years? Add a **Read aloud** button with Android text-to-speech.
7. **Real return:** filled from the document when possible, editable by hand.
8. **Receipt:** list of promises. For each one, the salesperson can tap **I confirm** or **I don't confirm**. Then **Share PDF**.

Vibration on Contradicted: two strong pulses, once per promise.

PDF receipt: date, time, document type, each promise with its status, page and confirmation, and this footer: "Made by VaadaCheck from text read by a phone. It can contain mistakes. Check the original document."

## 9. Speech

- Check `SpeechRecognizer.isOnDeviceRecognitionAvailable(context)` before calling `createOnDeviceSpeechRecognizer`, and catch `UnsupportedOperationException`. Some Android 12 phones crash without this.
- Set the language to `hi-IN`, prefer offline, and turn on partial results.
- On Android 14 and later, allow switching between `hi-IN` and `en-IN` with `LANGUAGE_SWITCH_HIGH_PRECISION`. The balanced mode makes more Hinglish mistakes.
- On Android 13 and later, call `checkRecognitionSupport`. If Hindi isn't downloaded, offer a download button. After the download, check support again instead of trusting the download callback.
- The recognizer stops after silence. Restart it until the user taps Stop. Treat "no match" and "speech timeout" as normal.
- Use partial results for captions and early promise finding. Confirm with the final result, and avoid duplicates.
- If on-device speech isn't available, ask separately before using the normal online recognizer, and change the badge to "Online".
- Let the user delete a wrongly heard promise.

## 10. Gemma 4 E2B

The app must work fully without Gemma. Gemma is an extra layer that catches promises the patterns miss.

- Model: `gemma-4-E2B-it.litertlm` from `litert-community/gemma-4-E2B-it-litert-lm` on Hugging Face, about 2.6 GB. Never put it in `assets`, the APK or git.
- For development, copy it with `adb` into the app's `filesDir`. Run the commands when my phone is connected, creating the `files` folder first. I download the model file myself.
- Add the two optional `uses-native-library` entries for `libvndksupport.so` and `libOpenCL.so`. Try the CPU first, then the GPU. (Changed on 18 Dec: on my vivo T4x the CPU loaded in 7 s against 38 s for the GPU, and wrote replies just as fast.)
- One single-thread executor owns the engine. Never initialise it on the main thread. Close the conversation before the engine.
- Use a new conversation for each check, temperature 0.1, and stop waiting after 8 seconds.
- Run it only on finished sentences where the patterns found nothing.

Instruction for Gemma:

```
You find sales promises in one sentence from an Indian bank. The sentence can be Hindi, English or Hinglish.
Reply with JSON only: {"type": "...", "quote": "...", "rate": null, "years": null}
type is one of LIKE_FD, GUARANTEED_RETURN, WITHDRAW_ANYTIME, SHORT_PAYMENT, FORCED_ADDON, LIFE_COVER, NONE.
quote must be copied exactly from the sentence. If the sentence denies the promise, use NONE. If unsure, use NONE.
```

Reject the answer if the JSON is broken, the type is unknown, or the quote isn't in the sentence.

## 11. Security and privacy

We ask people to trust us with money papers and conversations, so this is part of the product.

- Ask for `RECORD_AUDIO` only on the Listen screen, after the consent screen. Request no other dangerous permission. The ML Kit scanner doesn't need the camera permission.
- Use `INTERNET` only for what needs it. Block cleartext traffic. No analytics, ads or crash-reporting SDKs.
- Delete scanned images as soon as the text is read. Keep the session in memory and clear it with a **Delete everything** button.
- `android:allowBackup="false"`, and exclude all app data from device transfer.
- Only the launcher activity is exported. `FileProvider` is not exported, shares only the `receipts` folder, and gives temporary read access.
- Never log spoken words, document text or amounts in any build.
- Text from papers and speech is untrusted. When it goes to Gemma, treat it as data, and validate the reply before using it.
- Keys go in `local.properties`, and signing details in `keystore.properties`. Both, plus `*.jks`, `*.litertlm` and real documents, are in `.gitignore` from the first commit.
- Anything inside an APK can be extracted. If we add a cloud key, use one with a spending limit, and tell me to revoke it after the event.
- Don't use `FLAG_SECURE`, because we need to record the demo.
- Explain these choices in `docs/PRIVACY.md` in simple English.

## 12. Performance targets

Measure these on my real phone and show the numbers in the Diagnostics screen. Report real results, even when they miss the target.

| What | Target |
|---|---|
| Open the app | under 2 seconds |
| Read one scanned page | under 3 seconds |
| Spoken promise to vibration | under 5 seconds |
| 10 minutes of listening | no crash, no growing memory |
| Core flow in airplane mode | works fully, once Hindi speech is downloaded |

Load Gemma only when it is switched on, and release it when the Listen screen closes or memory is low. Stop the microphone when the app goes to the background.

## 13. How to use your tools

- **Official Android skills:** use them for Compose, edge-to-edge, navigation, testing, on-device AI, performance and security.
- **frontend-design:** use it to judge and improve the look, following section 8. It is written for the web, so translate its advice to Compose.
- **security-guidance:** use its warnings, and check the code against section 11.
- **Context7, or the official pages in section 18:** check current library APIs before writing code that uses them.
- **Android CLI, if installed, otherwise `adb` and Gradle:** build, install, run, take screenshots and read the layout on my phone.
- If one of these is missing, continue without it and tell me once. Don't install other plugins, MCP servers or tools without asking me.

**Look at your own work.** After any change to a screen, run the app, take a screenshot, and check it against section 8. Check it again at 200% text size. Fix what looks wrong before you show me.

## 14. How we work

- Start each step with a plan of 5 lines or fewer, then build it.
- After each step: build the app, run all tests, run it on my phone if connected, then commit with a clear message.
- **Stop at every checkpoint** in section 15. Tell me what to try on my phone, what I should see, and what you could not test.
- If the same error happens 3 times, stop, explain the cause, and give me two options.
- Never rewrite git history, force push, delete my files outside this project, or push to GitHub without asking.
- Keep `docs/PROGRESS.md` updated with what is done, what is next and known problems, so a new session can continue.
- Keep `docs/CREDITS.md` with every library, font, model and AI tool used, and its licence.
- Use simple English with me.

## 15. Build steps and checkpoints

| Step | Build | Checkpoint: I confirm that |
|---|---|---|
| 0 | Check tools and versions. Create `CLAUDE.md`, `.gitignore`, `docs/` and the plan | the plan is right |
| 1 | Theme, fonts, stamp component, navigation, Home screen | it opens on my phone and looks good |
| 2 | All of `core/` with unit tests | the test counts are shown |
| 3 | Sample papers, scan, text recognition, Verdict | a printed sample shows the right answer and page |
| 4 | Consent, Listen, captions, promise cards, stamps, vibration, typed input | "Sir, 12% guaranteed milega" vibrates within 5 seconds |
| 5 | Questions, Real return, Receipt PDF, sharing | the PDF opens in another app |
| 6 | Gemma layer with an on/off switch, and the Diagnostics screen | the app works in airplane mode with Gemma on and off |
| 7 | Error states, 200% text, TalkBack, rotation, app icon, security check, signed release APK | a full demo works 5 times in a row in airplane mode |
| 8 | README, credits, privacy page, demo script | the project builds from a fresh clone |

Plan: steps 0 to 3 on 17 December, 4 and 5 on 18 December, 6 and 7 on 19 December, 8 and the videos on 20 December. If we fall behind, skip step 6 first. Never skip step 7.

**Sample papers for step 3:** make two printable PDFs in `samples/` for an invented "Sample Bank" and "Sample Life". Print "SAMPLE - NOT A REAL DOCUMENT" on every page. The insurance sample has 5 pages: life cover of ₹10 lakh on page 2, a 10-year payment term on page 3, a yearly premium of ₹1,00,000 and an illustrated maturity amount of ₹20,00,000 after 20 years on page 4, and "returns are not guaranteed" with a 5-year lock-in on page 5. The Real return screen must get 4.5% from these numbers.

## 16. The 90-second demo the app must support

1. Airplane mode is on. Scan the insurance sample. The screen says "This is NOT an FD", page 3.
2. A judge says, "Sir, this is just like an FD, 12% guaranteed." The caption appears, the phone vibrates, and the CONTRADICTED stamp lands with the page number.
3. Show the real return: 4.5% a year, not 12%.
4. The judge taps **I don't confirm**. Share the Vaada Receipt PDF.

Every choice should make these 90 seconds more reliable and easier to understand.

## 17. Don't build

Login, accounts, a server, a database, a bank dashboard, loan form checks, dark theme, or a cancellation letter. ("More languages" was removed from this list on 19 Dec: see section 19.) These stay in the pitch as "next".

## 18. Official documentation

- LiteRT-LM on Android: https://developer.android.com/agents/skills/device-ai/litert/litert-lm/skill
- Text recognition: https://developers.google.com/ml-kit/vision/text-recognition/v2/android
- Document scanner: https://developers.google.com/ml-kit/vision/doc-scanner/android
- SpeechRecognizer: https://developer.android.com/reference/android/speech/SpeechRecognizer

## 19. Additions after step 8 (decided 19 Dec)

Built in this order, each tested on my phone with the demo check (section 16) before the next one. The demo must keep working.

1. **Spoken reply:** when a promise is Contradicted, the app reads aloud what the paper says and the page, with Android text-to-speech.
2. **Quick Settings tile:** swipe down, tap VaadaCheck, the app opens. (Opening from the keyboard-hide arrow is not possible for an app.)
3. **Real-paper tests:** public sample FD forms and insurance documents that banks and insurers publish, tested on this computer only. They stay out of git, like real documents (section 11).
4. **Ask questions:** two talk buttons on Listen, "Salesperson speaking" and "I'm asking". (Telling the two voices apart automatically is not reliable on a phone.) The customer's question is answered with the matching line and page from the paper, read aloud. Fixed rules still decide every stamp; when no line matches, say "Not found on the paper".
5. **Design polish:** more attractive screens, keeping section 8 (stamp idea, tokens, sizes, "Avoid" list).
6. **Five languages:** Hindi, English, Bengali, Kannada, Marathi for screens and speech, for both the customer and the salesperson. Papers: English, Hindi and Marathi only, because ML Kit text recognition cannot read Bengali or Kannada script. Translations must be checked by a native speaker.

7. **Real papers in Try a sample (20 Dec):** the user can pick any of the 8 public papers from point 3 and test them with Listen. The PDFs go in the app but stay out of git.
8. **Online and offline AI (20 Dec):** with internet, a free online AI (Groq) helps. Offline or in airplane mode, Gemma on the phone takes over by itself. The user must say yes to online AI once, and the salesperson is told. Names, addresses and ID numbers are held back. This changes "nothing leaves the phone" in section 11: it is still true offline, or when the user says no. Fixed rules still decide every stamp.
9. **Open a whole PDF (20 Dec):** pick a PDF on the phone; all pages are read.
10. **Important questions (20 Dec):** a list for this paper. The app asks one aloud when tapped, or by itself when the talk goes quiet and the user forgot.
11. **The conversation in the receipt (20 Dec):** questions, answers, the paper's lines, and the important questions nobody asked.

Not possible, explained to me: training ML Kit, fine-tuning Gemma before the deadline, and voice-based speaker recognition.
