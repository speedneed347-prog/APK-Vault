# APK Vault — Virtualization Feasibility Assessment

## Executive Summary
On modern Android (**Android 12–17 / API 31–37**), running arbitrary third-party APK bytecode inside another app's host process with true OS-level isolation **cannot be achieved safely or reliably** using public Android APIs without root privileges, system signing, or unsafe hidden-API/native hooking bypasses.

Accordingly, **APK Vault** implements:
1. **Fully Functional Native Android Mode** using the official `PackageInstaller` Session API (single APK + multi-APK split bundles), `PackageManager`, Storage Access Framework (SAF), X.509 certificate inspection, streaming SHA-256 verification, and freeform-aware launch options.
2. **Modular Safe-Mode Virtualization Layer** implementing all 8 architectural interfaces (`VirtualAppManager`, `VirtualPackageManager`, `VirtualProcessManager`, `VirtualActivityManager`, `VirtualStorageManager`, `VirtualPermissionManager`, `VirtualAppLifecycleManager`, `VirtualCompatibilityManager`) backed by **real** device diagnostics and isolated metadata staging folders (`filesDir/virtual_envs/<pkg>/`). Arbitrary host-process bytecode execution is intentionally reported as `UNAVAILABLE_SAFE_MODE`.

## Technical Constraints Evaluated

| Constraint | Impact on Host-Process Virtualization | Status |
|---|---|---|
| Non-SDK Interface Restrictions (API 28–37) | Blocks reflection into `ActivityThread`, `IActivityManager`, `LoadedApk`, and binder proxies | Blocked |
| Android 14+ Dynamic Code Loading (W^X) | Rejects writable DEX/JAR loading; Play Policy forbids external executable code loading | Blocked |
| `PhantomProcessKiller` & SELinux (API 31–37) | Restricts forked child processes and cross-context execution | Blocked |
| ABI & 16KB Page Alignment (API 35+) | Native `.so` libraries loaded via custom linkers break without OS loader support | High Risk |
| Google Play Services / Play Integrity | Cloned/virtualized signatures fail Play Integrity and Push/FCM checks | Broken |
| AVF / pKVM (`MANAGE_VIRTUAL_MACHINE`) | Privileged system permission denied to normal user-installed APKs | Denied |

## Open-Source Frameworks Evaluated

- **VirtualApp (legacy OSS, GPL-3.0):** Requires hidden API bypasses and native libc hooks; unmaintained for Android 12–17. Rejected.
- **BlackBox / Pine / SandHook (Apache-2.0 / GPL variants):** Relies on runtime ART hooking and hidden binder proxies. Rejected.
- **DroidPlugin (LGPL-3.0):** Legacy framework targeting Android 4.x–8.x. Rejected.
- **Android Virtualization Framework (AVF/pKVM, AOSP Apache-2.0):** True hardware-backed VM isolation, but requires privileged `MANAGE_VIRTUAL_MACHINE` permission. Unavailable to standard apps.
- **Android Managed Work Profile (AOSP Apache-2.0):** Official OS-UID sandbox isolation supported across Android 7.0+. Recommended OS-native alternative.
