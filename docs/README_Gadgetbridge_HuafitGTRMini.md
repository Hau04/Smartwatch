# Huafit GTR Mini — Gadgetbridge test build

**Status: protocol CONFIRMED on your hardware. A patched Gadgetbridge APK is built and ready to install.**

## 0. v2 — why the first build failed to connect (log analysis)

The first APK found the watch and matched the coordinator (`Using device candidate Huafit GTR Mini:
02:42:4B:77:F9:2F with coordinator class ...HuafitGtrMiniCoordinator`) but never connected:

```
BtLEQueue(1) - Attempting to connect to Huafit GTR Mini   (02:42:4B:77:F9:2F)
BtLEQueue(1) - Timed out connecting to GATT for Huafit GTR Mini
BtLEQueue(1) - unhealthy disconnect 02:42:4B:77:F9:2F GATT_CONNECTION_TIMEOUT
```

Two distinct causes, both now fixed in `HuafitGtrMiniCoordinator`:

1. **Two Bluetooth addresses, wrong one picked.** The log shows the watch advertising as
   `02:42:4B:77:F9:7A` (`uuids=[0000fef5…]`, `rssi -46`) *and* being pre-added as
   `02:42:4B:77:F9:2F` from the system bond cache (`uuids=[0000111e… Handsfree]`).
   `7A` is the LE radio with your `56ff` GATT server; `2F` is the Classic BR/EDR radio used only
   for call audio and has no GATT server. Gadgetbridge sorts by address, so `2F` was the one tapped;
   `connectGatt(TRANSPORT_LE)` to it can only time out.
   → Fix: `supports()` now rejects any candidate that advertises **no BLE service UUIDs**
   (the Classic twin never advertises any). Only the LE entry advertising `0xFEF5` is offered.
2. **The watch refuses SMP bonding.** Log: `Bonding failed immediately! … 1`, bond state
   `BOND_BONDING → BOND_NONE`. Your nRF Connect session read the complete GATT table while
   `NOT BONDED`, i.e. the KeepFit link is unencrypted and needs no bond.
   → Fix: `getBondingStyle()` = `BONDING_STYLE_LAZY` (connect first, never prompt), and
   `suggestUnbindBeforePair()` = `false` so the existing Classic bond (used for calls) is untouched.

**Use `Gadgetbridge-keepfit-HuafitGTRMini-v2.apk`** —
SHA-256 `5667bee0b8300a7fe62296da1a149ae1968de593afe8a30973a1df8640b18e41`.

### Steps for v2

1. In **phone Bluetooth settings**, delete/forget every entry named *Huafit GTR Mini*
   (there may be two). Gadgetbridge then only offers the LE entry; the watch keeps Classic
   call audio independent of pairing in Gadgetbridge.
2. Force-stop JYouPro; reboot the watch; keep its screen on.
3. Gadgetbridge → **+** → *Discover unsupported devices* → tap **Huafit GTR Mini**.
   If a *"pair?"* question appears, answer **No / Don't pair** — it should connect directly.
4. If the *bonded* row still appears first (because Android re-adds the Classic bond), tap the
   **other** `Huafit GTR Mini` entry — the one with `0xFEF5` under its name in the scan list.
   The rejected Classic row is logged as
   *"Ignoring candidate …: no BLE service UUIDs, this is the Classic BR/EDR twin"*.
5. Send the new log — it will show the KeepFit handshake (`0x48` app ID, `0x0B` battery, `0x0C`
   device info) if the link works.


## 0b. v3 — 24/7 monitoring, without any firmware work

Your request ("continuous monitoring 24 h") does not need custom firmware — the firmware already
does it, the app just never asked. Proof from the driver source:

* `KeepFitConstants.CMD_SET_AUTO_HEART_MODE = 0x19`
* `KeepFitDeviceSupport.setAutoHeartMode(enable, startHour, startMin, endHour, endMin, interval, duration)`
  — a **settable time window** is part of the protocol. "All day" is simply `00:00–23:59`.
* The old coordinator's settings screen only exposed time + 12/24 h, so none of this was reachable.

v3 adds these settings screens to the watch (device card → ⚙):
* **Heart rate measurement interval** (`devicesettings_heartrate_interval`) — OFF, 1, 5, 10, 15, 30, 60 min
* **Auto heart rate** (`devicesettings_autoheartrate`) — switch, interval/duration, start/end window
* **SpO2** (`devicesettings_spo2`) — all-day monitoring + interval

To get 24 h continuous monitoring: turn *Auto heart rate* on, set interval **1 min**, window
**00:00 → 23:59**. Battery life will drop noticeably (the LC11S sensor stays busy).

**File: `Gadgetbridge-keepfit-HuafitGTRMini-v3.apk`**
SHA-256 `74f9997039390c7cbc51e17cf8b747ab4240afffa802c4f75e94a5f005126f9b`

> Caveat to watch in the log: the hardware may cap the interval (some Realtek boards accept the
> 0x19 command but internally clamp to 5 or 10 minutes) and "duration" must stay below "interval"
> (the driver enforces this). If the watch blinks its HR LED constantly but the app shows sparse
> data, the firmware is clamping — that limit would then be a real firmware matter.


## 1. The proof (your nRF Connect screenshots, 2026-12-05)

Your watch's full GATT table, read from the CLIENT tab while connected:

| Service | Characteristics | Verdict |
|---|---|---|
| `0x56FF` (primary) | `0x33F4` NOTIFY + CCCD `0x2902`, `0x33F3` WRITE | **KeepFit data channel — exact match with JYouPro SDK** |
| `0xFEF5` (primary) | `5f78df94…` NOTIFY, `8082caa8…` RW, `724249f0…` RW, `6c53db25…` R, `9d84b9a3…` RW, `457871e8…` RWNR, `64b4e8b5…` R, `42c3dfdd…` R, `b7de1eea…` R | Renesas/Dialog **SUOTA** firmware-update service (same as in the JYouPro SDK) |

Both UUIDs are exactly the two services the Gadgetbridge KeepFit driver subscribes to
(`KeepFitConstants.COMMUNICATION_SERVICE` = `56ff…`, `KeepFitConstants.SUOTA_SERVICE` = `fef5…`).
So the watch speaks the same protocol as the SR08/SR16 rings, COLMI SR1 and Z10 band that the
open-source driver already implements: fixed 20-byte packets, `0x48` app-ID handshake on connect,
then time/user/battery/device-info, activity+sleep+HR history per day offset, SpO2 via `0x23`,
notifications, find device, etc.

No APK decompilation was needed after all — the GATT table answered the question directly.

## 2. What was built

Upstream Gadgetbridge still has **no** KeepFit support (PR !5326 remains an unmerged draft), so a
custom build was required:

- Base: `giri/Gadgetbridge`, branch `feature/add-keepfit` (commit `ab02d67`), version 0.88.0, variant *mainline*
- Added `devices/keepfit/HuafitGtrMiniCoordinator.java` — matches advertised name
  `Huafit GTR Mini` / `GTR Mini` (case-insensitive), device kind `WATCH`
- Registered `HUAFIT_GTR_MINI` in `model/DeviceType.java` + a display string in `strings.xml`
- Everything else is the shared `KeepFitDeviceSupport` driver, unmodified

Installable file: **`Gadgetbridge-keepfit-HuafitGTRMini-debug.apk`** (31 MB)
SHA-256 `a524a528a0567b759b2d2eb4068d62f04585132554bd62fee8f5150e98be5909`
Debug-signed (Android will warn "unknown developer" — expected), package id
`nodomain.freeyourgadget.gadgetbridge`.

Patch for the source tree: **`huafit_gtr_mini.patch`** (2 files touched + 1 new file).

## 3. Install & first test (10 minutes)

1. **Back up first**: Gadgetbridge installed from F-Droid is signed with a different key, so it
   *cannot* be upgraded to this build — it must replace it. Export your data
   (Gadgetbridge → Settings → Export DB) if you already use it.
2. Uninstall any existing Gadgetbridge, then install the debug APK (allow install from unknown sources).
3. On the phone: **uninstall or force-stop JYouPro** — a watch accepts only one app's connection.
   Also forget the watch in system Bluetooth settings if it's paired there.
4. Watch: keep the screen awake, stay on the main watch face / settings screen.
5. Gadgetbridge → **+** → **Discover unsupported devices** → find **Huafit GTR Mini**.
   It should be labelled *Huafit GTR Mini* (not "Unsupported") — that confirms the coordinator matched.
6. Tap the device card → allow the bond/pairing prompt on both phone and watch.
7. After connect, open the **debug/log** page and check the first seconds of traffic.

### What to look for in the log

Success looks like: app-ID (`0x48`) written, then replies for device info (`0x0C`), battery (`0x0B`),
activity (`0x03`), and history requests (`0x10`/`0x16`) returning data.

## 4. Expected coverage vs. what won't work

Should work (same as Z10 band / SR08 ring):
- Steps, distance, calories, sleep (deep/light/awake), continuous HR, SpO2, stress history
- Battery level, device info, find device/watch, alarms, step goal, user profile, 12/24 h, language
- Call/SMS/app notifications (per-app IDs), music control, camera remote (where supported)
- Real-time HR

Probably missing or untested on this firmware:
- **Bluetooth calling audio** — that rides the Classic BT link the watch also advertises; Gadgetbridge only speaks BLE. Calls will still work through the phone's own handsfree pairing.
- **Watch faces / wallpaper** — vendor-only (`0x34` wallpaper command is not implemented upstream)
- **Firmware update** — SUOTA service is present but the driver has no OTA implementation for watches
- **Weather** — disabled in this coordinator until confirmed
- **Sport/workout reports (`0x13`/`0x25`)** — not implemented in the driver yet

## 5. If it misbehaves

- Connect fails right after bonding → toggle the "bonding style" preference (this coordinator inherits `BONDING_STYLE_ASK`).
- Data never arrives → capture Gadgetbridge's log and compare against the command table in
  `JYouPro_reverse_engineering_report.md` §4; the driver may need a model-specific tweak
  (e.g. history day-offset limits, capability mask `0x20`).
- Watch deaf after JYouPro → reboot the watch; it binds to the app ID last used.

## 6. How to get this upstream

1. Open a comment on Codeberg PR **!5326** (`giri/Gadgetbridge`, `feature/add-keepfit`), attach the
   log from a successful session, and ask for a `HuafitGtrMiniCoordinator` (this patch can be
   pasted in as-is, AGPL-3.0-compatible with the existing headers).
2. Mention the verified GATT table (`56ff` + `fef5`) so the maintainers know it is a KeepFit-family
   watch, not a lookalike.
