# Smartwatch — Huafit GTR Mini × Gadgetbridge

Custom [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) build that adds support for the **Aolon Huafit GTR Mini** smartwatch (KeepFit / JYouPro BLE protocol, Realtek RTL8763EWE), together with the reverse-engineering notes behind it.

Upstream Gadgetbridge has **no KeepFit watch support yet** (draft PR !5326), so this repo carries the source patch, the docs, a prebuilt APK, and a **manually triggered** GitHub Actions workflow that builds the APK and publishes it to a GitHub Release.

## Status

- ✅ **Protocol confirmed on hardware** (2026-12-05): the watch exposes exactly the two services the open-source KeepFit driver speaks — `0x56FF` (data channel: notify `0x33F4` / write `0x33F3`) and `0xFEF5` (SUOTA).
- ✅ Patch applies cleanly to `giri/Gadgetbridge` branch `feature/add-keepfit` @ `ab02d67` (Gadgetbridge 0.88.0).
- ✅ Prebuilt APK included in [`apk/`](apk/) — SHA-256 below.
- ⚙️ Builds happen in CI only: **Actions → Build Android APK → Run workflow** (manual trigger — nothing runs on push).

## Repository layout

| Path | What it is |
|---|---|
| [`patch/huafit_gtr_mini.patch`](patch/huafit_gtr_mini.patch) | The 3-file source change for Gadgetbridge (new coordinator + `DeviceType` entry + string) |
| [`patch/HuafitGtrMiniCoordinator.java`](patch/HuafitGtrMiniCoordinator.java) | The new coordinator source on its own — easier to read than the patch |
| [`apk/`](apk/) | Prebuilt, debug-signed APK (installable now — see below) |
| [`docs/README_Gadgetbridge_HuafitGTRMini.md`](docs/README_Gadgetbridge_HuafitGTRMini.md) | Full install & on-device test guide, feature coverage, troubleshooting |
| [`docs/JYouPro_reverse_engineering_report.md`](docs/JYouPro_reverse_engineering_report.md) | Reverse-engineering report: SDK analysis, packet/command tables, live captures, confirmed GATT table |
| [`docs/gadgetbridge.log`](docs/gadgetbridge.log) | Sample connection log (v1 test session) |
| [`docs/CONVERSATION.md`](docs/CONVERSATION.md) | Session log this project was exported from |
| [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) | **Manually triggered** workflow: patch + build + GitHub Release |

## Install (2 minutes)

1. **Back up first** if you already use Gadgetbridge (F-Droid builds are signed with a different key and cannot be upgraded in place — Gadgetbridge → Settings → Export DB).
2. Uninstall any existing Gadgetbridge, then install the APK from [`apk/`](apk/) (allow install from unknown sources; it is debug-signed, so Android will warn — expected).
3. On the phone: force-stop the vendor app (JYouPro) and forget the watch in system Bluetooth settings. Keep the watch screen on.
4. Gadgetbridge → **+** → **Discover unsupported devices** → tap **Huafit GTR Mini** (it should be labelled, not "Unsupported").
5. If a *pair?* prompt appears, answer **No / Don't pair** — the link is unencrypted and needs no bond.

Full steps, expected feature coverage and troubleshooting: [`docs/README_Gadgetbridge_HuafitGTRMini.md`](docs/README_Gadgetbridge_HuafitGTRMini.md).

**Prebuilt APK SHA-256** (`apk/Gadgetbridge-keepfit-HuafitGTRMini-v2.apk`):

```
5667bee0b8300a7fe62296da1a149ae1968de593afe8a30973a1df8640b18e41
```

## Building in CI (manual)

The APK is built by GitHub Actions — **not** on push, **only** when you trigger it:

1. Open **Actions → Build Android APK → Run workflow**.
2. Optionally set a **release tag** (empty → `build-<run number>`) and a **Gadgetbridge ref** (default `feature/add-keepfit`).
3. The workflow clones `giri/Gadgetbridge`, applies [`patch/huafit_gtr_mini.patch`](patch/huafit_gtr_mini.patch), runs `./gradlew assembleMainlineDebug`, and uploads the APK + `SHA256` file to a **GitHub Release**.

## Feature coverage (expected)

| Should work over BLE | Will not work |
|---|---|
| Steps, distance, calories, sleep, continuous HR, SpO2, stress history | Bluetooth-call audio (Classic link — keep the watch paired in system settings) |
| Battery, device info, find device, alarms, step goal, user profile | Watch faces / wallpapers (vendor-only `0x34` not implemented upstream) |
| Call/SMS/app notifications, music control, camera remote, real-time HR | Firmware OTA (SUOTA present, no implementation), weather, sport-report sync |

Details and open items: [`docs/README_Gadgetbridge_HuafitGTRMini.md`](docs/README_Gadgetbridge_HuafitGTRMini.md).

## Credits & license

- Base: [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) (AGPL-3.0) via `giri/Gadgetbridge` branch `feature/add-keepfit` — KeepFit driver by Daniel Giritzer et al.
- The patch in this repo is AGPL-3.0-compatible with the existing file headers.
- Protocol reverse engineering documented in [`docs/JYouPro_reverse_engineering_report.md`](docs/JYouPro_reverse_engineering_report.md).
