# 🏠 Ghar Ledger

A simple, private household expense and debt ledger for two people, in Pakistani Rupees.

- Your wife records household expenses. You record the payments you give her.
- The app always shows the **outstanding balance**: expenses minus payments. A negative balance is shown as an advance.
- You can share a WhatsApp summary in one tap.
- **It works fully offline, on one phone, with no setup.**
- **Two-phone sync is optional.** Turn it on later through Firebase's free plan, and both phones then share one ledger.

---

## Part 1: Get the APK (no coding, no Android Studio)

### 1. Create the repository
1. Sign in at <https://github.com>.
2. Click **+** (top right) → **New repository**.
3. Name it `ghar-ledger`. Choose **Private** (recommended). Do **not** add a README.
4. Click **Create repository**.

### 2. Upload the source
1. Unzip `GharLedger.zip` on your computer. You get a folder named `GharLedger`.
2. On the new repository page, click **uploading an existing file**.
3. Open the `GharLedger` folder. Select **everything inside it** (Ctrl+A), including the `.github` folder and `gradlew`, then drag it into the browser.
   - If Windows hides the `.github` folder, turn on *View → Show → Hidden items* in File Explorer.
4. Wait until every file has uploaded. Then click **Commit changes**.

> Check that `.github/workflows/android-build.yml` and `gradle/wrapper/gradle-wrapper.jar` appear in the repository. Without them, the build cannot run.

### 3. Run the build
1. Open the **Actions** tab. If GitHub asks, click **I understand my workflows, go ahead and enable them**.
2. The **Android Build** workflow starts by itself after every upload to `main`.
3. To start it by hand: **Actions → Android Build → Run workflow → Run workflow**.
4. Wait about 6 to 10 minutes for the first build. Later builds are faster because of caching.

### 4. Download and install the APK
1. Open the finished run (green ✅).
2. Scroll down to **Artifacts** and download **GharLedger-debug-apk**. It is a `.zip` file.
3. Unzip it to get `GharLedger-debug-N.apk`. Send that file to both phones, for example on WhatsApp or through Google Drive.
4. On each phone, tap the APK. If asked, allow **Install unknown apps** for that app, then tap **Install**.

New builds install as **updates** over the old app, so your data is kept. The project ships with a fixed debug signing key for this reason.

### If the build fails ❌
Open the failed run and read the **Summary**. It explains which step failed. Click the red step and scroll to the first line with `error`. Copy that part and ask for help.

---

## Part 2: Turn on two-phone sync (optional, free)

Follow **[docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md)**. It takes about 10 minutes in a web browser.

You can bring Firebase into the app in either of two ways:
- **In the app (simplest):** Settings → Cloud sync → *Choose google-services.json*.
- **Built into the APK:** add a GitHub secret named `GOOGLE_SERVICES_JSON`. The setup guide shows how.

Without Firebase, nothing changes. The app keeps working on its own.

---

## Features

| Area | What it does |
|---|---|
| Dashboard | Outstanding balance, this month's expenses and payments, quick add, recent entries, WhatsApp summary |
| Entries | Add, edit and delete entries (with confirmation). Optional note and shop name. Date picker. |
| Categories | 8 built-in categories with icons. You can add your own, and existing categories never need to change. |
| History | Search, filter by month and by category, entries grouped by day |
| Reports | This month, last month or a custom range. Totals by category and the balance carried in from before. |
| WhatsApp | A formatted summary opened in the Android share sheet. You choose WhatsApp and press Send yourself. |
| Foodpanda | Pick a screenshot. On-device OCR reads it. You check and correct the details, confirm, then save. |
| Backup | JSON backup and restore with no duplicates. CSV export for Excel. |
| Sync (optional) | Email login for each person, invitation codes, offline queue, conflict handling |
| Design | Material 3, light and dark mode, rounded cards, clear empty, loading and error states |

## How the accounting works

```
Outstanding balance = Total household expenses − Total "Payments Received from You"
```

- Amounts are stored as whole **paisa** (`Long`). The app never uses floating-point maths for money.
- The balance is **always recalculated from the entries**. No stored balance can drift out of step.
- Deleted entries are kept as hidden "tombstones". This lets the deletion reach the other phone, and the entry never counts.

## Technology

Kotlin 2.0 · Jetpack Compose · Material 3 · Room · Firebase Auth and Firestore (optional) · ML Kit on-device text recognition · kotlinx.serialization · GitHub Actions

```
app/src/main/java/com/gharledger/app/
├── data/        Room entities, DAOs, repository, settings
├── domain/      Accounting engine, money, summary text, CSV, backup, conflict rules
├── receipt/     OCR wrapper + pluggable receipt parsers (Foodpanda first)
├── sync/        Optional Firebase sync (no-op when not configured)
└── ui/          Compose screens, theme, components
firestore.rules  Security rules to publish in Firebase
docs/            Firebase setup, release signing, testing report
```

### Adding another receipt type later
Implement `ReceiptParser` (see `receipt/ReceiptParser.kt`) and add it to `ReceiptParsers.all`. The review screen stays the same.

## Privacy

- With sync off, nothing leaves the phone.
- Receipt screenshots are read on the phone and never uploaded or saved.
- With sync on, only entries go to **your own** Firebase project. The security rules allow access only to members of the household.
- The project contains no passwords, admin keys or service-account files.

## More guides
- [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md): one-time cloud sync setup
- [docs/RELEASE_SIGNING.md](docs/RELEASE_SIGNING.md): making a properly signed release APK later
- [docs/TESTING_REPORT.md](docs/TESTING_REPORT.md): what was tested and what was not
