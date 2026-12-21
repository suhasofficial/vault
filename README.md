<p align="center">
  <img src="docs/images/vault-banner.png" width="100%" alt="Vault, personal finance for Android. A black wallet holds a lime card and a receipt.">
</p>

<p align="center">
  <a href="https://github.com/suhasofficial/vault/releases"><strong>Android releases</strong></a> ·
  <a href="app/src/main/assets/Vault-Beginners-Guide.md">Beginner’s guide</a> ·
  <a href="app/src/main/assets/Vault-Beginners-Guide.pdf">PDF guide</a> ·
  <a href="app/src/main/assets/Vault-Changelog.md">Changelog</a> ·
  <a href="#build-from-source">Build from source</a>
</p>

# Vault for Android

**How much have I spent on food this month?** Log a purchase, find it on the calendar and see how much of your food budget is left. Vault keeps your accounts, bills and savings goals together on your phone. You can start with a single cash wallet, without signing up or linking a bank.

**Android 13+** · **Kotlin** · **Jetpack Compose** · **Room** · **Version 1.5.0 (build 8)**

## A month in Vault

Select any screenshot to see it at full size (1080 × 2400). The accounts and transactions are fictional.

### Check your balance and find a purchase

**Home** shows your net worth across wallets. In **Ledger**, tap a date to see what you bought that day.

<p align="center">
  <a href="docs/images/home.png"><img src="docs/images/home.png" width="48%" alt="Home shows net worth across three wallets and shortcuts to enter an expense, income or transfer."></a>
  &nbsp;
  <a href="docs/images/ledger.png"><img src="docs/images/ledger.png" width="48%" alt="The Ledger calendar shows the date and price of a coffee and toast purchase."></a>
</p>

### See where your money goes

Switch between week, month and year in **Stats**. Open **Budget** to see what’s left in each category.

<p align="center">
  <a href="docs/images/stats.png"><img src="docs/images/stats.png" width="48%" alt="Stats plots monthly spending by week and compares money in and out."></a>
  &nbsp;
  <a href="docs/images/budget.png"><img src="docs/images/budget.png" width="48%" alt="A monthly budget with separate limits for food, travel, shopping and bills."></a>
</p>

### Plan for bills and savings

In **Plan**, review the next bill and see how close you are to a savings target.

<p align="center">
  <a href="docs/images/bills.png"><img src="docs/images/bills.png" width="48%" alt="Electricity and home internet bills with due dates and payment controls."></a>
  &nbsp;
  <a href="docs/images/goals.png"><img src="docs/images/goals.png" width="48%" alt="Progress towards a trip to Goa and a new laptop."></a>
</p>

## Try it in five minutes

1. Open **Ledger → Wallets → Add wallet**. Enter the balance you already have. For this example, start with ₹5,000.
2. On **Home**, tap **Expense**. Enter *Coffee and toast*, ₹180, your wallet and the **Food** category. Tap **Add transaction** and confirm.
3. Open today’s date in **Ledger**. Your wallet now holds ₹4,820. In **Stats**, choose **Month → Expense** to see where the ₹180 went.
4. Set a ₹4,000 food budget. With just that one purchase, you have ₹3,820 left for food. The budget and wallet balance answer different questions.

When you withdraw cash, use **Transfer** between your bank and cash wallets. Your total stays the same until you spend the cash.

## Everyday tools

| What you want to do | Where to start |
| --- | --- |
| Save a payment receipt | Share text, an image or a PDF to Vault. Review the draft and choose the wallet and category before saving. The reader uses the first page of a PDF. |
| Enter a familiar purchase | Use the bookmark in Add Transaction to save a template. Pin the ones you use often. |
| Remember rent or a utility bill | Open **Plan → Bills & reminders**. Mark the bill paid after you pay it. |
| Log a monthly subscription | Choose **Recurring transactions** and set the cycle. Pause it when needed. Avoid recording the same payment again as a bill. |
| Keep track of money owed | Use **Debt tracker** for money borrowed or lent and **Loans** for instalments. |
| Personalise Vault | Choose a theme and accent colour, change category icons and set reminder preferences in **Manage profile**. |
| Review a card | Check the balance, statement and payment dates against your issuer’s records. |
| Start from the home screen | Add the quick transaction or streak widget. Mark a no-spend day from Home or the daily reminder. |

Vault records the activity you enter. It cannot make a payment or transfer money at your bank.

## New in 1.5.0 · Archive a wallet

Changed banks? Go to **Manage profile → Manage accounts → Archive**. You can still search old entries, and any remaining balance counts towards net worth. Review linked activity and confirm which schedules must pause. After restoring a wallet, resume those schedules separately in **Plan**.

Permanent deletion requires a zero balance, no remaining links and a recovery backup that Vault verifies before final confirmation.

## Privacy and backups

- Your ledger lives in app storage on your device. App Lock uses Android authentication. The eye on Home hides balances. Check what your widgets and lock-screen notifications show separately.
- Receipt recognition runs on the device. Google ML Kit can send diagnostic and usage information to Google. Open **Manage profile → Privacy policy** for details.
- In **Backup & Restore**, save a `.vault` file to a private folder or Google Drive. You can schedule backups. Vault adds no separate encryption to its database or backup files. Keep copies private and back up current records before restoring.
- CSV import adds transaction history without changing wallet balances. Use a full backup to move your data to another phone.

## Build from source

Open the project in Android Studio with Android SDK 35 installed. The app runs on Android 13 (API 33) and later. The build configuration is in [app/build.gradle.kts](app/build.gradle.kts) and the [version catalogue](gradle/libs.versions.toml).

```sh
git clone https://github.com/suhasofficial/vault.git
cd vault
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows, use `gradlew.bat`. The debug APK is written to `app/build/outputs/apk/debug/`. With a connected test device or emulator, run `./gradlew :app:connectedDebugAndroidTest` for instrumented checks.

<details>
<summary><strong>Code map and release checklist</strong></summary>

- [Compose screens](app/src/main/kotlin/com/suhasofficially/vault/ui) and [view models](app/src/main/kotlin/com/suhasofficially/vault/viewmodel) handle the interface and screen state.
- [Data layer](app/src/main/kotlin/com/suhasofficially/vault/data) contains Room models, database migrations and ledger writes. Keep [schema snapshots](app/schemas) in sync with migrations.
- [Receipt handling](app/src/main/kotlin/com/suhasofficially/vault/receipt), [background workers](app/src/main/kotlin/com/suhasofficially/vault/worker) and [widgets](app/src/main/kotlin/com/suhasofficially/vault/widget) cover the main Android integrations.
- Before publishing, update `versionName` and raise `versionCode` above all distributed builds. Add a dated changelog entry. Keep the Markdown guide and PDF sections in the same order, and update the in-app privacy policy if data handling changes.
- Run the tests and try an upgrade from the previous signed build with sample data. Keep your signing keys and financial records out of Git.

</details>

## Roadmap

Planned work includes Google Play distribution, multi-currency support and optional Pro membership.

## Contributing

[Report a bug](https://github.com/suhasofficial/vault/issues) with the Vault version, Android version, steps to reproduce and expected behaviour. Use fictional amounts and remove personal details from screenshots. For a change, open a pull request with a focused test or a before-and-after screenshot.

Created by **[Suhas Kuthnikar](https://github.com/suhasofficial)** in India.

## License

```
MIT License

Copyright (c) 2026 Suhas Kuthnikar

Permission is hereby granted, free of charge,
to any person obtaining a copy of this software
to deal in the Software without restriction.
```
