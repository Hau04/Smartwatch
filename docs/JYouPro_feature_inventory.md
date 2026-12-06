# JYouPro Reverse Engineering — Complete Feature Inventory (GTR Mini focus)

**Source APK:** `com.jaga.ibraceletplus.aigoband` v**3.40.1** (versionCode 640) — the exact
version identified in `JYouPro_reverse_engineering_report.md`. Decompiled with jadx 1.5.1
(5,789 classes), cross-checked against `com.jaga.ibraceletplus.keepfit` v3.19.7.
**Transport:** KeepFit service `000056ff-…`, write `000033f3`, notify `000033f4`,
20-byte packets, byte 0 = opcode (secondary `ffe5/ffe9` path also in SDK).

**Two-layer model:** a **66-bit capability bitmask** the watch reports (`0x20`) decides
which rows/cards exist; everything below is the full feature set JYouPro implements,
gated by those bits where noted.

---

## 1. App structure

4 tabs (`DupMainActivity`): **Home** (`FragmentMain`) · **Sport** (`FragmentSport`) ·
**Setting** (`FragmentSetting`) · **Me** (`FragmentPerson`).

---

## 2. WEATHER — phone → watch sync (bit 2, `FUNCTION_WEATHER`)

The app is a full weather client that pushes a multi-day forecast to the watch:

- **Sources:** OpenWeatherMap One Call (`api.openweathermap.org/data/2.5/onecall`,
  metric, by lat/lon) + **WAQI air-quality API** (`api.waqi.info/feed/geo:…`, token
  embedded in APK) for AQI/PM2.5.
- **Data model** (`Weather` Parcelable): `timestamp`, `DaytimeWeather`,
  `Eveningweather` (day/night condition codes), `lowestT`, `hightestT`, `airQuality`,
  `PM25`, `UV`, `AQI`, `CurT`. OWM condition codes are mapped to the watch's own
  code table (7=thunderstorm, 21/22=drizzle, 4=shower, 5=light rain, 6=rain,
  9/10/11=snow, 12=sleet, …).
- **Wire format — opcode `0x22` (34)**, one 20-byte packet **per day**:
  `[0]=0x22, [1]=day index, [2..5]=timestamp (u32), [6..7]=daytime code,
  [8..9]=evening code, [10]=low °C, [11]=high °C, [12]=air quality,
  [13..14]=PM25, [15]=UV, [16..17]=AQI, [18]=current °C`.
- **Refresh policy:** GPS location required (`startLocation()` via fused location
  client); **throttled to 30 min** (`lastSendTimestamp`, 1 800 000 ms); refreshes if
  user moved >2 km or cache older than 30 min; **cancelled during OTA mode**;
  cached as JSON in `SharedPreferences("WeatherInfo")`.
- **Watch can request weather:** watch→phone device-action **5** triggers a location
  fix + weather push (only if bit 2 set).

## 3. MUSIC — watch controls the phone (switch `P_ENABLE_MUSIC`)

- **Setting row:** Music switch on Setting tab (independent of capability bits —
  user toggle stored as `P_ENABLE_MUSIC`).
- **Watch → phone commands** (`onGetDeviceAction`): **16** = play/pause,
  **32** = next track, **64** = previous track, **68** = volume up,
  **69** = volume down.
- **Implementation:** `opMusic()` dispatches Android **media-button keycodes**
  (127 = play/pause toggle, 87 = next, 88 = previous, 86 = stop, 126 = play) to a
  whitelist of **~40 music apps** by package name: Spotify, YouTube Music, QQ Music,
  NetEase, KuGou, Kuwo, Xiami, Apple-adjacent, Samsung, Honor, Huawei, MIUI, Amazon
  Music, Yandex, Tidal, Deezer-likes, podcast apps (Ximalaya, Qingting), etc.
  `isMusicActive()` decides play vs pause.
- **Phone → watch volume mirror:** opcode **`0x49` (73)** carries
  `[curMusic, maxMusic, curCallVolume, maxCallVolume]`; sent on change and when the
  watch asks (`onGetPhoneVolume`).
- **Auto-play behavior:** when certain whitelisted apps start and no music is active,
  the app auto-resumes playback (package list `listMusicAppNeedAutoPlay`).
- Watch can also open the phone's music player (`android.intent.action.MUSIC_PLAYER`).

## 4. INCOMING / LIVE CALLS (bit 34 classic BT + call switch)

- **Phone → watch:** `PhoneStateListener`/`TelephonyCallback` →
  `sendPhoneCallState(state,…)` → opcode **`0x43` (67)** `[0x43, state, …]` — the
  watch shows caller ID / in-call UI. Notification type **0 = PHONE** also exists in
  the notify path.
- **Watch → phone:** device-action **8** = answer ringing call
  (`SysUtil.answerRinging`), **4** = end call (`SysUtil.endCall`).
- **Phone volume during call** mirrored with the same `0x49` packet.
- Classic-BT audio itself is a separate RFCOMM/HFP link (`connectBt`/`disconnectBt`
  in the SDK), not over `56ff`.

## 5. WATCH → PHONE command table (`onGetDeviceAction(int)`)

| Action | Meaning |
|---|---|
| 1 | **Find my phone** — plays `alarm.mp3` at max volume for 2 s |
| 2 | Camera **shutter** (while CameraActivity open → `takePicture()`) |
| 4 | End phone call |
| 5 | **Request weather** (triggers location + `0x22` push) |
| 8 | Answer ringing call |
| 16 / 32 / 64 | Music play-pause / next / previous |
| 65 | Open phone camera app (remote camera mode) |
| 66 | Close camera |
| 67 | Request time sync |
| 68 / 69 | Volume up / down |

## 6. NOTIFICATIONS phone → watch (opcode `0x12`, master switches: call/SMS/notify)

Complete type-ID table (from `KeepFitConstants` + `SampleBleService`):

| ID | App | ID | App | ID | App |
|---|---|---|---|---|---|
| 0 | Phone call | 10 | (reserved) | 19 | Viber |
| 1 | SMS | 11 | DingDing | 20 | Telegram |
| 2 | WeChat | 12 | WangWang | 21 | Outlook |
| 3 | QQ | 13 | Instagram | 22 | iOS Email |
| 4 | Facebook | 14 | LinkedIn | 23 | iOS Calendar |
| 5 | Skype | 15 | Snapchat | 24 | VKontakte |
| 6 | Twitter | 16 | Weibo | 25 | YouTube |
| 7 | WhatsApp | 17 | Tumblr | 26 | Pinterest |
| 8 | LINE | 18 | Nateon | 27 | TikTok |
| 9 | KakaoTalk | | | 28 | Gmail |

UI list shows: base 8 always; 11–17 need bit 19; 24/26/28 need bit 47;
18 needs bits 20+30; 19+20 need bits 20+33. 300 ms rate-limit between pushes.
Packetized as `0x12` multi-part (pack count / pack no / title / body).

## 7. FIND & ANTI-LOST

- **Find the watch** (phone→watch): Setting → "Device search" →
  `sendVibrationSignal(5)` → opcode **`0x04`**, byte1 = 0–10 duration.
- **Anti-lost** (switch `sLost`, bit 4): `setAntiLost(bool)` → opcode **`0x05`**
  (`0x85` = done) — watch beeps when phone goes out of range.

## 8. HEALTH features (Home tab + measurement modes)

- **Walk/steps:** pushed on connect via `0x03` (`onGetCurSportData` →
  timestamp/steps/distance/calories), live step callback `onGetSportSteps`,
  history via `0x10` (day-offset) + `0x11` sleep stream, sport records `0x25/0x13`.
- **Sleep:** history `0x11`; sleep **windows** set via `setSleepTime` → opcode
  `0x09` (noon + night start/end); detail page deep/light/wake chart.
- **Heart rate:** live on/off `0x14/0x15`; history `0x16` (day-offset);
  **auto-HR mode** `setAutoHeartMode` → `0x19` (interval + start/end time);
  **HR alert zone** `0x26`; HR test screen; min/avg/max display (bit 6).
- **Blood pressure:** mode `setBloodPressureMode` → `0x23`, result `0x24`
  (HR, systolic, diastolic, SpO₂, fatigue); **BP calibration** screen (bit 22).
- **SpO₂:** `setSpoMode`/`0x3e`, data `0x3f`; new mode bit 65 (3.40.1).
- **Body temperature:** `setTemperatureMode` (bit 10).
- **Stress/fatigue:** included in `0x24` sensor result.
- **ECG:** full suite — test, history, report, share, XT chest mode (bits 9/21),
  `setEcgMode`, `0x24`-adjacent streams, ECG audio/mp3 cues.
- **Step goal:** `setGoalStep` → `0x1a`.
- **Sport modes:** 113 sport-type strings; outdoor run with phone GPS +
  history/detail; WeChat Sports sync (bit 0); in-workout HR via
  `setHeartRateMode(bHeart, sportType, 0)`.

## 9. REMINDERS & SCHEDULES

- **Alarms:** list UI → `setAlarm()` → opcode **`0x0d`** (multiple alarms).
- **Sedentary:** `setIdleTime(period, startH/M, endH/M)` → opcode **`0x08`**.
- **Drink-water reminder:** `setReminder(..., type 1)` → opcode **`0x31`** (bit 20).
- **Medicine reminder:** `setReminder(..., type 2)` → `0x31` (bit 20).
- **Custom reminder:** same `0x31` path (bit 42).
- **Quiet/DND mode** (bit 55 hide): `QuiteModeActivity` — time window + enable
  vibrate + enable backlight + enable calling + short-video always →
  `setDeviceInfo()` → opcode **`0x1b`** (DeviceProfile).
- **Sleep period:** `0x09` (above).
- **Female health** (bit 32): menstruation/pregnancy trackers →
  `setFemaleReminder(...)` → opcode **`0x44`** (length + period).
- **Worship/prayer times:** `setWorshipInfo` + `onGetWorshipTimesData` callbacks
  exist (feature present in SDK; niche market build).

## 10. DEVICE MANAGEMENT (Setting tab)

- **Device card:** image, name, MAC, firmware version, last sync, battery %,
  **Unbind**, scan/search list (RSSI, signal bars, connect button).
- **12/24-hour:** `setHourFormat` → `0x1d` (gated by bit 3).
- **Power saving:** `setDeviceMode(2)` → opcode **`0x0e`**.
- **Restart watch:** `setDeviceMode(3)` → `0x0e`.
- **Reset watch:** `setDeviceMode(4)` → `0x0e`.
- **Raise-to-wake switch** (`sbHand`) + **screen-light time**
  (`SetScreenLightTime`) + **touch sensitivity** (`setTouchMode`) — SDK support
  confirmed; UI switch present on More-settings.
- **More settings:** Find device · Quiet mode · OTA · Restart · Reset · Sleep
  period · Heart-rate test · 12/24h · Anti-lost switch · WeChat Sports ·
  Short-video control · Power saving.
- **Language:** `setLanguage` → `0x21`; time `setDeviceTime` → `0x01`;
  user profile (age/sex/height/weight/stride/unit) → `0x02`;
  app-id handshake `0x48`; keepalive `0x3a`.

## 11. WATCH FACES & WALLPAPER (bits 25/26/31)

- **Dial Market:** cloud dial store (`getDialServerInfo`, thumbnails,
  `OtaDialActivity` download to watch, `getDeviceDial`/`setDeviceDialState`).
- **Custom wallpaper:** pick image → `translateBmpToBin` (adapts to watch
  color type / shape / width / height) → `OtaWallpaperActivity` pushes via
  `setDeviceWallpaperState` + file OTA; time-position/font-color overlays.
- **Firmware OTA:** `OtaActivity` (`getOtaInfo`/`startFileOta`) — the watch also
  exposes SUOTA (`0xFEF5`) for firmware transfer.

## 12. CONTACTS, E-CARD, SMS AUTO-REPLY (classic-BT features)

- **Contacts:** add/reorder favorites → `setContactInfo` + `setContactCrc`
  (checksum sync; bit 34 + 40 for multi-contact).
- **E-Card:** up to 10 QR codes (name + content) → `setECardInfoContent/Crc`
  (bit 45).
- **SMS auto-reply:** list of canned replies → `setSmsRspInfoContent/Crc`
  (bit 44).

## 13. CAMERA REMOTE

- Watch can open (action 65), shutter (action 2), close (camera action 66) the
  phone camera; phone can enable watch-side camera trigger → opcode `0x07`
  (`CMD_SET_CAMERA_MODE`); `CameraActivity` has accelerometer/magnetic framing
  sensors for the remote viewfinder.

## 14. SHORT-VIDEO CONTROL (bit 63)

- `ShortVideoActivity`: enable + "always on" switches; uses **g-sensor shake**
  (`setGSensorIndState`) so a wrist shake flips to the next short video
  (TikTok/YouTube) or turns pages.

## 15. AI / ChatGPT (bit 48) & VOICE

- SDK carries `setAiChatState`, `setAiCommandType`, `setAiConnectionMethod`,
  `setAiExtraAction`, `onGetChatgptAction`, `onGetAiAction`,
  `onRecvDeviceVoiceCommandConfirm`, offline speech recognition — the app's
  handlers are stubs in 3.40.1 (feature reserved, mostly region-locked builds).

## 16. DATA SYNC & DIAGNOSTICS

- Current sport `0x03` (auto on connect) · activity+sleep by day `0x10/0x11` ·
  HR history `0x16` · sport report `0x25` · multi-sport records
  (`onGetMultipleSportData`) · offline SpO₂/sensor pulls
  (`getOxygenOfflineData`, `getAdvSensorOfflineData`) · raw sensor stream
  (`openRawDataNotification`, `onGetRawData`) · GSensor data · RSSI ·
  battery `0x0b` · device info `0x0c` · factory test
  (`startFactoryTestMode`) · screen-light time / touch mode reads ·
  EQ info (`setEqInfo2`, for call audio) · Wi-Fi state helpers (watch Wi-Fi
  config in SDK) · Google Fit link (Me tab).

---

## 17. Capability bitmask → what shows on GTR Mini

Mechanism: on connect app writes **`0x20`**, watch answers `20 <b1>…<b8>…`,
bytes expanded **LSB-first** into 66 booleans (`DupMainActivity.onGetBandFunction`).

| Bit | Flag | Feature gated |
|---|---|---|
| 0 | WECHAT | WeChat Sports row |
| 2 | WEATHER | **weather sync (§2)** |
| 3 | TIME | 12/24h row |
| 4 | LOST | anti-lost switch |
| 5 | BLOOD | blood-pressure panel |
| 6 | HEART | heart-rate card |
| 9 | ECG | ECG suite |
| 10 | TEMPERATURE | temperature panel |
| 18 | HEART_AUTO_INTERVAL | auto-HR interval option |
| 19 | NOTIFY | notify app rows 11–17 |
| 20 | REMINDER | drink + medicine rows |
| 21 | ECG_XT | ECG chest-pattern test |
| 22 | BLOOD_ADJUST | BP calibration |
| 24 | SPORT | Exercise card |
| 25 | DIAL | Dial Market |
| 26 | WALLPAPER | wallpaper push |
| 28/29/30 | BLOOD_ONLY/OXYGEN/BOTH | SpO₂ vs BP layout; 30 also → Nateon |
| 31 | DIAL_CUSTOM | custom wallpaper |
| 32 | FEMALE_REMINDER | female health (Me tab) |
| 33 | (group) | +20 → Viber/Telegram rows |
| 34 | CLASSIC_BT | **calls (§4)** + contacts |
| 35 | VIBRATE | vibrate control |
| 40 | MORE_CONTACT | multi-contact (+34) |
| 41/43 | NEW_DISTANCE* | distance-unit variants |
| 42 | CUSTOM_ALARM | custom alarm row |
| 44 | SMS_AUTO_RSP | SMS auto-reply row |
| 45 | ECARD | E-Card row |
| 47 | NEW_NOTIFY | notify rows 24/26/28 |
| 48 | SHOW_CHATGPT | AI row (stub) |
| 49–55 | HIDE_CALL/SMS/NOTIFY/ALARM/SEDENTARY/FIND/QUIET | **inverted**: 1 = hide |
| 56 | SPORT_FROM_APP | app-initiated sport |
| 57 | HIDE_SETTINGMORE | hide More-settings block |
| 59–61 | BATTERY_*/SPORT_STEP | battery % display / sport steps |
| 62 | SHOW_MEASUREMENT | measurement entry |
| 63 | SHOW_SHORTVIDEO | **short-video shake control (§14)** |
| 65 | BLOODOXYGEN_NEW_MODE | new SpO₂ mode (3.40.1) |

Defaults absent = `"false"`: optional rows hidden, standard rows shown.

**GTR Mini expectation:** ungated core always visible (walk, sleep, battery,
device card, call/SMS/notify/alarm/sedentary/find/quiet, history charts, GPS run,
OTA screen). Hardware-advertised bits — heart (6), weather (2), SpO₂ (5/29/30),
dial market (25), classic-BT calling (34), reminders (20), custom alarm (42),
short-video (63 if g-sensor model) — are expected set; ECG (9) and temperature (10)
are not advertised for this model and likely clear.

**Exact bits of your unit (2-min optional read):** nRF Connect → connect → enable
notifications on `33f4` → write
`20 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00` to `33f3` →
read reply (starts `20`) → decode with this table.

## 18. RAISE-TO-WAKE — deep dive (can sensitivity be adjusted?)

**Short answer: JYouPro gives you an on/off switch only — there is no sensitivity
slider anywhere in the app. But the protocol has an unused knob we can expose.**

### What the app actually has

1. **Working toggle — inside Do Not Disturb screen** (`QuiteModeActivity`,
   `activity_quite_mode.xml`): switch labeled **"Lift wrist to wake up screen"**
   (`sbLight`, string `setting_light`). Stored as `alarm.snooze_repeat`, then sent as
   **byte 1 of opcode `0x1b`** (`enableLight`) together with the DND profile.
   Note: it lives inside the DND screen, not on the main Setting page.

2. **Dead switch — main Setting page + More settings**
   (`fragment_tabhost_setting.xml`, `activity_setting_more.xml`): a row with
   `icon_hand` and switch `sbHand` — but in 3.40.1 it has **no click/checked
   handler at all** and the row is `android:visibility="gone"`. Leftover UI;
   tapping it would do nothing even if shown.

### The hidden sensitivity knob (never exposed by any UI)

`DeviceProfile` carries two extra fields that the app **never sets** (always
defaults): `wearMode` and **`lightDegree` (default 4)**. The packet builder
(`BluetoothLeService.X()`, opcode `0x1b`) serializes them:

```
0x1b packet: [0]=0x1b [1]=lift-wake on/off [2]=vibrate [5]=DND on/off
             [6..9]=DND start/end h:m [10]=calling-off [11]=short-video
             [12]=wearMode          [13]=lightDegree → mapped:
             1→20, 2→40, 3→60, 4→80 (default), 5→100
```

`lightDegree` (byte 13, values **20/40/60/80/100**) is the only degree-style
parameter in the whole protocol — the prime candidate for raise-to-wake
sensitivity/brightness. JYouPro never calls `setLightDegree()`, so every device
runs at the default (4 → 80). Gadgetbridge's KeepFit driver also sends 0 there
with the comment `// light degree`.

### Other related hidden commands (also unwired in the app)

| Command | Opcode | Meaning | Exposed in app? |
|---|---|---|---|
| `SetScreenLightTime` | `0x78` sub 10, byte2 = seconds-ish | how long screen stays on after wake | **No** (SDK only) |
| `setTouchMode` | `0x78` sub 9, byte2 = mode | touch-screen sensitivity | **No** (SDK only) |
| `setGSensorIndState` | `0x78` sub 1 | g-sensor shake indicator | short-video only |
| `getDeviceSystemStateInfo` | `0x54` sub `WIND` | query device state block | read-back exists |

### What this means for your GTR Mini (large motion needed to wake)

- JYouPro **cannot** fix this — it only ships the on/off toggle.
- The watch firmware decides the gesture threshold; candidates to experiment
  with, in order of promise:
  1. **`0x1b` byte 13 `lightDegree`** — try 20 vs 100 and observe wake behavior
     (one 20-byte write, same packet you'd use to toggle lift-wake).
  2. **`0x78` sub 10 `SetScreenLightTime`** — won't change the gesture, but a
     longer on-time makes a successful wake more noticeable.
  3. Check the **watch's own on-device settings** — many RTL8763E firmwares have
     a gesture-sensitivity menu on the watch itself (not in the phone app).
- Our **Smartwatch app can expose all three** (lift-wake toggle + a 5-step
  `lightDegree` selector + screen-light-time) — something the vendor app never
  did. That is a concrete differentiator and a cheap experiment: a "Raise to
  wake" page with an on/off switch and sensitivity 1–5, writing `0x1b` on save.

---
*Generated 2026-12-06 from production APKs (3.40.1 primary, 3.19.7 cross-check);
no device contacted.*
