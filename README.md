# DeskTouchpad

Turn your Android phone's screen into a real laptop-style touchpad for **Android Desktop Mode** on an external monitor.

When opened, **DeskTouchpad** registers a genuine kernel-level virtual HID mouse via Linux `/dev/uhid`, giving you the native Android desktop mouse cursor, hover events, right-click context menus, drag-and-drop, and smooth two-finger scrolling—without needing an external Bluetooth mouse.

---

## Features

- **Real Virtual HID Mouse (`/dev/uhid`)**: Creates a 5-button, 16-bit relative X/Y, vertical & horizontal scroll HID mouse when the app opens and destroys it cleanly when closed.
- **No-Root Shizuku Support + Root Fallback**:
  - **Shizuku (Recommended, no root needed)**: Runs a `UserService` as ADB `shell` (UID 2000) to access `/dev/uhid` via Wireless Debugging.
  - **Root (`su`) Fallback**: Automatically falls back to `su` + `app_process` on rooted devices when Shizuku isn't running.
- **Laptop Touchpad Gestures**:
  - **1-finger drag**: Move pointer (with density normalization, sub-pixel accumulation, and velocity acceleration)
  - **1-finger tap**: Instant left click (zero latency)
  - **2-finger tap**: Right click
  - **2-finger drag**: Vertical & horizontal scrolling (natural or classic direction)
  - **3-finger tap**: Middle click
- **Dedicated Left / Right Click Button Bar**:
  - Ergonomic bottom buttons that work independently alongside the touchpad surface—hold **Left Click** with one thumb while sliding on the touchpad with another finger to drag windows or select text.
- **Desktop-Mode Friendly**:
  - Ignores mouse pointer events over the touchpad surface and Left/Right click bar so the cursor can freely pass onto the phone screen without triggering feedback loops
  - Detects when an external monitor is attached (`Desktop` badge)
  - Excludes Android's edge-back gesture over the touchpad area
  - Keeps the phone screen awake while the virtual mouse is active

---

## Setup (No Root — Shizuku)

1. Install and open **[Shizuku](https://shizuku.rikka.app/)** on your Android device.
2. Start Shizuku via **Wireless Debugging** (Developer Options → Wireless Debugging → Pair with Shizuku).
3. Plug your phone into your external monitor to enter **Android Desktop Mode**.
4. Open **DeskTouchpad** on your phone screen and tap **Allow Shizuku Access** when prompted.
5. The system mouse cursor appears immediately on your external monitor!

### Root Alternative
If your device is rooted (`su`), DeskTouchpad automatically falls back to root if Shizuku is not running, or you can select **Root** explicitly under **Settings → UHID Mouse Backend**.

---

## Architecture

See [SPEC.md](SPEC.md) for the full functional and technical specification (gestures, HID report layout, settings, Desktop Mode cursor handling, and CI/deployment details).

```
TouchpadView (raw MotionEvents) ─┐
                                  ├─► TouchpadGestureEngine (pure Kotlin state machine)
Bottom Left / Right Button Bar ───┘
                                  │
                                  ▼
                       MouseBackendManager (merges button masks, async IO)
                         ├── Shizuku: IUhidMouseService (AIDL) ─► UhidUserService ─┐
                         └── Root:    su + app_process ─────────► RootUhidBridge ──┤
                                                                                   ▼
                                                                          UhidMouseDevice
                                                                         (/dev/uhid kernel HID)
```

- Pure Kotlin (no NDK/C toolchain required) — `/dev/uhid` uses standard `open` / `read` / `write` / `close` syscalls via `android.system.Os`.
- Built with Kotlin, Jetpack Compose, Material 3, AIDL, and Shizuku `13.1.5`.

---

## Building from Source

Requires **JDK 17** and Android SDK (API 35).

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```

The debug APK is output to `app/build/outputs/apk/debug/app-debug.apk` (and is also built automatically on every push via GitHub Actions).

### Wireless Install from GitHub Actions

If `gh` and `adb` are installed, you can download and install the latest passing CI build directly onto your phone over Wireless Debugging:

```bash
# If already connected via adb:
./scripts/install-latest.sh --launch

# Or connect wirelessly and install in one step:
./scripts/install-latest.sh --connect <PHONE_IP>:<PORT> --launch
```

---

## License

MIT License — see [LICENSE](LICENSE).
