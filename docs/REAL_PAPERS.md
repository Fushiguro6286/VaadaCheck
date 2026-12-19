# Real papers test

VaadaCheck was tested on 8 real, public documents from Indian banks and insurers (spec section 19). They are published on the companies' own websites. The PDFs are **not** in this repository: download them into `real-docs/` (git-ignored) to run the test yourself.

## In the app: Try a sample

The same 8 papers can be picked in **Try a sample** (20 Dec, user decision). To build the app with them, download the PDFs below and copy them into `app/src/main/assets/papers/` (git-ignored), with these file names. Without them the list is hidden and everything else works.

The documents belong to the banks and insurers. VaadaCheck is not connected to them.

## How it runs

The phone test (`app/src/androidTest/.../RealPaperTest.kt`) reads each PDF exactly like "Try a sample":
1. Each page becomes an image (at most 10 pages, the scanner's limit).
2. ML Kit reads the words on the phone.
3. The fixed rules decide FD or insurance and find the facts.

The file name gives the right answer: `fd-...` is a fixed deposit, `ins-...` is insurance. The test writes a report for each paper. A second test on the computer (`RealPaperRulesTest`) re-checks the rules on the words the phone read, in seconds.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
sh scripts/real-papers.sh          # phone connected and unlocked
./gradlew :app:testDebugUnitTest   # includes RealPaperRulesTest
```

## The papers

| File | What it is | Source |
|---|---|---|
| `fd-dbs-form.pdf` | DBS Bank India, resident fixed deposit form | [dbs.com](https://www.dbs.com/in/iwov-resources/pdf/banking-forms/resident-fixed-deposit-form.pdf) |
| `fd-idfc-form.pdf` | IDFC FIRST Bank, new-to-bank fixed deposit form | [idfcfirst.bank.in](https://www.idfcfirst.bank.in/content/dam/idfcfirstbank/pdf/account-opening/New-to-Bank-Fixed-Deposit-Form-V9.pdf) |
| `fd-sbm-terms.pdf` | SBM Bank India, fixed deposit terms | [sbm.bank.in](https://www.sbm.bank.in/pdf/terms-conditions/Fixed-Deposit-T&C.pdf) |
| `fd-ujjivan-terms.pdf` | Ujjivan Small Finance Bank, term deposit terms (17 pages) | [ujjivansfb.bank.in](https://www.ujjivansfb.bank.in/assets/TC_Comprehensive_Term_Deposits_Jul_26_7133465775.pdf) |
| `ins-hdfc-guaranteed-savings.pdf` | HDFC Life Guaranteed Savings Plan brochure | [hdfclife.com](https://www.hdfclife.com/content/dam/hdfclifeinsurancecompany/products-page/brochure-pdf/017985018-HDFC-Life-Guaranteed-Savings-Plan_Brochure_Retail.pdf) |
| `ins-indiafirst-guaranteed-benefit.pdf` | IndiaFirst Life Guaranteed Benefit Plan brochure | [indiafirstlife.com](https://www.indiafirstlife.com/content/dam/ifliwebsite/in/en/download-center/all-product-related-documents/withdrawn-products/indiafirst-life-guaranteed-benefit-plan-brochure-v5.pdf) |
| `ins-kotak-guaranteed-savings.pdf` | Kotak Guaranteed Savings Plan presentation | [kotaklife.com](https://www.kotaklife.com/assets/images/uploads/insurance-plans/Kotak-Guaranteed-Savings-Plan-Product-Presentation.pdf) |
| `ins-lic-new-endowment.pdf` | LIC's New Endowment Plan brochure | [licindia.in](https://licindia.in/documents/20121/1248951/Lic%2BNEW%2BENDOWMENT%2BPLAN%2B2024%2B%2B4x9%2Binches%2Bwxh%2Bsingle%2Bpages.pdf%2B-7th%2Bcut%2B%2BFinal.pdf/7e689bdb-3165-a266-83de-46ca5055ac00) |

## Results on the vivo T4x (19 Dec)

**First run: 7 of 8 right. After the fixes below: 8 of 8 right.** Reading took 1.7 to 20 seconds per paper (1 to 10 pages).

| Paper | Answer | Proof line the app shows |
|---|---|---|
| DBS form | FD | p1 "Resident Fixed Deposit Form" |
| IDFC form | FD | p1 "NEW TO BANK FIXED DEPOSIT FORM" |
| SBM terms | FD | p1 "Fixed Deposit Terms & Conditions" |
| Ujjivan terms | FD | (was "Not sure" before the fix) |
| HDFC Life | Insurance | p1 "An Individual Non-Linked Non-Participating Savings Life Insurance Plan" |
| IndiaFirst | Insurance | p1 "...Endowment Life Insurance Plan" |
| Kotak | Insurance | p1 "Life Insurance Plan" |
| LIC | Insurance | p1 "LIC's NEW ENDOWMENT PLAN" (was the weak "...Insurance Marketing Firms." until 20 Dec) |

## Mistakes the real papers found, and the fixes

Each fix has a test in `RealPaperRulesTest` that fails on the old rules (checked).

| Mistake | Paper | Fix |
|---|---|---|
| A 17-page FD terms paper was "Not sure": it says "policy" (the bank's own policies) a few times, but "term deposit" on about 150 lines | Ujjivan | Count lines as well as different words |
| A tax clause with "penalty" was taken as an early-withdrawal penalty | Ujjivan | "Penalty" counts only with a % or a word like premature, withdraw, closure |
| "The deposit certificate must be surrendered" was taken as a lock-in | Ujjivan | Handing in a certificate or receipt is not a lock-in |
| The text reader saw "Rs. 23.78,430" and the app read a maturity of ₹23 | Kotak | No premium or maturity under ₹1,000 |
| "Sum Assured at Maturity for an Annual Premium of ₹50,000" gave a maturity of ₹50,000 | IndiaFirst | A maturity is not taken from a line about the premium |
| Policy years read from the wrong column of a "PPT / Policy Term" table | Kotak | A header with both terms gives no value |
| "The rider's term is at least five years" became "You must pay for 5 years" | LIC | Limits (at least, up to, minimum) are not this policy's term |

## What this test does not cover

- **Camera photos.** The pages are clean PDF images. A photo of a paper on a desk has blur, shadows and angles. Scan printed copies with the app to try that.
- **Filled-in papers.** These are blank forms and brochures; a customer's own paper has their amounts and years. Here the only amounts found were the yearly premiums in two worked examples (Kotak ₹1,00,000, IndiaFirst ₹50,000). Where a paper gives no single clear value, the app leaves the fact empty rather than guessing.
- **"12% guaranteed" was "Not found" on all 4 insurance papers.** The first 10 pages don't say "not guaranteed" in plain words. Not found is the honest answer.
