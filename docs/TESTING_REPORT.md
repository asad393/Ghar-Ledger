# Testing report: Ghar Ledger 1.0

Date: 19 December 2026

This report separates what **was actually checked** from what is **still to be verified**. No test result in it was made up.

## Build environment limitation (please read)
The environment where this project was written has **no Android SDK** and **cannot reach Google's Maven or Gradle download servers**. So it could **not** compile the APK or run the Gradle unit tests there.

**Your first GitHub Actions run is the first real compile and the first real run of the unit tests.** If it fails, the failed step and the first `error:` line are enough to fix it quickly.

## Checks that were actually run

| Check | How | Result |
|---|---|---|
| Kotlin syntax of every source file (47 files: app, unit tests, instrumentation test, Gradle scripts) | Parsed with the tree-sitter Kotlin grammar | ✅ 0 syntax errors |
| Every class or composable name used is imported or declared | Custom script over all files | ✅ No missing names (only `System`, which needs no import) |
| Every Material icon used is imported | Custom script | ✅ All imported. Two less-common icons were replaced with long-standing ones to reduce risk |
| Gradle wrapper | Generated with Gradle 8.14.3 and pointed at Gradle 8.11.1 | ✅ `gradle-wrapper.jar` and properties included |
| Debug signing key | Created with `keytool` (RSA 2048, 10,000 days) | ✅ `app/debug-signing.keystore` included |
| Expected values in the unit tests | Worked through by hand against the code (example: 5,000 + 1,000 + 2,000 − 3,000 = 5,000; summary total 14,450 − 5,000 = 9,450) | ✅ Consistent. Still needs a real run in CI |

## Automated tests included (run by GitHub Actions: `testDebugUnitTest`)

| Test class | What it covers |
|---|---|
| `MoneyTest` | Exact paisa parsing and formatting, rejecting bad input, no floating-point drift |
| `LedgerCalculatorTest` | The specification example, advance/credit, settled, recalculation after edit and after delete, no double counting on sync, same result in any order, date ranges, balance brought forward |
| `SummaryBuilderTest` | WhatsApp text matching the specification example, brought-forward line, advance wording, optional transaction list, excluding other periods and deleted entries |
| `MergePolicyTest` | Conflict resolution: newer wins, local kept, identical entries, tie-break that converges on both phones, deletion syncs, timestamps always move forward |
| `FoodpandaParserTest` | Merchant, date, items, quantities, prices, subtotal, discount, delivery, charges, total, numeric dates, empty input, joining split columns |
| `CsvAndBackupTest` | CSV escaping and formula-injection guard, skipping deleted entries, backup round trip, rejecting invalid files |
| `FirebaseConfigParserTest` | Reading google-services.json, matching the package name, rejecting garbage |

Instrumentation test (`TransactionDaoTest`): adds, edits and deletes entries through the real Room database and checks the balance each time. It needs a phone or emulator (`connectedDebugAndroidTest`), so **the CI workflow does not run it**.

## Features completed (in code)
Dashboard · add/edit/delete with confirmation · 8 categories with icons, plus custom categories · history with search and month/category filters · entry details · monthly, last-month and custom-range reports · WhatsApp share sheet · Foodpanda OCR with an editable review screen and required confirmation · CSV export · JSON backup and restore without duplicates · light and dark theme · optional Firebase email login · households with invitation codes · offline queue · real-time two-way sync with tombstones and last-write-wins · Firestore security rules · GitHub Actions workflow with optional Firebase secret and optional release signing.

## Not yet verified (needs a real device and/or your Firebase project)
| Item | Why not yet | How to verify |
|---|---|---|
| APK compiles | No Android SDK here | First GitHub Actions run |
| Unit tests pass | Gradle could not run here | First GitHub Actions run (download *unit-test-reports* if any fail) |
| Screens look right on a phone | No emulator here | Install the APK and click through each tab, in light and dark mode |
| WhatsApp share sheet opens | Needs a phone | Home → *Share WhatsApp Summary* |
| ML Kit OCR on real Foodpanda screenshots | Needs a phone and real screenshots. The parser was tested only on sample text. | Home → *Scan receipt*. Expect to correct some fields; the review screen exists for this. |
| Firebase sign-in, household, invitation, sync | Needs your Firebase project and two accounts | Follow `FIREBASE_SETUP.md` Step 7, add an entry on each phone and check the other |
| Firestore rules | Not run in the Firebase emulator | Sync works and shows no "Permission denied" message |

## Known limitations
- Sync runs while the app is open (or recently used). There is no background sync job when the app is fully closed. Entries are never lost; they upload the next time the app opens.
- Conflict handling uses each phone's clock. If one phone's clock is badly wrong, its edits to the **same** entry may win or lose unexpectedly. Different entries are never affected.
- OCR is heuristic. Unusual screenshot layouts may need more manual correction. Nothing is saved until you tick the confirmation box.
- Changing to a different Firebase project needs an app restart. The app tells you when.
- Restoring a backup that contains entries created by the *other* person, into a brand-new household, may be refused by the security rules (entries can only be created under your own account). Restore before joining, or let sync carry them.
- The debug APK is not a production-signed release. See `RELEASE_SIGNING.md`.

## Remaining manual configuration
1. Upload the repository to GitHub and run the workflow (README Part 1).
2. Optional: do the Firebase setup (`docs/FIREBASE_SETUP.md`).
3. Optional, later: release signing (`docs/RELEASE_SIGNING.md`).
