# Money Manager

A personal money manager for Android that runs fully offline. All your data stays on your phone.

## Features

- **Calendar home screen.** Opens on a monthly calendar that marks every EMI, rent, deposit and bill date:
  - red: overdue
  - orange: due soon
  - blue: deposit or savings due
  - green: paid
  - grey dot: you spent money that day

  Tap a date to see what's due and what you spent, and mark payments as paid.
- **Big + button** in the middle of the bottom bar to add an expense. The form asks for:
  - how much
  - what you spent it on (the purpose)
  - a category from a drop-down list: Food & Dining, Groceries, Fuel, Transport, Shopping, Bills, Rent, Health and more
  - which account it was paid from, and the date
- **Three accounts**, which you can rename (e.g. Salary account, Savings, Cash). Each shows a live balance. Income can be **split automatically** across the three accounts by percentages you choose (50/30/20 by default), and you can transfer money between accounts.
- **EMIs, rent and fixed deposits.** Name each one (e.g. "SBI Home Loan"), and set:
  - its type, lender, monthly amount and debit day
  - the account it's debited from
  - its tenure, and how many installments you've already paid

  Loans show progress and the amount left to repay. Deposits show how much you've saved.
- **Payment reminders.** A notification arrives a few days before each debit (1–10 days, your choice), and the home screen shows an alert box for overdue and upcoming payments.
- **Reports.**
  - income vs spending for the month
  - spending by category as a donut chart
  - a 6-month bar chart
  - daily average, savings rate and biggest expense
- **Monthly budget** with a progress bar that turns orange near the limit and red when you go over.
- **History.** Every transaction grouped by day, with search and filters (expense / income / transfer / all time). Tap any entry to edit or delete it.
- **Your data.** Export to CSV (opens in Excel or Google Sheets), back up to a JSON file, restore from a backup, or delete everything.
- Light and dark mode. Indian number formatting (₹1,00,000); the currency symbol can be changed.

## Install on your phone

1. Open this repository's **Releases** page on your phone (`github.com/<you>/money-manager/releases/latest`).
2. Download `MoneyManager-v1.0.X.apk`.
3. Open it and tap **Install**. If Android asks, allow your browser or Files app to "install unknown apps".
4. On first launch, allow notifications so payment reminders can reach you.

New versions install over the old one and keep your data.

## How the APK gets built

`.github/workflows/build-apk.yml` runs on every push to `main`. It builds the app on GitHub's servers, attaches the APK to a new Release and also saves it as a workflow artifact. The build log is pushed to the `ci-logs` branch.

## Build it yourself

- **Android Studio:** File → Open → this folder, wait for Gradle sync, then Run ▶ with your phone connected (USB debugging on).
- **Command line** (JDK 17 + Android SDK): `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`

## Project layout

```
app/src/main/java/com/fazilsiyad/moneymanager/
├── MainActivity.kt          app entry point
├── data/
│   ├── Models.kt            Account, Txn, FixedPayment, Settings, AppData (+ balance/due-date logic)
│   ├── Categories.kt        expense & income categories with emojis
│   ├── JsonCodec.kt         JSON save format (also used for backups)
│   └── Repository.kt        all reads/writes; saves to money_data.json in app storage
├── notify/Reminders.kt      notification channel + WorkManager background check
├── ui/
│   ├── App.kt               scaffold, bottom bar with centre + button, navigation
│   ├── HomeScreen.kt        calendar, alerts, day details, month summary, accounts
│   ├── TxnEditor.kt         add/edit expense, income, transfer
│   ├── FixedScreen.kt       EMIs/rent/FD list + editor
│   ├── HistoryScreen.kt     searchable transaction list
│   ├── StatsScreen.kt       charts and reports
│   ├── SettingsScreen.kt    accounts, split %, budget, reminders, backup
│   ├── Components.kt        shared widgets (drop-downs, date field, rows)
│   └── Theme.kt             colours
└── util/Fmt.kt              money/date formatting
```

Tech: Kotlin 2.0, Jetpack Compose (Material 3), WorkManager. minSdk 26 (Android 8.0+), targetSdk 35.

## Ideas for future versions

- Move storage to Room (SQLite) once data grows large
- Read bank SMS to log debits automatically
- Per-category budgets and savings goals
- Home-screen widget showing the next due payment
- Google Drive auto-backup, fingerprint lock
- Loan calculator (interest/principal split per EMI)

## Note on signing

`app/keystore/money-manager.jks` (password `moneymanager`) is a shared development key. It is committed on purpose so every build can be installed as an update over the previous one. Anyone with this repository can sign an app with it. Before publishing to the Play Store, generate your own private key, keep it out of the repository (e.g. in GitHub Secrets), and point `signingConfigs` at it.
