# Firebase setup for two-phone sync (optional)

You only need this if both phones should share one ledger. It uses Firebase's **free Spark plan**: no credit card and no billing.

Time needed: about 10 minutes, in a web browser on a computer.

> Firebase's screens change from time to time. If a button has a slightly different name, look for the closest match.

---

## Step 1: Create a Firebase project
1. Go to <https://console.firebase.google.com> and sign in with your Google account.
2. Click **Create a project** (or **Add project**).
3. Name it `ghar-ledger`. Click **Continue**.
4. Google Analytics is not needed. Turn it **off**, then click **Create project**.
5. The project starts on the **Spark (free)** plan. **Do not upgrade to Blaze.**

## Step 2: Register the Android app
1. On the project home page, click the **Android** icon (*Add app*).
2. **Android package name**: `com.gharledger.app` (type it exactly like this)
3. App nickname: `Ghar Ledger`. Leave SHA-1 empty.
4. Click **Register app**.
5. Click **Download google-services.json** and keep the file safe.
6. Click **Next** and **Continue to console** to skip the remaining SDK steps. The project code already handles them.

## Step 3: Turn on email and password sign-in
1. Left menu → **Build → Authentication** → **Get started**.
2. Open the **Sign-in method** tab and choose **Email/Password**.
3. Turn on the first switch (**Email/Password**) and click **Save**.

## Step 4: Create the Firestore database
1. Left menu → **Build → Firestore Database** → **Create database**.
2. Choose a location near Pakistan, such as **asia-south1 (Mumbai)**. You cannot change it later.
3. Choose **Start in production mode** and click **Create**.

## Step 5: Publish the security rules (important)
1. In Firestore Database, open the **Rules** tab.
2. Delete everything in the editor.
3. Open the file `firestore.rules` from this project (on GitHub, click the file and then the copy button), and paste its whole content.
4. Click **Publish**.

These rules make sure that:
- only signed-in members of your household can read or write its entries
- a person can join only with a valid, unexpired invitation code
- nobody can list other households or invitation codes
- entries are checked (valid amount, type and size) before they are saved

## Step 6: Put the Firebase settings into the app
Choose **one** option.

### Option A: import inside the app (simplest)
1. Send `google-services.json` to both phones, for example to yourself on WhatsApp or through Google Drive, and save it to the phone.
2. On each phone, open **Ghar Ledger → Settings → Cloud sync → Choose google-services.json** and select the file.

### Option B: build it into the APK
1. Open `google-services.json` in Notepad, select everything and copy it.
2. In your GitHub repository, go to **Settings → Secrets and variables → Actions → New repository secret**.
3. Name: `GOOGLE_SERVICES_JSON`. Secret: paste the whole file content. Click **Add secret**.
4. Go to **Actions → Android Build → Run workflow**. The new APK comes with sync already set up.

The secret is never printed in the build logs. The workflow only reads the three public identifiers it needs: the project ID, the app ID and the API key. The file itself is never added to the repository or the APK.

## Step 7: Connect the two phones

**Phone 1 (for example, your wife's):**
1. Settings → Cloud sync → **Create account**. Enter her name, email and a password.
2. Tap **Create household** (name: *Ghar Ledger*).
3. Tap **Invite partner** and **Share** the 8-character code on WhatsApp.

**Phone 2 (yours):**
1. Settings → Cloud sync → **Create account** with your own email and password.
2. Enter the invitation code and tap **Join household**.

Both phones now show the same entries and the same balance. Entries made earlier on either phone are added to the shared ledger.

---

## How sync behaves
- **Offline:** entries are saved on the phone straight away and upload automatically when internet returns. The dashboard chip shows "Offline · N waiting".
- **Same entry edited on both phones:** the most recent edit is kept, and both phones end up identical. Different entries never overwrite each other.
- **Deleting:** the deletion reaches the other phone as well.
- **No duplicates:** every entry has a unique ID, so it is stored once however many times it syncs.
- **Sign in on a new phone:** the household reconnects automatically.

## Free-plan limits
The Spark plan allows 50,000 reads and 20,000 writes **per day**. A household ledger uses a tiny fraction of that.

## Troubleshooting
| Message in the app | Fix |
|---|---|
| "Email/Password sign-in is not enabled" | Repeat Step 3 |
| "Permission denied…" | Repeat Step 5 and make sure you clicked **Publish** |
| "This file is for …" | The Android app was registered with a different package name. Add an Android app with `com.gharledger.app` and download the file again |
| "Invitation code not found / expired" | On Phone 1, tap **Invite partner** again for a new code (each code is valid for 7 days) |
| "Restart needed" | Close the app completely and open it again |

## Turning sync off
Settings → Cloud sync → **Sign out**, or **Turn off cloud sync on this phone**. All entries stay on the phone.
