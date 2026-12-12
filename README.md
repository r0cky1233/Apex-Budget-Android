# Apex Budget

Apex Budget is an Android personal budgeting and expense-tracking application built with Kotlin, XML views, Android Navigation, and a local Room database[cite: 6, 8].

## Features

- **Authentication & Navigation:** Includes a dedicated login screen (`LoginActivity`) and bottom navigation across core app sections (`MainActivity` and `nav_graph.xml`)[cite: 8].
- **Budget Dashboard:** Displays remaining balance, monthly income, total spent, percentage of budget used, burn-rate forecasting, and category goal progress (`DashboardFragment`, `CategoryProgressAdapter`)[cite: 6, 8].
- **Transaction Entry:** Supports logging new income/expense entries (`AddTransactionFragment`)[cite: 8].
- **Transaction History & Receipt Viewer:** Lists recorded transactions (`HistoryFragment`, `TransactionAdapter`) and provides an in-app receipt viewer (`ReceiptViewerFragment`)[cite: 8].
- **Reports & Settings:** Summarizes spending insights (`ReportsFragment`) and manages app/budget settings (`SettingsFragment`)[cite: 8].
- **Automated CI Build:** Includes a GitHub Actions workflow (`.github/workflows/build.yml`) configured for automated Android builds[cite: 8].

## Architecture & Project Structure

The app follows an MVVM-style split with UI fragments/adapters, a centralized `BudgetViewModel`, and Room persistence (`AppDatabase`, `UserDao`, `TransactionDao`)[cite: 8]:

```text
├── .github/workflows/
│   └── build.yml                        # GitHub Actions CI build configuration
├── app/
│   ├── build.gradle                     # App module dependencies and build config
│   ├── google-services.json             # Google / Firebase configuration file
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/apexbudget/
│       │   ├── LoginActivity.kt
│       │   ├── MainActivity.kt
│       │   ├── data/                    # Room database, entities, DAOs, and query models
│       │   ├── ui/                      # Dashboard, Add Transaction, History, Reports, Settings
│       │   └── viewmodel/               # BudgetViewModel
│       └── res/                         # Layouts, navigation graph, drawables, menus, themes
├── build.gradle                         # Root Gradle configuration
└── settings.gradle                      # Gradle module settings
```[cite: 8]

## Prerequisites

- **Android Studio** (with Android SDK installed) or **JDK + Gradle**
- **Git** (optional)[cite: 8]

## How to Run

1. Clone or extract the repository and open the root folder in **Android Studio**[cite: 8].
2. Let Gradle sync dependencies and index the project[cite: 8].
3. Select an Android emulator or physical device and click **Run**[cite: 8].

Alternatively, build a debug APK from the command line in the repository root:

```bash
./gradlew assembleDebug        # macOS / Linux
gradlew.bat assembleDebug      # Windows
```[cite: 8]
