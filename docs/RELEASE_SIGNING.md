# Making a properly signed release APK (later)

The APK built by default is a **debug** build. It works well for personal use on your two phones. It is signed with the fixed debug key in `app/debug-signing.keystore`, so new builds install as updates.

That key is **not** a private release signature, and the debug APK must not be presented as a production release. If you ever publish the app (for example on Google Play), sign it with your own private release key as described below.

## 1. Create a release keystore (one time)
This needs a computer with Java installed. You can also ask a developer to run it for you:

```
keytool -genkeypair -v -keystore ghar-release.jks -alias gharledger \
  -keyalg RSA -keysize 2048 -validity 10000
```

Choose a strong password and **keep `ghar-release.jks` and the password safe**. If you lose either, you can never update a released app again. Never upload the `.jks` file to the repository.

## 2. Add four GitHub secrets
In the repository, go to **Settings → Secrets and variables → Actions → New repository secret**:

| Secret name | Value |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | The keystore file encoded as base64 (`base64 -w0 ghar-release.jks` on Linux/macOS, or `certutil -encode` on Windows, with the header lines removed) |
| `RELEASE_KEYSTORE_PASSWORD` | The keystore password |
| `RELEASE_KEY_ALIAS` | `gharledger` |
| `RELEASE_KEY_PASSWORD` | The key password (often the same as the keystore password) |

## 3. Build it
**Actions → Android Build → Run workflow**, tick **Also build a signed release APK**, then click **Run workflow**.
Download the **GharLedger-release-apk** artifact.

The keystore is decoded only in the runner's temporary folder for the build and deleted afterwards. Passwords are never printed.

## Note on switching from debug to release
A release-signed APK has a different signature from the debug APK, so Android will not install it over the debug app. Before switching, make a backup (**Settings → Save backup file**), uninstall the debug app, install the release app, then **Restore from backup**. If cloud sync is on, signing in brings the data back as well.
