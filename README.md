# 💰 VAULT — Personal Finance Tracker

<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" alt="Vault Logo" width="100"/>
</p>

<p align="center">
  <strong>Take control of your finances</strong><br/>
  A modern, feature-rich personal finance tracker built with Kotlin & Jetpack Compose
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-brightgreen?style=flat-square&logo=android"/>
  <img src="https://img.shields.io/badge/Language-Kotlin-blue?style=flat-square&logo=kotlin"/>
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-orange?style=flat-square"/>
  <img src="https://img.shields.io/badge/Database-Room-yellow?style=flat-square"/>
  <img src="https://img.shields.io/badge/License-MIT-red?style=flat-square"/>
</p>

---

## New to Vault?

Tap the profile icon on Home, then choose **Beginner’s guide**. Read offline, switch to text or save a PDF copy. The first example walks through recording a ₹250 lunch and checking the result in Ledger and Stats. Read the privacy policy offline during setup or under **Manage profile**.

[Illustrated guide](app/src/main/assets/Vault-Beginners-Guide.pdf) · [Text edition](app/src/main/assets/Vault-Beginners-Guide.md) · [Changelog](app/src/main/assets/Vault-Changelog.md)

## 📱 Screenshots

> Home • Ledger • Stats • Plan

<!-- Add your screenshots here -->
<!-- <img src="screenshots/home.png" width="200"/> -->

---

## ✨ Features

### 🏠 Home
- Net worth overview across all accounts
- Weekly / Monthly / Yearly spending chart
- Recent transactions with date grouping (Today / Yesterday / Date)
- Quick action buttons — Expense, Income, Transfer

### 💳 Accounts
- Multiple account support (Bank, Cash, Wallet, Credit Card)
- Card UI with account number display
- Per-account spending pie chart (tap card to view)
- Income vs Expense breakdown per account

### 🔍 Search
- Search transactions by name
- Filter chips — All, Income, Expense, This Week, This Month
- Advanced filter — by type, date range, amount range, category
- Date group separators in transaction list
- Export transactions as PDF (bank passbook style)
- Filtered summary — Income, Expense, Net Balance

### 💰 Budget
- Monthly budget per category
- Circular progress indicator
- Color coded — green under budget, red when exceeded
- Days remaining in month
- Budget exceeded badge turns red automatically

### 📅 Planning
Complete financial planning suite:

#### 🔔 Bills & Reminders
- Add recurring bills with due dates
- Color coded urgency — green, yellow, red, overdue
- Mark as paid with one tap
- Auto adds expense transaction on payment
- Notifications 3 days before and on due date

#### 🔄 Recurring Transactions
- Auto add salary, subscriptions, EMIs every month
- Supports daily, weekly, monthly, yearly frequency
- WorkManager powered — works even when app is closed
- Execution history per recurring item
- Manual execute option for testing

#### 🎯 Savings Goals
- Set target amount with deadline
- Visual progress bar
- Add money manually or deduct from account
- Confetti celebration when goal is achieved
- Share achievement option

#### 🤝 Debt Tracker
- Track money lent to friends and family
- Track money borrowed from others
- Repayment progress bar
- Partial payment support with payment history
- WhatsApp / SMS reminder with pre-filled message
- Settle up with optional auto transaction

#### 🏦 Loans
- Track home, car, personal, education loans
- EMI tracking and remaining balance
- Auto create bill reminder for EMI due dates
- Link transactions to specific loans

---

## 🛡️ Security

- **Biometric Authentication** — fingerprint or face unlock
- Fallback to device PIN / pattern / password (like Paytm / GPay)
- Optional toggle in settings — turn on or off anytime
- Balance visibility toggle — hide amounts with one tap

---

## ⚙️ Settings

- **Personalisation** — Dark mode toggle, accent color picker (6 colors)
- **Currency** — Change currency symbol
- **Biometric Lock** — Toggle fingerprint/face lock
- **Data & Backup** — Local backup, restore, export CSV, import CSV
- **Categories** — Add, edit, delete with icon picker
- **Profile** — Name, photo, quick stats

---

## 🎨 Design

- Pure black dark theme `#000000`
- Lime green accent color `#C6FF00`
- Minecraft-style VAULT logo
- Material Design 3 components
- Custom vector icon system (no emojis)
- Smooth animations throughout

---

## 🏗️ Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Kotlin |
| UI | Jetpack Compose |
| Architecture | MVVM |
| Database | Room |
| Async | Kotlin Coroutines + Flow |
| State | StateFlow + LiveData |
| Background | WorkManager |
| Auth | AndroidX Biometric |
| Navigation | Compose Navigation |
| Charts | Custom Canvas (Compose) |
| PDF Export | Android PdfDocument API |
| Preferences | SharedPreferences |

---

## 📂 Project Structure

```
com.suhasofficially.vault/
├── data/
│   ├── dao/          # Room DAOs
│   │   ├── AccountDao
│   │   ├── TransactionDao
│   │   ├── CategoryDao
│   │   ├── BudgetDao
│   │   ├── BillDao
│   │   ├── RecurringTransactionDao
│   │   ├── SavingsGoalDao
│   │   ├── DebtDao
│   │   └── LoanDao
│   ├── model/        # Room Entities
│   │   ├── Account
│   │   ├── Transaction
│   │   ├── Category
│   │   ├── Budget
│   │   ├── Bill
│   │   ├── RecurringTransaction
│   │   ├── SavingsGoal
│   │   ├── Debt
│   │   └── Loan
│   └── AppDatabase
├── ui/
│   ├── screens/      # All Compose screens
│   ├── theme/        # Colors, Typography
│   └── components/   # Reusable composables
├── viewmodel/
│   └── MainViewModel
└── utils/
    ├── CurrencyUtils
    ├── IconMapper
    └── BiometricHelper
```

---

## 🚀 Getting Started

### Prerequisites

- Android Studio with Android SDK 35.
- Use the Gradle wrapper and plugin versions in this repository.

### Installation

1. **Clone the repository**
```bash
git clone https://github.com/suhasofficially/vault.git
cd vault
```

2. **Open in Android Studio**
```
File → Open → Select the vault folder
```

3. **Build and Run**
```
Click Run ▶ or press Shift + F10
```

### Minimum requirements

Android 13 (API 33) or higher.

### Preparing a release

Set `versionName` and `versionCode` in [the app build file](app/build.gradle.kts). Use major.minor.patch for the version name. Increment the build code for each new distribution and check that it exceeds all previously distributed codes. Both profile screens read these values from the generated BuildConfig.

Add a dated section to the top of the changelog using the same version and build. The app displays these Markdown files offline. Keep a blank line between paragraphs and start each section with `## `. For the guide, keep one section per PDF page in the same order. Update the privacy policy when data handling changes.

Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` and use `./gradlew :app:connectedDebugAndroidTest` with a connected device for the PDF and receipt checks.

---

## 🗺️ Roadmap

- [x] Google Drive backup
- [x] CSV import / export
- [ ] Pro membership with billing
- [x] Receipt photo attachments
- [ ] Multi-currency support
- [x] Widget for home screen
- [x] Reports & analytics screen
- [ ] Dark / Light theme toggle
- [ ] Google Play Store release

---

## 🤝 Contributing

Contributions are welcome!

1. Fork the project
2. Create your feature branch
   `git checkout -b feature/AmazingFeature`
3. Commit your changes
   `git commit -m 'Add AmazingFeature'`
4. Push to the branch
   `git push origin feature/AmazingFeature`
5. Open a Pull Request

---

## 📄 License

```
MIT License

Copyright (c) 2026 Suhas Kuthnikar

Permission is hereby granted, free of charge,
to any person obtaining a copy of this software
to deal in the Software without restriction.
```

---

## 👨‍💻 Developer

**Suhas Kuthnikar**

Designed and Developed with ❤️ in India 🇮🇳

---

## ⭐ Support

If you find this project useful please consider:
- Giving it a ⭐ on GitHub
- Sharing it with friends
- Reporting bugs via Issues

---

<p align="center">
  Made with ❤️ using Kotlin & Jetpack Compose
</p>
