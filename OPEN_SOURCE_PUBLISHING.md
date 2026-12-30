# Publishing Sortbox to Open-Source Android App Stores

Sortbox is ready for open-source Android app stores:
- **Zero proprietary SDKs / zero Google Play Services / zero trackers**
- **No `android.permission.INTERNET` permission** (verified via `aapt2 dump permissions` in CI)
- **`Apache-2.0` license** ([`LICENSE`](LICENSE))
- **`dependenciesInfo { includeInApk = false; includeInBundle = false }`** (no `0x504B4453` Dependency Metadata block)
- **Verified unsigned R8-minified release build** (`./gradlew assembleRelease` → ~1.7 MB universal APK)
- **Pinned Gradle 8.8 wrapper SHA-256 checksum** in [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties)
- **Complete Fastlane metadata** under [`fastlane/metadata/android/en-US/`](fastlane/metadata/android/en-US/) (`title.txt`, `short_description.txt`, `full_description.txt`, `changelogs/1.txt`–`10.txt`, 512×512 `images/icon.png`, and 8 `images/phoneScreenshots/*.png`)
- **GitHub Actions CI & automated APK release workflow** under [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml)

---

## 1. F-Droid (Primary — 1–3 weeks review)
F-Droid compiles Sortbox directly from source on its own reproducible build servers and signs it with F-Droid's key.

1. Fork [`https://gitlab.com/fdroid/fdroiddata`](https://gitlab.com/fdroid/fdroiddata) on GitLab (keep your fork public and your feature branch unprotected).
2. Create a branch (e.g. `add-sortbox`) and add `metadata/com.sortbox.sms.yml` with LF line endings:
   ```yaml
   Categories:
     - Phone & SMS
   License: Apache-2.0
   AuthorName: DeveKid
   SourceCode: https://github.com/DeveKid/sortbox
   IssueTracker: https://github.com/DeveKid/sortbox/issues

   AutoName: Sortbox

   RepoType: git
   Repo: https://github.com/DeveKid/sortbox.git

   Builds:
     - versionName: 1.1.1
       versionCode: 10
       commit: <FULL_40_CHAR_COMMIT_HASH_OF_v1.1.1>
       subdir: app
       gradle:
         - yes

   AutoUpdateMode: Version
   UpdateCheckMode: Tags
   CurrentVersion: 1.1.1
   CurrentVersionCode: 10
   ```
   *(Replace `<FULL_40_CHAR_COMMIT_HASH_OF_v1.1.1>` with `git rev-parse v1.1.1^{commit}` — F-Droid requires the full 40-char commit hash, not a tag name.)*
3. Open a Merge Request against `fdroid/fdroiddata` titled `New app: Sortbox`.
   - GitLab CI will automatically run `fdroid lint`, `fdroid rewritemeta`, `fdroid build`, and `check apk`.
   - Do **not** add `Summary`, `Description`, `Changelog`, or images inside the `fdroiddata` MR — F-Droid reads those directly from `fastlane/metadata/android/en-US/` in this repo at the tagged commit.
   - Mention in the MR notes:
     - Author is submitting directly (`DeveKid`).
     - No anti-features (no ads, no tracking, no non-free services, no `INTERNET` permission).
     - Release APK is a ~1.7 MB universal APK with only two small AndroidX native libraries (`libandroidx.graphics.path.so`, `libdatastore_shared_counter.so`), so ABI splits aren't needed.
     - Note `gradle.kts` enables `dependenciesInfo { includeInApk = false; includeInBundle = false }`.

## 2. Obtainium (Instant — 1 minute)
1. Install [Obtainium](https://obtainium.imranr.dev/) on your Android phone.
2. Tap **Add App** and paste `https://github.com/DeveKid/sortbox`.
3. Obtainium tracks every future GitHub Release automatically.

## 3. IzzyOnDroid (Fast Alternative — days)
IzzyOnDroid indexes signed release APKs straight from GitHub Releases.
1. Configure a release keystore via GitHub Actions Secrets (`RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) so CI publishes a **signed** minified `assembleRelease` APK (~1.7 MB).
2. Open a request issue at `https://gitlab.com/IzzyOnDroid/repo/-/issues` with `https://github.com/DeveKid/sortbox`.

## Signing a Release APK (Optional — for GitHub / IzzyOnDroid)
Keep your keystore outside Git (already ignored in `.gitignore`):
```bash
keytool -genkey -v -keystore sortbox-release.jks -alias sortbox -keyalg RSA -keysize 2048 -validity 10000
```
Note: F-Droid does **not** require your keystore because it builds from source and signs with its own key (unless you later enable Reproducible Builds via `Binaries:` + `AllowedAPKSigningKeys`).
