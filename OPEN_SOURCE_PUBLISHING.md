# Publishing Sortbox to Open-Source Android App Stores

Sortbox is already structured to meet open-source store requirements:
- **Zero proprietary SDKs / zero Google Play Services / zero trackers**
- **No `android.permission.INTERNET` permission**
- **`Apache-2.0` license** (`LICENSE`) — you can swap for `GPL-3.0` before publishing if you prefer copyleft
- **`dependenciesInfo { includeInApk = false; includeInBundle = false }`** (required by F-Droid & IzzyOnDroid)
- **Fastlane metadata** under `fastlane/metadata/android/en-US/`
- **GitHub Actions CI & automated APK release workflow** under `.github/workflows/android-release.yml`

---

## 1. Obtainium (Instant — 1 minute)
No review queue required. Once your GitHub repo has a release tag (e.g. `v1.0.0`):
1. Install [Obtainium](https://obtainium.imranr.dev/) on your Android phone.
2. Tap **Add App** and paste your GitHub repository URL (`https://github.com/DeveKid/sortbox`).
3. Obtainium installs the APK and auto-checks for updates on every future GitHub Release.

## 2. IzzyOnDroid (Fastest Open-Source Store — days)
IzzyOnDroid indexes open-source Android apps straight from GitHub Releases (no need for separate build servers initially).
1. Ensure at least one **signed APK** is attached to a GitHub Release (`v1.0.0`).
   - *Tip:* For a production store listing, sign `assembleRelease` with your own release keystore (stored in GitHub Secrets—never commit `.jks`/`.keystore` files!).
2. Verify Fastlane metadata exists (`title.txt`, `short_description.txt`, `full_description.txt`, `changelogs/1.txt`, plus phone screenshots in `fastlane/metadata/android/en-US/images/phoneScreenshots/`).
3. Open a request issue at `https://gitlab.com/IzzyOnDroid/repo/-/issues` with your repo URL.

## 3. F-Droid (Gold Standard — 1–3 weeks)
F-Droid compiles Sortbox directly from source on its own reproducible build servers.
1. Fork `https://gitlab.com/fdroid/fdroiddata`.
2. Add `metadata/com.sortbox.sms.yml`:
```yaml
Categories:
  - Phone & SMS
License: Apache-2.0
SourceCode: https://github.com/DeveKid/sortbox
IssueTracker: https://github.com/DeveKid/sortbox/issues
AutoName: Sortbox
RepoType: git
Repo: https://github.com/DeveKid/sortbox.git

Builds:
  - versionName: 1.0.0
    versionCode: 1
    commit: v1.0.0
    subdir: app
    gradle:
      - yes

AutoUpdateMode: Version
UpdateCheckMode: Tags
CurrentVersion: 1.0.0
CurrentVersionCode: 1
```
3. Run `fdroid lint com.sortbox.sms` (and optionally `fdroid build -v -l com.sortbox.sms`).
4. Open a Merge Request on `fdroiddata`.

## Signing a Release APK (Before F-Droid/IzzyOnDroid)
Keep your keystore outside Git (already ignored in `.gitignore`):
```bash
keytool -genkey -v -keystore sortbox-release.jks -alias sortbox -keyalg RSA -keysize 2048 -validity 10000
```
Then configure signing in `app/build.gradle.kts` via environment variables / GitHub Actions secrets (`RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) so CI builds and publishes a minified, signed APK automatically.
