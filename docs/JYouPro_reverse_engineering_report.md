# JYouPro reverse-engineering report
## For: Aolon Huafit GTR Mini (RTL8763EWE) + JYouPro v3.40.1 (20261123.1)
Date: 2026-12-05

## 1. App identity (confirmed)
- Package: `com.jaga.ibraceletplus.aigoband`
- Developer: Keeprapid Dev / Shenzhen KeepRapid
- Your version: **3.40.1 (20261123.1)**
- Public mirrors list the same build: 3.40.1, 13.61 MB, dated 26–28 Nov 2026,
  SHA-256 `476bc8364c9b6e722f506e44ca5771964b9c20705950e61c8b14b5666a02cd82`,
  changelog only "Fixed bugs". This matches your installed version.
- Note: the public APK mirrors (APKPure / Uptodown / APKCombo) block automated
  downloads, so the exact 3.40.1 binary could not be pulled from this workspace.
  Analysis below is from (a) the KeepFit SDK binary extracted from a
  JYou-family app and decompiled here with CFR 0.152, cross-checked against
  (b) Gadgetbridge PR #5326 (KeepFit driver) and (c) PulseLoopAndroid
  (JRing/56ff driver), both of which were built by decompiling JYouPro 3.39.18.
  All three agree. To verify 3.40.1 byte-for-byte, upload the APK extracted
  from your phone (see §6).

## 2. BLE profile used by the KeepFit/JYouPro SDK
Decompiled from `com.sxr.sdk.ble.keepfit.service.BluetoothLeService` (SDK AAR):

| Role | UUID |
|---|---|
| Communication service | `000056ff-0000-1000-8000-00805f9b34fb` ("HJT ISSC" in SDK) |
| Write characteristic ("Transport") | `000033f3-0000-1000-8000-00805f9b34fb` |
| Notify/Read characteristic ("Receiver") | `000033f4-0000-1000-8000-00805f9b34fb` |
| OTA service (Renesas Dialog DA145xx rings only) | `0000fef5-0000-1000-8000-00805f9b34fb` (SUOTA) |
| Legacy constants also present in old SDK | `0000ffe5` service / `0000ffe9` characteristic (unused in current discovery logic) |

Important SDK behaviour: on service discovery it searches **all** characteristics
for `33f4` (read) and `33f3` (write), regardless of service UUID, and only
proceeds when both are found. So the reliable test for your watch is:
**does it expose 33f3 + 33f4 (usually under the 56ff service)?**

## 3. Packet format and commands
Commands are fixed 20-byte packets: byte 0 = opcode, byte 1+ = parameters.
Key opcodes (SDK + both open-source drivers agree):

| Opcode | Meaning |
|---|---|
| `0x01` | Set time/date |
| `0x02` | Set user profile (age/sex/height/weight) |
| `0x03` | Current sport/activity data (device pushes automatically on connect) |
| `0x04` | Find device / vibration signal |
| `0x05` | Anti-lost trigger (`0x85` = done) |
| `0x0b` | Get battery (`0x8b` = error) |
| `0x0c` | Get device info / status (`0x8c` = error) |
| `0x0d` | Set alarm |
| `0x0e` / `0x1b` | Device mode / settings (vibrate, light, quiet hours) |
| `0x10` | Activity + sleep history for ONE day — **byte 1 is a day OFFSET (0=today, 1=yesterday…)**, not a count. Replies: `0x10` steps + `0x11` sleep stream |
| `0x12` | Alert/notification push (byte 1 = app type id, e.g. SMS=1, WhatsApp=7, Telegram=20, Gmail=28) |
| `0x13` / `0x25` | Sport report result / trigger |
| `0x14` / `0x15` | Live heart-rate on/off |
| `0x16` | Heart-rate history for one day (byte 1 = day offset, same as 0x10) |
| `0x19` | Auto heart-rate measurement interval |
| `0x1a` | Step goal |
| `0x1d` | Hour format 12/24 |
| `0x20` | Query capability bitmask ("band function") — which sensors/history the device supports |
| `0x21` | Language/locale |
| `0x22` | Weather data push |
| `0x23` / `0x24` | Combined sensor measurement (mode 1 = blood pressure, mode 2 = SpO2) → result `0x24` (HR, systolic, diastolic, SpO2, stress/fatigue…) |
| `0x26` | Heart-rate alert zone |
| `0x31` | Reminders (drink water, medicine, custom) |
| `0x34` | Get wallpaper/watchface |
| `0x3a` | Keepalive ping/pong |
| `0x3e` / `0x3f` | SpO2 toggle / data (older path) |
| `0x44` | Menstrual cycle settings |
| `0x48` | Set app ID — **important:** device binds to the connecting app's ID and may stay mute until this is sent after being claimed by the vendor app |

## 4. What open-source support exists today
- **Gadgetbridge PR #5326** (Draft, `giri/feature/add-keepfit`): implements
  KeepFit steps, HR (live + history), sleep, SpO2, stress, battery, device info,
  notifications, weather, music control, camera remote, find phone.
  Coordinators exist only for: **SR08/SR16 rings, Colmi SR1 (`Smart_Ring_01_xx`),
  Z10 band**. No GTR Mini / watch coordinator yet. Watch wallpaper is explicitly omitted.
- **PulseLoopAndroid**: ring-focused (56ff/JRing + Colmi QRing). Same UUIDs/commands
  as above — good protocol reference, not a watch app.
- **Stable Gadgetbridge**: only the old `JYou Y5` (different, older "JYou" app). Not JYouPro.

## 5. What this means for your GTR Mini
- Your watch chip is Realtek RTL8763EWE with Bluetooth calling; most tested
  KeepFit devices are Renesas-based rings/bands. Chip difference alone does not
  decide compatibility — the protocol is defined by the app/firmware, and makers
  often implement the same 56ff protocol across chips.
- **If your watch exposes 56ff + 33f3/33f4:** adding a Gadgetbridge coordinator
  matching its advertised Bluetooth name to the KeepFit driver should give you
  steps/HR/sleep/SpO2/battery/notifications/weather/music in Gadgetbridge.
  Bluetooth *calling* audio is a separate classic-Bluetooth connection and would
  not be handled by that driver at first. Watchfaces/firmware OTA also not covered.
- **If your watch uses a different service** (e.g. only `ffe5/ffe9` or a
  Realtek-specific profile): a new driver would be needed, based on decompiling
  the exact 3.40.1 APK.
- Privacy note: Gadgetbridge PR notes the vendor apps talk to the Keeprapid
  cloud without TLS encryption — a local-only app avoids that.

## 6. Next step — one of these two (your choice)
A) **Quick BLE test (2 min):** in nRF Connect or BLE Radar (Location ON,
   Nearby-devices permission granted, JYouPro force-stopped, watch forgotten
   in Bluetooth settings and screen awake), scan and search the list/services
   for **`56ff`** or **`33f3`**. Screenshot the result (blur MAC address).
B) **Upload the exact APK:** install a free "APK Extractor" app, extract
   JYouPro (~13.6 MB, in `ExtractedApks/`), and attach the .apk file here.
   I will decompile 3.40.1 itself (jadx/CFR), list every BLE UUID, SDK class
   and device-name pattern it contains, and confirm which driver your watch needs.

Either result lets me tell you definitively whether the Gadgetbridge KeepFit
test build will work on your GTR Mini, or what code needs to be written.

## 7. Live advertisement captured 2026-12-05 (nRF Connect screenshot)
- Name: `Huafit GTR Mini`, RSSI -41 dBm (close = user's watch), NOT BONDED
- Device type: CLASSIC and LE (dual-mode: BLE data + Classic BT audio for calls)
- Advertising type: Legacy, LE General Discoverable
- Advertised 16-bit service UUIDs: **0xFEF5 only**
  - 0xFEF5 is the Dialog/Renesas SUOTA (Software Update Over The Air) service UUID.
  - Advertising only FEF5 does NOT prove the data service is absent: legacy
    advertisements have limited space and many devices advertise only one UUID.
    Full GATT table after connecting is the definitive test (look for 56ff/33f3/33f4).
- Manufacturer data: Company ID 0x594A (reserved), payload contains the device MAC
  followed by `640037001C00` (device-type related bytes, TBD)
- Service Data: UUID 0x3802, data = device MAC
- Other devices in same scan (ignore): `ZL02CPRO` -91 dBm, `Huafit Foomlite` -81 dBm
  (far away / other units, same brand family)

Next: CONNECT in nRF Connect and screenshot CLIENT tab (all GATT services).

---

## 8. HARDWARE CONFIRMED (2026-12-05, nRF Connect CLIENT tab)

Full GATT table of **Huafit GTR Mini** read after a successful connect (`-41 dBm`, NOT BONDED,
`CONNECTED`). MAC-redaction: the device's MAC has been left out on purpose.

### 8.1 Services found

| # | Service | Type | Characteristics | Properties |
|---|---------|------|-----------------|------------|
| 1 | **`0x56FF`** | PRIMARY | **`0x33F4`** | **NOTIFY** + CCCD `0x2902` |
|   |  |  | **`0x33F3`** | **WRITE** |
| 2 | `0xFEF5` | PRIMARY | `5f78df94-798c-46f5-990a-b3eb6a065c88` | NOTIFY + CCCD `0x2902` |
|   |  |  | `8082caa8-41a6-4021-91c6-56f9b954cc34` | READ, WRITE |
|   |  |  | `724249f0-5ec3-4b5f-8804-42345af08651` | READ, WRITE |
|   |  |  | `6c53db25-47a1-45fe-a022-7c92fb334fd4` | READ |
|   |  |  | `9d84b9a3-000c-49d8-9183-855b673fda31` | READ, WRITE |
|   |  |  | `457871e8-d516-4ca1-9116-57d0b17b9cb2` | READ, WRITE, WRITE NO RESPONSE |
|   |  |  | `64b4e8b5-0de5-401b-a21d-acc8db3b913a` | READ |
|   |  |  | `42c3dfdd-77be-4d9c-8454-8f875267fb3b` | READ |
|   |  |  | `b7de1eea-823d-43bb-a3af-c4903dfce23c` | READ |

(The screenshots show these as several small service blocks; SUOTA characterics are grouped in the
vendor SDK as MEM_DEV `8082caa8`, GPIO_MAP `724249f0`, MEM_INFO `6c53db25`, PATCH_LEN `9d84b9a3`,
PATCH_DATA `457871e8`, SERV_STATUS `5f78df94` — consistent with the eight 128-bit UUIDs above.)

### 8.2 Conclusions (these replace the earlier "unconfirmed" caveats)

1. **The watch is a KeepFit-protocol device.** `56ff` + `33f3`/`33f4` is exactly the transport the
   JYouPro SDK's `BluetoothLeService.a(List<BluetoothGattService>)` looks for, matching by UUID
   string anywhere in the GATT table (both are required); here it is present.
2. **`0xFEF5` is not a mystery service** — it is the same SUOTA OTA block contained in the JYouPro
   SDK for Renesas DA145xx-based accessories. Its presence in advertising was a red herring: the
   watch does expose `56ff` after connect (legacy advertising simply had no space for it).
3. **No APK decompilation was necessary** to establish protocol compatibility. The remaining open
   question was only driver coverage, not protocol identity.
4. Consequences for support:
   - Reusable driver: Gadgetbridge `KeepFitDeviceSupport` (PR !5326, still an unmerged draft).
   - Device-specific work needed: only name matching + capability flags ⇒ a ~40-line coordinator.
   - Not covered by KeepFit over BLE: **Bluetooth calling audio** (Classic BT link), watch faces,
     firmware/OTA implementation.

### 8.3 Deliverable produced from this finding

- `deliverables/Gadgetbridge-keepfit-HuafitGTRMini-debug.apk` — patched Gadgetbridge 0.88.0
  (branch `feature/add-keepfit`), built 2026-12-05, SHA-256
  `a524a528a0567b759b2d2eb4068d62f04585132554bd62fee8f5150e98be5909`
- `deliverables/huafit_gtr_mini.patch` — the 3-file source change (`HuafitGtrMiniCoordinator.java`,
  `DeviceType.java`, `strings.xml`)
- `deliverables/README_Gadgetbridge_HuafitGTRMini.md` — install/test instructions, expected feature
  coverage, and how to get it merged upstream

### 8.4 Still to verify on-device

- Whether the `0x48` app-ID handshake suffices (watch may require pairing key per firmware)
- Which history queries answer (`0x10` day-offset limit 0–27, `0x16` HR header `0xF0`/terminator `0xFF`)
- Whether the realtek watch firmware wants `0x22` weather / `0x20` capability mask differently from rings

---

## 9. First on-device test (Gadgetbridge v1) — dual-mode pitfall found

Attached log `gadgetbridge.log` (23:01–23:04, Android 11 / SDK 30) shows:

```
Using device candidate Huafit GTR Mini: 02:42:4B:77:F9:2F with coordinator class ...HuafitGtrMiniCoordinator
BtLEQueue(1) - Attempting to connect to Huafit GTR Mini
BtLEQueue(1) - Timed out connecting to GATT for Huafit GTR Mini
BtLEQueue(1) - unhealthy disconnect 02:42:4B:77:F9:2F GATT_CONNECTION_TIMEOUT
BondingUtil  - Bonding failed immediately! Huafit GTR Mini (02:42:4B:77:F9:2F) 1
BondingUtil  - BluetoothClass: 240704
```

### 9.1 Two Bluetooth addresses — the watch is dual-mode, not "one device"

| Address | Seen as | Advertised UUIDs | Role |
|---|---|---|---|
| `…77:F9:7A` | BLE scan, `Huafit GTR Mini`, RSSI -46 | `0000fef5` | **LE radio — carries the `56ff` KeepFit GATT** |
| `…77:F9:2F` | pre-added from bond cache + SDP | `0000111e` (Handsfree), `00000000` | **Classic BR/EDR radio — call audio only, no GATT server** |

Gadgetbridge sorts candidates by MAC, so the Classic address `…2F` was listed first and got
connected **over LE** → guaranteed `GATT_CONNECTION_TIMEOUT`. The nRF Connect session earlier
worked because it targeted `…7A` (the entry advertising `0xFEF5`).

**Design rule for this device (and probably the whole RTL8763EWE/JYouPro family):**
only accept a candidate that advertises at least one BLE service UUID; reject SDP-only / bond
cache entries. Applied in `HuafitGtrMiniCoordinator.supports(GBDeviceCandidate)`.

### 9.2 The watch refuses SMP bonding

`createBond()` returns true but the bond fails (`BOND_BONDING → BOND_NONE`, status 1);
`BluetoothClass 240704` = `0x240704`: audio/video → wearable headset → *earbuds* (the Classic
side is deliberately presented as a headset, phones pair with it for call audio only).
Since the full GATT table was read while `NOT BONDED`, KeepFit requires **no** bond:
`getBondingStyle()` must be `BONDING_STYLE_LAZY`, and the existing Classic bond must not be
removed (`suggestUnbindBeforePair()` = false).

### 9.3 Consequences for other users of this platform

Any JYouPro/KeepFit watch that also does BT calling will hit the same two traps. A generic fix
upstream would be: when several candidates share a device name and at least one has BLE service
UUIDs, drop the ones without. The patch in `deliverables/huafit_gtr_mini.patch` is a per-device
implementation of exactly that rule.
