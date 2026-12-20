<p align="center">
  <img src="docs/assets/app-icon.png" width="96" alt="PalmNote app icon">
</p>

<h1 align="center">PalmNote</h1>

<p align="center">
  <b>A local-first life tracking app: expense tracking · item management · life planning · password vault</b>
</p>

<p align="center">
  <a href="README.md">中文</a> ·
  <a href="https://github.com/PickGear/PalmNote/releases/latest">Download</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="docs/privacy/privacy-en.md">Privacy Policy</a> ·
  <a href="CONTRIBUTING.md">Contributing</a>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-blue.svg" alt="License: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.2.21-purple.svg" alt="Kotlin 2.2.21">
  <img src="https://img.shields.io/badge/minSdk-26-brightgreen.svg" alt="minSdk 26">
  <img src="https://img.shields.io/badge/targetSdk-34-orange.svg" alt="targetSdk 34">
  <a href="https://github.com/PickGear/PalmNote/releases"><img src="https://img.shields.io/github/v/release/PickGear/PalmNote" alt="GitHub Release"></a>
  <a href="https://github.com/PickGear/PalmNote/actions/workflows/ci.yml"><img src="https://github.com/PickGear/PalmNote/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
</p>

> **⚠️ Disclaimer:** PalmNote is under active development. You may encounter bugs or incomplete features. Feedback and contributions are welcome! In 1.5.0, the Life page features and home-screen widgets are not finished yet and cannot be used normally; please wait for a future update.

PalmNote requires no registration — your data is stored locally; network access is used only for exchange-rate updates and GitHub version checks/downloads, both controllable in Settings.

## Screenshots

<table>
  <tr>
    <td align="center"><b>Dashboard</b></td>
    <td align="center"><b>Items</b></td>
    <td align="center"><b>Add Item</b></td>
  </tr>
  <tr>
    <td><img src="screenshots/en/dashboard.jpg" width="240"></td>
    <td><img src="screenshots/en/items.jpg" width="240"></td>
    <td><img src="screenshots/en/add_item.jpg" width="240"></td>
  </tr>
  <tr>
    <td align="center"><b>Bills</b></td>
    <td align="center"><b>Add Entry</b></td>
    <td align="center"><b>Life</b></td>
  </tr>
  <tr>
    <td><img src="screenshots/en/bills.jpg" width="240"></td>
    <td><img src="screenshots/en/add_entry.jpg" width="240"></td>
    <td><img src="screenshots/en/life.jpg" width="240"></td>
  </tr>
</table>

## Download

[![GitHub Release](https://img.shields.io/github/v/release/PickGear/PalmNote?label=Latest)](https://github.com/PickGear/PalmNote/releases/latest)

Grab the latest APK (currently **v1.5.0**) from [Releases](https://github.com/PickGear/PalmNote/releases), or [build it yourself](#build).

**v1.5.0 highlights**
- Multi-currency accounting with exchange rates, recurring transfers, credit-card billing cycles, in-app update checks and demo mode
- Redesigned Life, Items, Accounts and home-screen widgets
- Screenshot OCR removed, shrinking the APK from ~71 MB to ~15 MB

**Note**: the Life page features and home-screen widgets are not finished yet and cannot be used normally; please wait for a future update. See the [changelog](CHANGELOG.md) and [release notes](docs/release-notes/v1.5.0.md).

## Features

### 🏠 Dashboard
- Net worth and monthly income/expense overview; the net worth card has an amount privacy toggle (hides amounts, income/expenses and trend)
- Budget reminders (long-term budget templates), goal progress, birthday / anniversary countdowns
- Drag-and-drop card reordering, show/hide customization and card content switching
- First-run onboarding (feature tour)

### 📦 Item Management
- Item logging, categorization, status tracking (owned/idle/sold/lost/retired)
- Usage records, daily average cost and per-use cost
- Maintenance-cycle reminders (due date derived from replacement date and interval, reminded once per cycle)
- Redesigned add/edit page: image matrix, six acquiring-method groups plus custom, category color linkage, warranty accurate to the day
- Asset disposal with a custom date; redesigned retire / lost / sold dialogs
- Multiple grid/list card styles and a card style preview page
- Warranty/insurance reminders, linked bills and image attachments

### 💰 Expense Tracking
- Multi-ledger and multi-account (wallet) management; account grouping, stacked/tiled card views, custom card backgrounds, brand and bank vector icons
- Full-screen account detail: monthly income/expense card, 6-month trend and all account bills; credit cards with limit / statement date / due date / available credit and repayment countdown
- Multi-currency and exchange-rate loop: base currency, rate-anchor history, currency & exchange-rate settings page, manual entry / import / online refresh; bills, transfers, reports, budgets and assets share one base-currency basis
- Recurring transfers: rule management, auto-generated transfer bills that adjust both sides, failure reasons recorded when the balance is insufficient or an account is missing
- Redesigned "new entry" page: combined amount/account card, calculator, expense/income/transfer switch, custom transfer fee and cross-currency transfers
- Budgets upgraded to long-term templates: period (week/month/year) × scope (all/category/ledger)
- Income/expense categories, monthly/yearly reports
- Reimbursement management: mark expenses as reimbursable, partial reimbursement, offsetting income entries and undo; "net expense" on the statistics page
- Daily bill receipt (detail flow and category summary styles, save to gallery or share)
- Recycle bin: when deleting wallets/ledgers/categories, bills and items move to the recycle bin for later recovery
- Calendar view and advanced filtering
- CSV/XLSX import (including encrypted Alipay ZIP; screenshot OCR removed in 1.5.0) and bill flow export (CSV, 13 columns, selectable date range, UTF-8 with BOM)
- Redesigned import page ("sorting desk") surfacing items that need review, with one-tap undo
- Demo mode (sandbox): sample data is isolated from your own records; turning demo mode off clears samples and moves your own records back to the real books
- Home screen widgets

### 🌿 Life Module (⚠️ not finished; not usable yet)
- **Plans**: Savings goals, shopping lists, to-dos, travel plans, reading lists, study plans, item maintenance
- **Time**: Countdowns, day counters, birthdays, anniversaries
- **Records**: Habit tracking (heatmap), mood journal (calendar + trend chart), diary, subscription tracking, focus timer, body records
- **Shared capabilities**: Custom templates, goal management, eight common field-library presets, multi-image album fields, cross-module linking, achievement badges
- **Redesigned Life home**: date row, week strip, category entries, today overview, dedicated overdue card, today's schedule, life events and recent records on one screen; month calendar and date picker open as bottom sheets
- **Birthday v2**: pink theme, relationship (custom allowed), per-record reminder lead time, gift list, lunar birthday, avatar and birthday album; detail-page gifts can be checked, added/deleted and reordered with multiple photos
- **Anniversaries**: individually disable reminders; relationship, lead time (0–30 days) and lunar repeat fields
- **Map pins**: travel and other templates support offline background pins added, dragged and named on the image, shown in details
- Statistics "Field stats" aggregates totals, averages and record counts for numeric fields per template
- Deleted records move to the recycle bin and can be restored anytime

### 🎨 Theme & Appearance
- Multiple theme color packs + custom colors
- 6 gradient wallpapers, plus custom image wallpapers (adjustable blur/opacity)
- Four app-icon choices (including teal-and-white)
- Custom icon upload and card backgrounds for ledgers/categories/accounts; unified image-crop page (rotation, aspect, state restore)
- Home-screen widget redesign (⚠️ not finished; not usable yet): ten widget families across four sizes, gallery-style add page, per-instance background and opacity, color overrides, unified rounded cards with dark-mode support

### 🔑 Password Vault
- Fully offline password manager: title / username / password / URL / notes / category
- Password generator (configurable length & charset, entropy strength)
- Search, category filter, masked password view, one-tap copy
- Independent master password or **no-lock mode** (skip PIN), field-level AES-256-GCM encryption
- **Biometric unlock** (fingerprint/face, Keystore key wrapping)
- Configurable auto-lock rules (immediate / follow system lock screen / timeout)

### 🔒 Security
- App lock (PIN + biometric, PBKDF2 hashing), configurable auto-lock rules
- Full-database encryption with SQLCipher (AES-256)
- Vault field-level AES-GCM encryption + key wrapping
- AES-GCM encrypted backups; backups include a self-contained portable key for direct restore on a new device or after reinstall
- Local storage, works offline; network access only for exchange-rate updates and GitHub version checks/downloads, both controllable in Settings
- In-app update check: stable-release check, semantic version comparison, auto-check interval (off by default), SHA-256 verification after download and hand-off to the system installer

## Tech Stack

| Layer | Solution |
|-------|----------|
| Language | Kotlin 2.2.21 |
| UI | Jetpack Compose + Material 3 |
| Database | Room 2.7.2 |
| Preferences | DataStore |
| Images | Coil 3 |
| Navigation | Navigation Compose |
| Charts | Custom Canvas drawing |
| DI | Hilt |
| Backup Encryption | AES-GCM + PBKDF2 |
| Database Encryption | SQLCipher |
| Background Tasks | WorkManager |
| Serialization | Kotlinx Serialization |
| Chinese Lunar Calendar | Lunar |
| Biometric | AndroidX Biometric |
| Build | Gradle (AGP 8.13) + Kotlin DSL |

## Architecture

Two-module layout (`:core` + `:app`):

```
core/                      # Core library module (namespace: com.palmnote)
├── src/main/java/com/palmnote/
│   ├── data/              # Data layer
│   │   ├── datastore/     # DataStore preferences
│   │   ├── db/            # Room DAO/Entity/migrations/schema
│   │   ├── event/         # Event bus
│   │   ├── lock/          # App lock encryption
│   ├── domain/            # Domain layer
│   │   ├── model/         # Domain models
│   │   ├── repository/    # Repository interfaces
│   │   ├── service/       # Business services (TriggerEngine, etc.)
│   │   └── util/          # Utilities (DateUtils/CurrencyUtils)
│   ├── di/                # Hilt injection (@Qualifier, etc.)
│   └── ui/                # Shared UI: components/theme/lock/notification/widget
├── src/main/res/          # Core resources (strings/theme)
└── schemas/               # AppDatabase Room schema (v1-v21)

app/                       # Application module (namespace: com.palmnote.app)
├── src/main/java/com/palmnote/
│   ├── data/              # Backup/import-export/repository impls/worker
│   ├── feature/           # Password vault (field-level encryption) + usecases
│   ├── ui/                # Business UI: asset/bills/dashboard/life/settings/search/navigation/backup
│   └── PalmNoteApp.kt     # Application class
├── src/main/res/          # App resources (incl. string keys shared with core)
└── schemas/               # VaultDatabase Room schema (v1-v4)
```

> core has no dependency on app; app depends on core (`implementation(project(":core"))`).
> AppDatabase schema is exported to `core/schemas`; migration tests read it via assets.

## Build

```bash
# Clone the repository
git clone https://github.com/PickGear/PalmNote.git

# Open in Android Studio or build from command line
./gradlew assembleDebug
```

**Requirements:**
- Android Studio (AGP 8.13 support)
- JDK 17
- compileSdk 36 / targetSdk 34 (self-hosted/sideload; bump when publishing)

## Design Spec

- Global design system (colors, typography, spacing, components, animations): [docs/design-spec.md](docs/design-spec.md)

## Privacy

**Local-first, no data collection, no upload.** No account, no telemetry, no advertising or analytics SDKs; all bill, item and note data stays on your device. The network is used only for exchange-rate updates and GitHub version checks/downloads, both controllable in Settings (off or manual import).

See the [Privacy Policy](docs/privacy/privacy-en.md) for the full details (data structures,
encryption, deletion and export).

## Permissions

PalmNote follows the principle of least privilege. The complete list:

| Permission | Purpose |
| --- | --- |
| Internet | Exchange-rate updates and GitHub version checks/downloads only; no local data is uploaded; auto-check/auto-update can be turned off in Settings |
| Install unknown apps (Android 8+) | In-app downloading of the new APK and handing it to the system installer for an overwrite update (system confirmation still required) |
| Notifications (Android 13+) | Life-planning reminders only; asked once on first entry to the main screen, declining affects nothing else |
| Calendar read/write | Requested only when you enable Calendar Sync, for writing to-dos/anniversaries into the system calendar |
| Exact alarms | Reminder punctuality only; the system settings page opens when needed |
| Run at startup | Restores scheduled reminders after a reboot; collects no data |

Import/export of bills, backups and crash logs all go through the system file picker (SAF) — **no storage permission needed**; the app does not request camera permission.

## Known Limitations

PalmNote keeps all data on your device and has no cloud account or sync service. The limitations below follow from this design; please read them before use:

- **Life page and widgets are not finished yet**: in v1.5.0 the Life page features and home-screen widgets are still under development and cannot be used normally yet; please wait for a future update.
- **This device is the only copy**: records cannot be recovered after uninstalling or clearing data — there is no cloud.
- **Backups are up to you**: automatic backup is built in (off by default; enable it in Settings → Data & Backup) alongside manual backup. The backup location is configurable (e.g. a cloud-sync folder). Please confirm backup status regularly.
- **The master password cannot be recovered**: it protects both the vault and encrypted backups; if forgotten, no one can restore them.
- **In-app updates are optional**: check stable releases manually under Settings → Check for updates (auto-check is off by default); in-app downloads verify SHA-256 and install via the system installer. You can also download from [Releases](https://github.com/PickGear/PalmNote/releases) and install over the old version.
- **Parse, don't guess**: bill files with missing fields or unmatched categories are marked for review on the import page instead of being silently filled with guesses.
- **No screenshot OCR**: screenshot bill recognition and OCR native libraries were removed in 1.5.0; bill import keeps CSV / XLSX / encrypted Alipay ZIP file import.
- **Still being polished**: 1.5.0 completes the main feature loop, but the project remains under active development; some scenarios may not be fully polished, and feedback via Issues is welcome.

## Contributing

- Report bugs or request features → [Issues](https://github.com/PickGear/PalmNote/issues)
- Submit code → [Pull Requests](https://github.com/PickGear/PalmNote/pulls)
- Contribution guidelines → [CONTRIBUTING.md](CONTRIBUTING.md)
- Security vulnerability reporting → [SECURITY.md](SECURITY.md)
- Community code of conduct → [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)

## License

This project is licensed under the [GPL-3.0](LICENSE) license. Copyright and license notices for third-party components and dependencies can be found in [NOTICE](NOTICE).

## Disclaimer

PalmNote is not affiliated with, endorsed by, or associated with WeChat, Alipay, any bank, or any other third-party payment or financial service provider. Importing third-party bill files (CSV/XLSX/encrypted ZIP) is provided solely for local format compatibility with the user's own data; third-party brand names and marks appearing in the UI and account icons are used for identification and descriptive purposes only, and the relevant trademarks belong to their respective owners. Bill parsing is performed entirely on-device — no network access, no data upload.

The software is provided "as is", without warranty of any kind; the developer is not liable for any data loss or damages arising from its use. The complete warranty and liability terms are in the [GPL-3.0 LICENSE](LICENSE).

## Contact

- GitHub Issues: https://github.com/PickGear/PalmNote/issues
