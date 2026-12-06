# Smartwatch project — chat export

**Exported:** 2026-12-05 (from the Arena.ai Agent Mode chat)
**Topic:** Aolon / Huafit GTR Mini smartwatch — replacing the vendor app (JYouPro) with open-source software
**Device owner:** yhcho — watch `Huafit GTR Mini`, phone MY MAXIS 9.10 (Android 11, SDK 30)

---

## 0. One-paragraph summary

The watch cannot run open-source *firmware* (Realtek RTL8763EWE, no community port exists), but its
**phone side** can be replaced. Reverse engineering of the JYouPro app and its vendor SDK proved the
watch speaks the **KeepFit** protocol (`56ff` service, `33f3` write / `33f4` notify). A live GATT dump
from the watch itself confirmed this on real hardware. Gadgetbridge upstream has no KeepFit support yet
(it is an unmerged draft PR), so a **patched Gadgetbridge APK was built** with a
`HuafitGtrMiniCoordinator`, and a second build fixed two hardware quirks found in the first live log
(dual-mode Classic/LE address confusion, and the watch refusing SMP bonding).

---

## 1. Timeline of the conversation

### Turn 1 — user
Asked whether open-source software exists for the Aolon Huafit GTR Mini smartwatch, and whether the
software in it can be modified (the official app being useless/unmaintained).

**Answer given:** Yes for the phone app (Gadgetbridge replaces many Aolon models); almost certainly no
ready-made open-source firmware for the watch itself. Replacing firmware would mean opening the watch,
finding SWD/UART pads, dumping flash, writing drivers — high risk. Don't flash firmware from a
similar-looking AliExpress watch.

### Turn 2 — user
Clarified the phone is **Android**, then redirected: *"i mean reverse engineer the app and see"*.

**Work done:**
- Identified the app: **JYouPro v3.40.1 (20261123.1)**, package `com.jaga.ibraceletplus.aigoband`,
  by Shenzhen Keeprapid. SDK inside: `com.sxr.sdk.ble.keepfit` (`sxrblejy2library` + `aidl` AARs).
- Downloaded **CFR 0.152** and decompiled the SDK AAR (`com.sxr.sdk.ble.keepfit.service.BluetoothLeService`).
- Confirmed the transport: service `000056FF`, write `000033F3` ("Transport"), notify `000033F4`
  ("Receiver"); discovery scans **all** characteristics and matches by UUID string regardless of which
  service they sit in; both are required.
- Framing: fixed **20-byte packets**, byte[0] = opcode, `opcode | 0x80` = error reply.
- Command table recovered: `0x01` time, `0x02` user profile, `0x03` activity, `0x04` find, `0x05`
  anti-lost, `0x07` camera, `0x0B` battery, `0x0C` device info, `0x0D` alarms, `0x10` day-offset
  activity+sleep history, `0x12` notifications (per-app IDs), `0x14/0x15` live HR, `0x16` day-offset
  HR history, `0x19` auto-HR interval, `0x20` capability mask, `0x21` language, `0x22` weather,
  `0x23`→`0x24` one-shot BP/SpO2/fatigue, `0x31` reminders, `0x34` wallpaper, `0x3A` keepalive,
  `0x44` menstrual, `0x48` **set app ID** (device binds to the connecting app; stays mute until sent).
- Cross-checked against two independent open-source implementations of the same protocol:
  Gadgetbridge's draft KeepFit driver (fork `giri/Gadgetbridge`, branch `feature/add-keepfit`) and
  PulseLoopAndroid's JRing driver (decompiled from JYouPro 3.39.18).
- Public APK mirrors were all blocked from the sandbox (APKPure 403, Uptodown 410, Aptoide 403,
  apkcombo 410, Softonic 412, APKMirror 404), so the exact 3.40.1 APK was never obtained — the SDK AAR
  from the open-source Flutter wrapper `ekasetiawans/jyou_sdk_flutter` was used instead.
- Delivered: `JYouPro_reverse_engineering_report.md` (§§1–6).

### Turn 3 — user
Sent an nRF Connect screenshot of the watch advertising.

**Findings:** name `Huafit GTR Mini`, **CLASSIC + LE** (dual mode — BLE data + Classic audio for calls),
legacy advertising, **only `0xFEF5`** advertised (Renesas/Dialog SUOTA firmware-update service),
manufacturer data company `0x594A` containing MAC + `640037001C00`, service data `0x3802` = MAC.
Advised: advertising is inconclusive (legacy advert space is limited); the decisive test is the full
GATT table after CONNECT.

### Turn 4 — user
*"no respond when click connect"*

Diagnosed as the classic dual-mode problem: Android resolves `TRANSPORT_AUTO` to Classic for dual-mode
devices and the GATT connection then hangs. Suggested force-stopping JYouPro, rebooting the watch,
screen on, and forcing LE transport.

### Turn 5 — user
Only `Connect with autoConnect`, `Connect with preferred PHY`, `Bond` in the ⋮ menu.

Corrected my earlier advice (that nRF version has no transport switch) and suggested Bond /
preferred PHY LE 1M.

### Turn 6 — user
*"Unable to connect shows when bond"* — plus the CLIENT-tab GATT table screenshots (the decisive data).

**Result — protocol proven on hardware:**

| Service | Characteristics | Meaning |
|---|---|---|
| `0x56FF` primary | `0x33F4` NOTIFY (+CCCD `0x2902`), `0x33F3` WRITE | **KeepFit data channel** |
| `0xFEF5` primary | `5f78df94…` NOTIFY, `8082caa8…` RW, `724249f0…` RW, `6c53db25…` R, `9d84b9a3…` RW, `457871e8…` RWNR, `64b4e8b5…` R, `42c3dfdd…` R, `b7de1eea…` R | SUOTA firmware update |

Those are exactly the two services the KeepFit driver subscribes to. No APK decompilation was needed
after all.

**Build performed on 2026-12-05:** patched Gadgetbridge 0.88.0 (branch `feature/add-keepfit`),
added `HuafitGtrMiniCoordinator`, registered `HUAFIT_GTR_MINI` in `DeviceType`, added a display string.
APK v1 + `huafit_gtr_mini.patch` + a README with install/test steps delivered.

### Turn 7 — user
*"it successful search my watch and show bound, but then the device is empty in my device list"* +
attached `gadgetbridge.log`.

**Log analysis (two independent faults):**

```
Using device candidate Huafit GTR Mini: 02:42:4B:77:F9:2F with coordinator class ...HuafitGtrMiniCoordinator
BtLEQueue(1) - Timed out connecting to GATT for Huafit GTR Mini
BtLEQueue(1) - unhealthy disconnect ...F9:2F GATT_CONNECTION_TIMEOUT
BondingUtil  - Bonding failed immediately! Huafit GTR Mini (...F9:2F) 1
BondingUtil  - BluetoothClass: 240704
```

1. **Two Bluetooth addresses.** `…F9:7A` = LE radio, advertises `0xFEF5`, carries the `56ff` GATT.
   `…F9:2F` = Classic BR/EDR radio (SDP: `0000111e` Handsfree), used only for call audio, no GATT.
   Gadgetbridge sorts candidates by MAC, pre-added the bonded Classic address, and connected to it
   over LE → guaranteed `GATT_CONNECTION_TIMEOUT`.
2. **Bonding refused.** `createBond()` returns true but the bond dies (`BOND_BONDING → BOND_NONE`,
   status 1). nRF read the full GATT table while `NOT BONDED`, so no bond is needed.

**Fixes applied in v2 of the coordinator:**
- `supports()` rejects any candidate advertising **no** BLE service UUIDs → the Classic twin is skipped.
- `getBondingStyle()` = `BONDING_STYLE_LAZY` (connect directly, never prompt) and
  `suggestUnbindBeforePair()` = `false` (keep the Classic bond used for calls).

APK v2 built and delivered: `Gadgetbridge-keepfit-HuafitGTRMini-v2.apk`,
SHA-256 `5667bee0b8300a7fe62296da1a149ae1968de593afe8a30973a1df8640b18e41`.

### Turn 8 — user
Asked to check/install **MCP-A** (`https://github.com/Hau04/MCP-A`) with their own bridge link, and to
export this chat and its files into `C:\Users\yhcho\Downloads\smartwatch`.

Done: bridge client cloned + bootstrapped in the sandbox, connected to
`yhcho@MAXIS_ARCHER_C5` (Windows 11 Home Single Language 10.0.22631, FULL mode, not admin, 86 tools),
folder created, this export written.

---

## 2. Files in this folder

| File | What it is |
|---|---|
| `CONVERSATION.md` | this export |
| `JYouPro_reverse_engineering_report.md` | full reverse-engineering report (§§1–9): SDK analysis, protocol/command tables, live advertisement capture, confirmed GATT table, first on-device test |
| `README_Gadgetbridge_HuafitGTRMini.md` | install & test instructions, feature coverage, dual-mode troubleshooting |
| `huafit_gtr_mini.patch` | the 3-file source change for Gadgetbridge |
| `HuafitGtrMiniCoordinator.java` | the coordinator source on its own (easier to read than the patch) |
| `Gadgetbridge-keepfit-HuafitGTRMini-v3.apk` | the installable app (use this one — adds 24 h HR / SpO2 settings) |
| `gadgetbridge.log` | the v1 test log analysed above |

## 3. What works / what does not (expected, pending your v2 test)

Should work over BLE: steps, distance, calories, sleep, continuous HR, SpO2, stress, battery,
device info, find device, alarms, step goal, user profile, 12/24 h, notifications, music control,
camera remote, real-time HR.

Will not work: **Bluetooth-call audio** (that is the Classic link — keep the watch paired in Windows/
phone Bluetooth settings for calls), watch faces/wallpapers, firmware OTA (the `FEF5` service exists
but no implementation), weather (disabled pending testing), sport-report sync.

## 4. Open items

- Install v2 and send the new log: success looks like `0x48` app-ID, then `0x0B` battery and `0x0C`
  device-info replies.
- Confirm history sync (`0x10` activity/sleep day offsets 0–27, `0x16` HR with `0xF0` header and
  `0xFF` terminator).
- Possibly upstream the coordinator into Codeberg PR **!5326** (`giri/Gadgetbridge`,
  `feature/add-keepfit`) together with a working log.

---

## 5. Update — features and custom firmware (later in the same chat)

**Question asked:** can features be added to the watch? Then: 24 h continuous monitoring, custom
watch faces/wallpapers, analog↔digital dial type, and finally whether custom firmware is possible.

**Layers, and what each can do**

| Layer | What it gives | Verdict |
|---|---|---|
| Phone app (analytics, sync, automations, dashboards) | anything computed on the phone | easy, unlimited |
| Driver + existing firmware commands | HR/SpO2 schedules, reminders, weather, workout history, wallpaper, dial type | **realistic** |
| New UI / new sensors / new behaviour | requires replacing the vendor firmware app | effectively no |
| 24 h continuous HR | **not firmware** — firmware already supports it, the app never asked | ✅ implemented in v3 |

**24 h monitoring — solved without firmware**

Driver constants: `CMD_SET_AUTO_HEART_MODE = 0x19` and
`setAutoHeartMode(enable, startHour, startMin, endHour, endMin, interval, duration)` — the protocol
carries a settable **time window**. All-day is simply `00:00–23:59`.

`Gadgetbridge-keepfit-HuafitGTRMini-v3.apk`
(SHA-256 `74f9997039390c7cbc51e17cf8b747ab4240afffa802c4f75e94a5f005126f9b`) adds three settings
screens to the device card:
- **Heart rate interval**: OFF / 1 / 5 / 10 / 15 / 30 / 60 min
- **Auto heart rate**: switch, interval, duration, start/end window
- **SpO2**: all-day monitoring + interval

Settings to apply: *Auto heart rate* ON, interval **1 min**, window **00:00 → 23:59** (battery cost is
real — the LC11S stays powered). Unknown: whether the Realtek firmware clamps the interval
internally; if the HR LED runs constantly while stored data stays sparse, that is the clamp.

**Custom firmware — the honest assessment**

- Chip is **RTL8763EWE**. `rtkconnectivity/RTL87x3E-Common-SDK` = Keil MDK + J-Link, EVB board configs
  only: no Aolon board, no panel init, no LC11S/STK8321 drivers, no KeepFit app layer.
- The UI is compiled C in the vendor image, not a theme — changing it means having the vendor source.
- Flashing a self-built image needs the `0xFEF5` SUOTA path to accept a non-vendor signature
  (`SERV_STATUS`/`MEM_DEV` exist to validate images). No public bypass known for Realtek wearables'
  SUOTA; OpenWearOTA's RTL876x flow comes from FitPro-family watches, not this KeepFit/Renesas flow.
- Physical route: open the case, SWD/UART pads, dump flash, iterate — needs SMD soldering + J-Link,
  and you own the display/PMIC/sensor bring-up afterwards. One mistake = brick.
- Conclusion: firmware as a hobby, not as a route to features. For features, the app layer is the way.

**Watch face customisation — yes, with limits**

- `0x34` wallpaper/watch-face transfer is already in the protocol → images/dials can be pushed by the
  app instead of the vendor cloud.
- Analog ↔ digital dial type: **yes** — that is the watch selecting a dial type, which the firmware
  supports (it is what JYouPro's dial market ships).
- Art, colours, fonts, wording style: **yes**, as image resources composed by the phone app.
- Analog hands ("arrow" hands): **yes if** the dial format is layered (hand sprites + background
  drawn by the firmware) rather than a flat picture — standard for these watches, not yet verified
  for this firmware.
- Free-form layout, new widgets, new data fields: **no** — positions and data bindings belong to the
  firmware's dial format.
- Still open: parsing the dial format itself. That needs the JYouPro 3.40.1 APK (an APK extractor on
  the phone gets it in one tap), because the Decompiled SDK copy in the workspace is missing the
  classes that build wallpaper packets.

