# Privacy in VaadaCheck

We ask people to trust us with their money papers and their conversations. So privacy is part of the app, not an extra. This page says, in simple words, what the app does with your information.

## The short version

- The paper and the conversation are read **on your phone**. We have no server and no account.
- **Online AI is off until you say yes.** If you say yes, some words (never sound or pictures) go to an AI company called Groq while there is internet. See "Online AI" below.
- What the app learns is kept in memory only. **Delete everything** clears it, and so does closing the app. The receipt file it writes, the Vaada Receipt, is removed by Delete everything too.
- The app never records sound. It only turns speech into words, on the phone unless you agree to online speech.
- The app works fully in airplane mode, with Hindi and English speech. Speech in some other languages may need the internet: see below.

## The paper

- The scanner is Google's document scanner, part of Google Play services. VaadaCheck itself does not ask for the camera.
- **Open a PDF** reads a file you pick. The app makes a temporary copy, reads the pages on the phone and deletes the copy.
- The words are read on the phone with ML Kit text recognition. Its models are inside the app.
- **Each page image is deleted as soon as its words are read.** The words stay in memory only, with their page numbers, so the app can check promises and answer your questions from the paper. They are never written to a file or a log. Some lines go to the online AI if you allowed it.
- "Try a sample" uses papers that are built into the app: two invented ones and 8 public ones from bank and insurer websites. Nothing is downloaded.

## The conversation

- The microphone is used only on the Listen screen, and only after the salesperson agrees on the consent screen. The app asks again in every new session.
- Speech becomes text with Android's **on-device** speech recognizer. The badge then shows **On this phone**.
- If the phone cannot turn your language into text by itself, the app asks you separately before it uses Google's online recognizer. On our test phone this is so for Bengali, Kannada and Marathi. If you agree, the sound goes to Google and the badge says **Online**. It never switches to online on its own, and it asks again each time. You can also choose to listen in Hindi on the phone, or type.
- No audio is ever saved. The microphone stops when you leave Listen, tap Stop, or the app goes to the background.
- If a promise was heard wrongly, you can remove it.
- **I'm asking** works the same way: your question becomes text on the phone, and fixed rules look for the matching line on the paper. If they find nothing, the AI helper may look too.
- When a promise is Contradicted, the app reads the paper's line aloud with Android's text-to-speech. While it speaks, the microphone pauses, so the app never writes down its own voice.

## Online AI (only if you say yes)

- The app asks you once. You can change the answer in **AI helper** on Home.
- The salesperson is told on the consent screen, every time, even if there is no internet at that moment.
- **What goes out:** finished sentences the fixed rules did not understand, questions they could not answer, and lines of the paper about the product (premium, charges, years, and so on). It goes over HTTPS to Groq's servers, which are outside India.
- **What is held back:** lines and sentences that speak of a name, address, phone, account, policy number, Aadhaar, PAN, passport, OTP or PIN, and the line after such a label. Long numbers, e-mail addresses and ID codes are replaced with "[hidden]".
- **This filter is made of rules, so it can miss something**, for example a name in the middle of an ordinary sentence. If you want to be certain, say no.
- Groq says it does not keep customer data from such requests by default ([their page](https://console.groq.com/docs/your-data)). We cannot check that ourselves.
- It can only suggest. Its quote must really be in the sentence or on the paper, or it is thrown away.

## Gemma, the offline AI (optional)

- Gemma is an AI model that runs **on the phone**, with no internet. You download it once in **AI helper** (2.6 GB, from Hugging Face) and can remove it there.
- It is used when the online AI is not. The sentence is treated as data, not as an instruction. Its answer is checked before it is used: broken answers, unknown promise types, and quotes that are not really in the sentence are thrown away.
- Gemma can only suggest a promise. Fixed rules decide every stamp.

## The Vaada Receipt

- The PDF is written into the app's private folder. Only one receipt exists at a time, and **Delete everything** removes it.
- When you tap **Share PDF**, you choose the app it goes to. That app gets temporary permission to read this one file. After that, the receipt is in that app and follows that app's rules.

## What is stored on the phone

| What | Where | How long |
|---|---|---|
| Words of the paper, heard promises, your questions, captions | Memory only | Until Delete everything or the app closes |
| Page images | The app's private folder | Deleted right after reading |
| Vaada Receipt PDF | The app's private folder | Until the next receipt or Delete everything |
| The language you chose for the app | The app's private settings | Until you uninstall the app. It says nothing about your paper or talk, so Delete everything leaves it. |
| Your choices: online AI yes or no, and asking by itself on or off | The app's private settings | Until you uninstall the app |
| Gemma model file (only if you download it) | The app's own folder | Until you remove it in AI helper or uninstall the app |

## Permissions

| Permission | Why |
|---|---|
| Microphone (`RECORD_AUDIO`) | Captions on the Listen screen, after consent. This is the only permission the app asks you for. |
| Vibration (`VIBRATE`) | The phone vibrates when a promise is Contradicted. |
| Internet, network state | Online AI if you said yes, and the Gemma download if you ask for it. Google's ML Kit and Play services libraries use them too. |

## What Google's libraries send

The app has **no analytics, no ads and no crash-reporting tools**. But Google's ML Kit, which we use for scanning and reading text, sends some usage statistics to Google when the phone is online. Google's [ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure) says this is:

- device information (maker, model, Android version),
- the app's package name and version,
- performance numbers (such as how long reading took) and error codes,
- settings (such as image format and size).

Google says this is sent over HTTPS, used for diagnostics and usage analytics, and not passed to third parties. The page does not list images or the text that was read. The page does not say how to turn this off. In airplane mode, nothing can be sent.

## How the app is protected

- **No backups:** Android's cloud backup is off, and all app data is excluded from copying to a new phone.
- **No plain HTTP:** unencrypted network traffic is blocked.
- **Closed doors:** only the app's main screen can be opened by other apps. The Quick Settings tile must also be open to the system, but Android lets only its own system UI use it (`BIND_QUICK_SETTINGS_TILE`), and all it does is open the main screen. The file sharer is closed to other apps, can share only the receipts folder, and gives read access only for the moment of sharing.
- **Logs:** the app never writes spoken words, document text or amounts to the phone's log. It logs only times, counts and error names.
- **One key in the app:** the APK holds a free Groq key with no card behind it. Someone could take it out and use up the daily limit, but it opens no data of yours. It is deleted after the event. Signing keys stay on the developer's computer and are never in git.

## One thing we chose not to do

We did not block screenshots and screen recording (`FLAG_SECURE`), because we need to record the demo. Your screen can show amounts from the paper, so take care when you record or share your screen.
