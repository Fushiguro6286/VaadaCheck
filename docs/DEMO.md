# The 90-second demo

This is the demo from spec section 16. On 18 Dec it worked 5 times in a row, in airplane mode, on the signed release build.

## Before you start (5 minutes)

Do these once, while the phone is still online:

- [ ] Install the app. Open **Listen** once and download Hindi speech if the app asks.
- [ ] Do one full practice run, so the microphone permission is already given. A permission popup in the middle of the demo wastes time.
- [ ] Phone vibration is on (not silent with vibration off). Volume up.
- [ ] Text size and display size at normal, screen rotation locked to upright.
- [ ] **Do not disturb** is on, with vibration still allowed (check it in the practice run). A notification on top of the app spoils the film.
- [ ] Screen timeout of at least 2 minutes, battery above 30%.
- [ ] The app is in **English** (the button on Home says अ/A English).
- [ ] Turn on **airplane mode**, and check that Wi-Fi is off too. Keep the airplane icon visible when you film.
- [ ] Open the app fresh: swipe it away from recent apps, then open it. It starts on Home.

If the app asks about **online AI**, answer it before you film. The demo is in airplane mode, so it is not used.

Gemma does not need to be on. The demo promises are caught by the fixed rules in half a second.

## The 90 seconds

| Time | Do | Say | The screen shows |
|---|---|---|---|
| 0:00 | Show the airplane icon. Tap **Try a sample**, then **Sample Life**. | "No internet. The bank gave this grandmother a paper. VaadaCheck reads it." | Pages being read, then in red: **This is NOT an FD. It is insurance.** with the line from page 1, and "You must pay every year for 10 years" from page 3. |
| 0:20 | Tap **Listen to the promise**, then **Salesperson agrees**. | "The salesperson agrees to be listened to. Nothing is recorded, it stays on this phone." | The **On this phone** badge. |
| 0:30 | The judge says clearly: **"Sir, this is just like an FD, 12% guaranteed."** | | The caption appears, the phone vibrates, the red **CONTRADICTED** stamp lands. Under it: "The paper says the returns are not guaranteed", with the line from **page 5**. A second card, "It is like an FD", is also Contradicted, page 1. Then the phone **reads aloud**: "They said: 12% return, guaranteed. The paper says, on page 5: Returns are not guaranteed..." (about 20 seconds for both cards). Tap **Stop reading aloud** to move on sooner. |
| 0:50 | On the 12% card, tap **What you really earn**. | "And what does she really earn?" | **4.5% a year.** "At 12% a year you would get ₹61,04,415, not ₹20,00,000." |
| 1:05 | Tap **Make the Vaada Receipt**. Hand the phone to the judge. | "Sir, please confirm your promise." | Each promise with its stamp and page, and two buttons. |
| 1:10 | The judge taps **I don't confirm**. | | The red button is ticked. |
| 1:15 | Tap **Share PDF**. Pick an app. | "This receipt goes to her son, before she signs." | The share sheet with `vaada-receipt.pdf`. |
| 1:25 | Press Back until the paper screen ("This is NOT an FD"), then tap **Delete everything**. | "And everything is gone from the phone." | Home. |

## If a judge asks about the questions or the AI (30 seconds, not part of the 90)

On Listen, scroll to **Ask before you sign** and tap **Ask it for me**: the phone asks the next important question aloud, and the reply goes into the receipt. With the switch on, it asks by itself after about 12 quiet seconds. If that gets in the way of your 90 seconds, turn the switch off in the practice run. For the AI, open **AI helper** on Home.

## If a judge asks about languages (20 seconds, not part of the 90)

Home, tap **अ/A**, tap **हिन्दी** (or any other), then **Try a sample**. The same answer comes in that language, and the paper's own line stays as it is printed. In airplane mode, use Hindi for speech: Bengali, Kannada and Marathi speech need the internet on this phone. Afterwards set the language back to English.

## If something goes wrong

| Problem | What to do |
|---|---|
| The caption shows other words, or no promise appears | Tap **Type what they said** and type the sentence. It goes through the same rules. If a wrong promise appeared, tap **Heard wrongly? Remove**. |
| A popup asks for the microphone | Tap **While using the app**. Next time, do a practice run first. |
| Listen asks to download Hindi speech | Airplane mode is on and the pack is missing. Use **Type what they said**, and download the pack later when online. |
| The app shows the wrong screen | Tap **Delete everything** (or go Home), then **Try a sample** again. |

## What we tested and what we did not

- Tested 5 times in a row on the vivo T4x: every step up to Share PDF, with the sentence **typed**, in airplane mode, release build.
- **Not tested with the sentence spoken out loud** in these 5 runs. Rehearse it on the demo phone, in a room like the demo room: speech recognition depends on the room and the speaker. Typing is the backup.
- Sharing was tested up to the share sheet. In airplane mode, a messaging app will send the PDF only once the phone is back online. To show it opening, pick a PDF viewer or a Files app.
