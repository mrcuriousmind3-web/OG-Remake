# OG Space Reverse Engineering Specification

Clean-room protocol & architecture specification derived from static analysis of the discontinued **OG Space** Android APK (`com.crrepa.band.og`).

## 1. Original APK Metadata

| Field | Value |
|---|---|
| App Name | `OG Space` |
| Package ID | `com.crrepa.band.og` |
| Version Name | `v1.0.0-2203-g1965bfdb3-dirty` |
| Version Code | `8630` |
| Compile SDK | `33` (Android 13) |
| Underlying BLE Stack | Crrepa / MoYoung (`com.crrepa.ble`, `MOYOUNG-V2` / `MOYOUNG-V3`) |
| Native Libraries | `libezip.so` (Sifli ezip), `libminilzo.so` (MiniLZO), `libRtkAesJni.so` (Realtek OTA) |
| Target Watch Tested | **OG Gravity** (`OG-QEQ3-2.0.8`, MAC `E4:39:96:52:48:DD`) |

### Removed Proprietary Bloat & Hardcoded Credentials
The original APK bundled Chinese crash/feedback/analytics SDKs (`com.tencent.bugly`, `com.alibaba.sdk.android.feedback`, `com.ut.mini`, `com.ta.utdid2`), encrypted vendor asset blobs (`assets/config.txt`, `assets/language.txt`), and a manifest Google Maps API key. **OG Remake** removes all tracking, analytics, and proprietary keys while implementing the pure open BLE protocol.

---

## 2. BLE GATT Service & Characteristic Map

| Service / Characteristic | UUID Pattern | Role |
|---|---|---|
| Crrepa Primary Service | `*feea*` (`0000feea-0000-1000-8000-00805f9b34fb`) | Main watch communication service |
| `FEE1` | `*fee1*` | Notify (Live steps / OTA / auxiliary) |
| `FEE2` | `*fee2*` | Write (Standard commands & wallpaper packets) |
| `FEE3` | `*fee3*` | Notify (Main `FE EA` response & reassembly stream) |
| `FEE5` / `FEE6` | `*fee5*` / `*fee6*` | Secondary write channels |
| `FEE7` / `FEE8` | `*fee7*` / `*fee8*` | ECG stream notifications |
| Device Information (`180A`) | `2A24` / `2A28` / `2A29` | Model, Software/Protocol Revision (`MOYOUNG-V2` / `V3`), Manufacturer |
| Battery (`180F`) | `2A19` | Read / Notify battery percentage |
| Heart Rate (`180D`) | `2A37` | Standard BLE HR / RRI notifications |
| CCCD | `00002902-0000-1000-8000-00805f9b34fb` | Enable notifications (`0x01, 0x00`) |

---

## 3. Wire Packet Framing (`Lx2/o0` & `Lu3/a`)

### Outgoing Packet (`Phone -> Watch`)
```
Byte 0    : 0xFE
Byte 1    : 0xEA
Byte 2    : 0x10 (if MTU == 20) else 0x20
Byte 3    : Total packet length (5 + payload.size)
Byte 4    : Command ID (cmd)
Byte 5..N : Payload bytes
```

### Incoming Packet Reassembly (`Watch -> Phone` on `FEE3`)
When a notification starts with `0xFE 0xEA`:
- If `byte[2] == 0x10`: `totalLen = byte[3] & 0xFF`
- Else (`0x20..0x2F`): `totalLen = ((byte[2] & 0x0F) shl 8) or (byte[3] & 0xFF)`
- Subsequent BLE notifications append until `buffer.size >= totalLen`.
- `cmd = buffer[4]`, `payload = buffer[5 until totalLen]`.

### Handshake Sequence
1. Connect GATT (`TRANSPORT_LE` on API 23+).
2. Discover services and sequentially enable CCCD notifications on `FEE3`, `2A37`, `FEE7`, `FEE8`, `FEE1`.
3. Query protocol version (`cmd = 0x5A, payload = [0x00]` or read `2A28`) -> returns `MOYOUNG-V2` or `MOYOUNG-V3`.
4. For `V2` / `V3`, call `requestMtu(512)` (effective chunk size `min(mtu, 255) - 3` aligned down to multiple of 4).
5. Sync time (`0x31`), query battery (`2A19`), firmware version (`0x2E`), watch face layout (`0x39`), and supported functions.

---

## 4. Command Reference Table

| Command ID | Direction | Feature | Payload Summary |
|---|---|---|---|
| `0x12` | Out | User Profile | `[heightCm, weightKg, age, gender]` |
| `0x16` / `0x26` | Out / In | Goal Steps | `BE_U32(steps)` / query goal steps |
| `0x17` / `0x27` | Out / In | Time Format | `[0 = 12h, 1 = 24h]` |
| `0x18` / `0x28` | Out / In | Quick View (Raise to Wake) | `[0 = off, 1 = on]` |
| `0x19` / `0x29` | Out / In | Active Watch Face | `[faceIndex]` |
| `0x1A` / `0x2A` | Out / In | Metric / Imperial | `[0 = Metric, 1 = Imperial]` |
| `0x1B` / `0x2B` | Out / In | Device Language | `[languageCode]` |
| `0x1D` / `0x2D` | Out / In | Sedentary Reminder | `[0 = off, 1 = on]` |
| `0x1F` / `0x2F` | Out / In | Timed HR Interval | `[intervalMin (0xFF = off)]` |
| `0x21` / `0x11` | Query / Set | Legacy Alarms | 8 bytes per alarm `[id, enable, repeat, hour, min, dateBE16, 0x00]` |
| `0x2E` | Query | Firmware Version | Returns version string |
| `0x31` | Out | Sync Time | `[BE_U32(localEpochSecAdjustedToGmt8), 0x08]` |
| `0x32` / `0x33` | Query / In | Sleep & Steps History | `0x32` = today sleep; `0x33` day index (`0..2` steps, `3..4` sleep) |
| `0x34` / `0x35` / `0x36` | Query / In | Heart Rate Curves | Continuous / 24-hour / Yesterday HR (`40..200` BPM valid) |
| `0x38` / `0x39` | Out / Query | Watch Face Layout | `[pos, topContent, bottomContent, BE_U16(RGB565), 32B MD5]` + screen dims at bytes `37..45` |
| `0x41` | Out | Push Notification | `[appType, utf8Bytes...]` |
| `0x43` | Out | Weather Sync | Temp, weather code, future forecast, UTF-16BE city |
| `0x44` | Out | Music Control | `[0x00=title / 0x01=lyrics / 0xFF=close, utf8Bytes...]` |
| `0x53` / `0x66` | Out | Camera View | `0x66` enter camera, `0x53 [0x0E]` exit camera |
| `0x61` | Out | Find Watch | Triggers watch vibration/ring |
| `0x62` | In / Out | Find Phone | Watch triggers phone ring/vibrate (`0x00` / `0xFF`) |
| `0x64` | In | Remote Shutter | Watch camera shutter trigger |
| `0x68` | Out / In | Heart Rate Measure | `[0x00=start, 0xFF=stop]` dynamic HR; live single HR |
| `0x69` | Out / In | Blood Pressure | `[0,0,0]` start, `[0xFF,0xFF,0xFF]` stop; returns `[state, sys, dia]` |
| `0x6B` | Out / In | Blood Oxygen (SpO2) | `[0x00]` start, `[0xFF]` stop; returns SpO2 `%` |
| `0x71` / `0x81` | Out / Query | Do Not Disturb | `[startH, startM, endH, endM]` |
| `0x72` / `0x82` | Out / Query | Quick View Period | `[startH, startM, endH, endM]` |
| `0x73` / `0x83` | Out / Query | Sedentary Period | `[period, steps, startH, endH]` |
| `0x77` / `0x87` | Out / Query | Drink Water Reminder | `[0x01, enable, startH, startM, count, period, cups]` |
| `0x7D` / `0x7F` | Out / Query | Display Timeout / Brightness | Brightness level byte (`0x7F`) |
| `0xB6` | Out / In | History Steps & Sleep | `[0x00, day]` steps, `[0x01, day]` REM sleep (`0=awake,1=light,2=deep,3=REM`) |
| `0xB7` | Out / In | Wallpaper Upload | `[0x00, 0x01, LE_U32(size)]` start, chunk requests, `[0x03/0x04]` CRC result |
| `0xB9` | Out / In | New Alarms & Goals | Sub-cmds `0x04` query alarms, `0x05` set/delete/clear alarms, `0x10` daily goals |

---

## 5. Sleep Ratio Decoding (`Lk3/c`)
Each sleep segment encodes a stage (`type`), start time, and end time:
- `0` -> **Awake**
- `1` -> **Light Sleep**
- `2` -> **Deep (Restful) Sleep**
- `3` -> **REM Sleep**

**OG Remake** calculates exact minute totals and **Sleep Ratio** percentages (`Deep %`, `Light %`, `REM %`, `Awake %`) alongside a visual stage timeline.

## 6. Custom Wallpaper RGB565 + CRC-16 (`Lv3/n`, `Ls3/a`, `com.crrepa.a0.b`)
- Each pixel is converted to 16-bit **RGB565**: `((R >> 3) shl 11) or ((G >> 2) shl 5) or (B >> 3)`.
- Transparent key protection: if `rgb565 == 0x0821`, increment to `0x0822`.
- RLE option: `[0x08, 0x21]` header followed by `(rgb565 BE16, runCount 1..255)` tuples when smaller than raw RGB565.
- CRC-16-CCITT nibble-swap checksum (`seed = 0xFFFF` or `0xFEEA` fallback for empty buffer) is verified at end of upload before sending `0xB7 [0x03]`.
