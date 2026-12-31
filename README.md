# APK Vault

**Package ID:** `com.apkvault.manager`  
**Min SDK:** 24 (Android 7.0) • **Target/Compile SDK:** 37 (Android 17)

APK Vault is a production-oriented Android APK & package management app built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, **DataStore**, **Storage Access Framework**, and the official **Android `PackageInstaller` Session API**.

## What Is Fully Implemented
- **APK & Split Bundle Import (SAF):** Single `.apk`, multi-select, and `.apks` / `.xapk` / `.zip` split bundles with zip-slip path traversal protection.
- **Real Metadata & Security Inspection:** ZIP structure check, `PackageManager.getPackageArchiveInfo()`, app icon extraction, min/target SDK, ABI detection, requested permissions list, streaming **SHA-256** digest, X.509 certificate fingerprint/DN/debug-key check, duplicate & version/signature conflict detection.
- **Native `PackageInstaller` Workflows:** Single & split APK commit sessions, `InstallResultReceiver` with meaningful error recovery, unknown-source permission gate, native launch (`PackageManager.getLaunchIntentForPackage`), freeform window launch bounds request (`ActivityOptions.setLaunchBounds` where supported), uninstall, system App Info, and original APK export.
- **Persistent Management:** Room database (vaulted APKs, installation history audit log, virtual metadata profiles) and DataStore Preferences (theme, display modes, security policies).
- **Storage & Security Center:** Real `StatFs` disk breakdown, Verify-All SHA-256 integrity scan, icon cache & orphan cleanup, JSON metadata backup export, and native Android `BiometricPrompt` / screen lock gate.
- **Modular Virtualization Diagnostics:** Implements all 8 `VirtualizationEngine` interfaces backed by real device/APK compatibility checks and isolated metadata staging directories (`filesDir/virtual_envs/<pkg>/`). Host-process arbitrary APK execution is honestly disabled (`UNAVAILABLE_SAFE_MODE`). See [`docs/VIRTUALIZATION_FEASIBILITY.md`](docs/VIRTUALIZATION_FEASIBILITY.md).

## Architecture Note
To ensure fast, reliable compilation in single-app Android environments, APK Vault uses a clean **package-modular architecture** inside `:app` (`core`, `core.ui`, `data.local`, `data.repository`, `domain.model`, `feature.*`, `virtualization.api`, `virtualization.runtime`) with constructor-based `AppContainer` dependency injection.

## Build Instructions

```bash
# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build Debug APK
./gradlew :app:assembleDebug

# Build Signed Release APK
KEYSTORE_PATH=/path/to/upload-key.jks STORE_PASSWORD=... KEY_PASSWORD=... ./gradlew :app:assembleRelease
```

## Signing & GitHub Actions CI
The included `.github/workflows/android.yml` runs tests, builds the Debug APK artifact, and optionally builds a signed Release APK when these repository secrets are configured:
- `KEYSTORE_BASE64` — base64-encoded JKS keystore (`keyAlias = "upload"`)
- `STORE_PASSWORD`
- `KEY_PASSWORD`
