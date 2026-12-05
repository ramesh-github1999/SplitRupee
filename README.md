# SplitRupee

A simple Splitwise-style Android app for splitting expenses with friends, in Indian rupees (₹).
Native Kotlin + Jetpack Compose. No account, no server, no ads: data stays on your phone.

## What it does

- **Groups**: make a group for a trip, flat or dinner and add people by name.
- **Expenses**: who paid, how much, and how to split it:
  - **Equally** (tick who's included; leftover paise are handled so totals are always exact)
  - **Exact ₹** amounts per person
  - **Percent %** per person (must add up to 100)
- **Balances**: who gets back money and who owes.
- **Settle up**: the fewest payments that clear everyone (e.g. if A owes B and B owes C, A just pays C).
  Tap **Record** when someone pays (edit the amount for a part payment), or record any other payment.
- **Share with friends**: tap the share icon in a group and send it on WhatsApp/Telegram/etc. The message
  includes the install link, so a friend without the app can install it first. They then copy the whole
  message and open SplitRupee, and the app offers to add the group (or merge your changes if they already
  have it). **Import** on the groups screen does the same by hand. Merging keeps new expenses, deletions
  and new people from both sides. When they add things, they share back the same way.
- Tap any expense or settlement to see the split or delete it. Long-lived data is stored in the app's
  private storage (`data.json`) and is kept across app updates.

## Get the APK (no Android Studio needed)

Every push to GitHub builds the app in GitHub Actions (`.github/workflows/android.yml`):
it runs the unit tests, builds a debug APK and an R8-minified release APK, then installs the
release APK on an emulator and opens it to make sure it doesn't crash at launch.

**Download it**

1. Open your repository on github.com and click the **Actions** tab.
2. Click **Android build** on the left, then the latest run at the top (green tick = success).
   To start a run by hand: **Run workflow** (right side) → **Run workflow**.
3. Scroll to the bottom of the run page to **Artifacts**.
4. Click **SplitRupee-release-apk** (or **SplitRupee-debug-apk**). A `.zip` downloads.
   (You must be signed in to GitHub to download artifacts. They're kept for 90 days.)

**Install it on your phone**

1. Get the zip onto the phone (download it there directly from GitHub in Chrome, or send it to
   yourself on WhatsApp/Drive) and unzip it. In the **Files** app, tap the zip → **Extract**.
2. Tap `SplitRupee-release.apk`.
3. Android says installing from this source isn't allowed: tap **Settings** → turn on
   **Allow from this source** → go back → **Install**.
   (Path on most phones: Settings → Apps → Special app access → Install unknown apps → Files/Chrome.)
4. If Play Protect warns about an unknown app, tap **More details** → **Install anyway**.
5. Open **SplitRupee** from your app drawer. Send the same APK to friends; they repeat these steps.

Stick to one kind of APK. A release APK and a debug APK are signed with different keys, so to
switch between them you have to uninstall first (which deletes the app's data).

## Signed release builds (GitHub secrets)

Without secrets, the release APK is signed with a throwaway debug key, which changes per build
machine, so updates may need an uninstall. Add your own key once and every build is signed the same way.

In the repo: **Settings → Secrets and variables → Actions → New repository secret**, create:

| Secret name | Value |
|---|---|
| `KEYSTORE_BASE64` | the keystore file, base64-encoded (one long line) |
| `KEYSTORE_PASSWORD` | the keystore password |
| `KEY_ALIAS` | the key alias (e.g. `splitrupee`) |
| `KEY_PASSWORD` | the key password |

Make a keystore (needs Java's `keytool`) and its base64 text:

```sh
keytool -genkeypair -v -keystore splitrupee-release.jks -alias splitrupee \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -i splitrupee-release.jks | tr -d '\n' > splitrupee-release.jks.b64   # macOS
```

Paste the contents of the `.b64` file into `KEYSTORE_BASE64`. Keep the `.jks` file and passwords
somewhere safe (e.g. a password manager): if you lose them you can't ship updates that install over
the old app. `*.jks` and `*.b64` are in `.gitignore` so they never get committed.

## Build locally (optional)

With Android Studio: **File → Open** this folder, let Gradle sync, press **Run ▶**.
Command line (needs JDK 17 + Android SDK): `./gradlew testDebugUnitTest assembleDebug`.

## How sharing works (and the upgrade path)

Right now each phone has its own copy and you sync by sharing a message (a one-line `SPLITRUPEE:` code in the text). It works without any setup,
but it's manual: someone has to share after adding expenses.

For automatic live sync between phones, the next step would be **Firebase Firestore** (free tier is
plenty for friends). That needs a few things only you can do:

1. Create a Firebase project at <https://console.firebase.google.com> (Google account, free "Spark" plan).
2. Add an Android app with package name `com.splitrupee` and download `google-services.json` into `app/`.
3. Turn on **Authentication → Anonymous** (or Google sign-in) and **Firestore Database**.

Once that file is in place, the app can be switched to read/write groups from Firestore with a
group invite code, keeping the same screens.

## Project layout

```
app/src/main/java/com/splitrupee/
  domain/   Models, SplitCalculator (equal/exact/percent, balances, settle-up), Money (₹ formatting), Merge
  data/     JsonCodec (save file + share format), Repository (load/save data.json)
  ui/       Compose screens: groups list, group (expenses + balances), add expense, dialogs
app/src/test/  Unit tests for the split and settle-up math
```

Versions: Android Gradle Plugin 8.7.3, Gradle 8.9, Kotlin 2.0.21, Compose BOM 2024.12.01,
minSdk 26 (Android 8.0+), targetSdk 35.
