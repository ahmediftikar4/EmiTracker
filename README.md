# EMI Tracker

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/ahmediftikar4/EmiTracker)](https://github.com/ahmediftikar4/EmiTracker/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84)

*Made by [ifSite Consulting](https://ifsite.in/en). Open source under the [Apache License 2.0](LICENSE).*

An Android app to keep track of all your EMIs: credit-card EMIs, consumer loans, home and car loans.
For each loan it builds a month-wise schedule split into principal, interest, GST and fees. It also
tracks the people your loans are for, money they owe you outside loans, and payments, full or partial.

**Private by design:** no account, no ads, no analytics and no internet permission. Everything stays
on the phone unless you export a backup or share an image yourself.

<p>
<img src="docs/home.png" width="190">
<img src="docs/detail.png" width="190">
<img src="docs/share-image.png" width="190">
<img src="docs/about.png" width="190">
</p>
<p>
<img src="docs/people.png" width="190">
<img src="docs/person.png" width="190">
<img src="docs/person-share.png" width="190">
<img src="docs/home-dark.png" width="190">
</p>

*Screenshots use made-up sample data.*

## Download

Get the APK from the [latest release](https://github.com/ahmediftikar4/EmiTracker/releases/latest)
(`EmiTracker-<version>.apk`), open it on the phone and allow installing from that source. It contains
only the app: no loans, people or other data. Installing a newer APK updates the app and keeps your
data. Android 8.0 or newer.

## Features

- **Add any number of loans.** Enter the amount, tenure and first EMI date, then either:
  - the **interest rate**, and the EMI is calculated, or
  - the **monthly EMI** from your statement, and the interest rate is worked out from it.
    Switching between the two carries the calculated value across.
- **GST on interest** (18% by default, can be switched off), as charged on credit-card and shopping EMIs.
- **Processing fee** as ₹ or %, plus GST on the fee, charged in month 1.
- **Other monthly charges**, such as loan insurance or a platform fee.
- **Month-by-month schedule**, grouped by Indian financial year with yearly principal and interest
  totals (useful for Section 24 / 80C). Tap a month to see the exact split down to the paisa.
- **Cost breakdown**: total interest, total GST, fees, total payable, and an **effective rate**
  (the true annual cost once GST and fees are included).
- **Mark EMIs paid or unpaid**: use the "Mark paid" button on a loan card or the detail screen, or tap any
  month in the schedule. Each change asks for confirmation. When marking an EMI paid, the dialog offers
  to mark earlier unpaid EMIs too, and a paid EMI can be moved back to unpaid.
- **Overdue tracking**: an unpaid EMI past its due date is flagged as overdue in the schedule, on its
  loan card and in the home summary.
- **Share as an image** (WhatsApp, SMS or any app). Both images are a fixed 9:16 phone-screen
  frame and use a dark design with a "Made by ifsite.in" footer. Each is sent with a one-line caption.
  - **EMI reminder** (share icon on a loan card, or "Share" on a month in the schedule): that EMI's
    due date and full breakdown (principal, interest, GST, fees), plus a short loan summary. When more
    is owed than that EMI, it adds **Total due now**, or **Total to pay by <date>** when that includes
    an EMI that isn't due yet; the box is red if anything is overdue, amber otherwise. Caption:
    `EMI 5 of 12 · ₹8,220.34 to pay`.
  - **Loan summary** (share button at the top of a loan's screen): the whole loan in one image:
    overview, where your money goes, and repayment progress. Caption:
    `Bike Loan · loan summary · 5 of 24 EMIs paid`.
- **People tab**: keep a list of the people your loans are for (add or delete names). When adding or
  editing a loan, attach it to someone or leave it unattached; their name shows on the loan. Opening a
  person shows only their loans, with the same summary card. Deleting a person keeps their loans.
- **Other dues**: on a person's page, add money they owe you outside any loan: a name, the date it
  was borrowed, an optional due date and the amount. Mark each one paid or unpaid (with confirmation);
  paid ones move to their own section and stop counting. The summary card adds the unpaid total, and
  when something is due this month a **To pay in October** box shows this month's EMIs + other dues,
  including unpaid ones from earlier months.
- **Dues you owe**: when adding a due, choose **They owe me** or **I owe them**. What you owe a person
  gets its own section on their page, with the same paid, part-payment and comment options, and the
  top card shows **You owe them** and the **Net** balance. It never counts towards what they have to
  pay or appears in their share image.
- **Share a person's month** (share icon on a person's page or their card in People): their EMIs due
  this month, each with the full breakdown, the other dues due this month (name and amount), and the
  total of both. Caption: `Asha · October 2026 · ₹5,251.32 to pay`.
- **Part payments**: when marking an EMI or an other due paid, choose **Full amount** or
  **Part payment** and enter what was paid. Several part payments can be recorded, each with its date
  and an optional comment; once they add up to the full amount it becomes paid. Every "to pay" total,
  the cards and the share images count only what is left. The schedule itself (and outstanding
  principal) changes only when an EMI is fully paid. **Clear part payments** undoes them.
- **Payment comments**: when marking an EMI or an other due paid, add an optional comment
  ("Paid in cash", "Paid to my account", "UPI", "Advance payment" are one tap away, or type your own).
  It shows with the paid status in the schedule and on the due's card, and is never put in share images.
- **Backup** (About → Backup): **Export data** saves every loan and person, with paid EMIs, other dues
  and comments, to a JSON file you pick (Downloads, Drive, ...). **Import data** reads one back: it
  shows what will change first, then replaces loans and people with the same ID or name and adds the
  rest; anything not in the file is kept. The data as it was before each import is kept in the app's
  private files (`backups/before-import.json`).
- **About screen** (ⓘ on the home screen): app version, the ifSite signature animation (tap to replay), who
  makes it (ifSite Consulting, with links to ifsite.in and hello@ifsite.in), and how your data is stored.
- **Opens straight to your loans**, with no launch animation.
- **App icon**: a ring of 12 monthly EMIs, most of them paid, around a rupee sign. It is an adaptive
  icon with a monochrome layer for themed icons.
- **Loans that started in the past**: when saving one, the app asks whether the EMIs already due were paid.
- **Home summary**: this month's total, what's still to pay, any overdue amount, outstanding principal,
  and what's left to pay overall.
- Light and dark theme. Data is saved on the phone (`files/loans.json`); there is no account and the app has
  no internet permission. People and their other dues are in `files/people.json`. Android's own device backup may include these files.

## How the maths works

`domain/LoanCalculator.kt` holds all the calculation code and has no Android dependencies.

| Item | Formula |
|---|---|
| EMI | `P·r·(1+r)^n / ((1+r)^n − 1)`, `r = annual rate / 12 / 100`, rounded to paise |
| Rate from EMI | Solves the EMI formula for `r` by bisection |
| Monthly interest | `outstanding × r`, rounded to paise. Principal part = EMI − interest |
| GST on interest | `interest × GST%`, every month (if enabled) |
| Processing fee | `₹` amount or `% × principal`, plus `fee × GST%`, both added to month 1 |
| Last EMI | Adjusted so the balance ends at exactly ₹0 (same as banks do) |
| Effective rate | IRR of the real monthly outflows (EMI + GST + fees), annualised |

The EMI you type in is **principal + interest only**. GST is added on top, which is how card issuers bill it.

## Building

Open the folder in Android Studio and press Run. From the command line:

```bash
./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

For real use and for judging smoothness, use the **release** build. Debug builds of Compose apps run
much slower, so animations stutter there.

```bash
./gradlew assembleRelease
```

- R8 shrinks and optimizes the code, taking the APK from about 12 MB to 1.7 MB.
- `app/src/main/baseline-prof.txt` makes Android compile the app's code ahead of time at install.
- For testing, the release build is signed with the local debug key. Before publishing, set up your
  own upload key (Build > Generate Signed App Bundle); Google Play rejects the debug key.

Motion is defined in `ui/theme/Motion.kt`:
- Screen changes use a 400 ms shared-axis slide and fade with Material emphasized easing. Going back
  plays it in reverse, whether from the on-screen arrow, the back gesture or the back button (they
  share one back action, see `ui/EmiApp.kt`). On the home screen, back closes the app as usual.
- Schedule rows open and close on springs.

Stack: Kotlin 2.4, Jetpack Compose (Material 3), Navigation Compose, kotlinx.serialization.
AGP 9.4, compileSdk 37, minSdk 26 (Android 8.0+). Application id `in.ifsite.emitracker`.

## Project layout

```
app/src/main/java/com/emitracker/
  domain/      Loan and Person models, LoanCalculator (EMI, rate solve, schedule, IRR), part payments,
               MonthDue (a person's month), Backup (export format and import merge), Money/Date formatting
  data/        LoanRepository and PeopleRepository: JSON file storage, written atomically
  ui/home/     Loan list + this month's summary
  ui/people/   People tab, a person's page, other dues
  ui/detail/   Overview, cost breakdown, progress, month-wise schedule
  ui/edit/     Add/edit form with live calculation (LoanForm holds parsing + validation)
  ui/share/    Share images (EmiShareCard, LoanSummaryCard, PersonShareCard), the 9:16 frame, captions and
               "Total due now" logic, and the share screen
  ui/about/    About screen and the Backup card (export/import)
  ui/brand/    The ifSite signature animation (IfSiteFilm) on the About screen
  ui/components/  Shared pieces: amount rows, paid/unpaid dialogs, the "Made by ifsite.in" footer
  ui/Brand.kt  App and maker details (name, links, colours) used across the app
app/src/main/res/font/  Instrument Serif and Azeret Mono (the ifsite.in typefaces) for the About screen's
                        animation; SIL Open Font License 1.1, see app/src/main/assets/licenses/
app/src/test/  Unit tests for the calculator, paid/overdue tracking, part payments, people and other dues,
               backup import, formatting, form validation and share captions
```

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for how to build, test
and submit changes, and [SECURITY.md](SECURITY.md) for reporting security problems privately.

## License

Copyright 2026 ifSite Consulting

Licensed under the Apache License, Version 2.0 (the "License"); you may not use this project except
in compliance with the License. You may obtain a copy of the License in [LICENSE](LICENSE) or at
<https://www.apache.org/licenses/LICENSE-2.0>.

Unless required by applicable law or agreed to in writing, software distributed under the License is
distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
implied. See the License for the specific language governing permissions and limitations under the
License.

The bundled Instrument Serif and Azeret Mono typefaces are licensed separately under the SIL Open
Font License 1.1; see [NOTICE](NOTICE) and `app/src/main/assets/licenses/`.

### Trademarks

"ifSite", "ifSite Consulting" and the ifSite logo are trademarks of ifSite Consulting and are not
covered by the license. If you publish a modified version, give it your own name, icon and
application id (`applicationId` in `app/build.gradle.kts`) and remove the ifSite branding
(`ui/Brand.kt`, `ui/brand/`), so it isn't mistaken for the official app.

EMI Tracker is a calculator and record-keeping tool, not financial advice. Check figures against your
lender's statements.
