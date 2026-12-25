# DeskTouchpad — Functional & Technical Specification

> **Package:** `com.desktouchpad`  
> **Platform:** Android 10+ (`minSdk = 29`, `targetSdk = 35`, `compileSdk = 35`)  
> **Stack:** Kotlin, Jetpack Compose (Material 3), AIDL, Shizuku `13.1.5`, Linux `/dev/uhid` (pure Kotlin, no NDK)

---

## 1. Purpose & Scope

**DeskTouchpad** turns an Android phone's touchscreen into a laptop-style touchpad for controlling **Android Desktop Mode** on an external display.

When opened, the app creates a genuine OS-level virtual HID mouse via Linux `/dev/uhid`, exposing a native system cursor, hover events, left/right/middle clicks, drag-and-drop, and two-finger vertical/horizontal scrolling. When closed or backgrounded, the app releases all pressed buttons and destroys the virtual mouse device cleanly.

### Intentional Simplifications
- **No tap-and-drag gesture:** Single-finger taps fire immediately (`0 ms` delay) on lift rather than waiting on a double-tap disambiguation timer. Dragging is performed by holding the dedicated bottom **Left Click** button while sliding with another finger.
- **No display cursor locking:** The OS mouse pointer is free to cross between the external desktop monitor and the phone screen; mouse input events over DeskTouchpad's own window are swallowed so the cursor cannot interact with the touchpad UI or create feedback loops.

---

## 2. Virtual HID Mouse Backend (`/dev/uhid`)

### 2.1 Kernel HID Device Profile
DeskTouchpad opens `/dev/uhid` via `android.system.Os` (no native C/NDK binaries) and registers a virtual mouse using `UHID_CREATE2` (`BUS_VIRTUAL`, device name `"DeskTouchpad Virtual Mouse"`). A daemon thread drains kernel UHID events until close.

Each `UHID_INPUT2` event carries a **7-byte HID input report**:

| Byte(s) | Field | Type / Range | Notes |
| :--- | :--- | :--- | :--- |
| `0` | Buttons | 5-bit bitmask (`0x00`–`0x1F`) + 3 padding bits | Bit 0: Left, Bit 1: Right, Bit 2: Middle, Bit 3: Back, Bit 4: Forward |
| `1..2` | Relative X | `int16` little-endian (`-32767`..`32767`) | Horizontal cursor delta |
| `3..4` | Relative Y | `int16` little-endian (`-32767`..`32767`) | Vertical cursor delta |
| `5` | Vertical Wheel | `int8` (`-127`..`127`) | `+` scrolls viewport up, `-` scrolls viewport down |
| `6` | Horizontal Pan (`AC Pan`) | `int8` (`-127`..`127`) | `+` pans viewport right, `-` pans viewport left |

### 2.2 Privilege Backends
Because standard Android apps cannot open `/dev/uhid`, DeskTouchpad supports two backends managed by `MouseBackendManager`:

| Backend | Privilege Mechanism | IPC / Transport | Notes |
| :--- | :--- | :--- | :--- |
| **Shizuku** *(Primary, no root)* | Shizuku `UserService` (`UhidUserService`) running as ADB `shell` (UID 2000, member of `uhid` group) via Wireless Debugging | Binder AIDL (`IUhidMouseService`) | Recommended for stock Android devices |
| **Root** *(Fallback)* | `su -c "CLASSPATH=<apk> app_process /system/bin com.desktouchpad.uhid.RootUhidBridge"` | Compact 8-byte binary frames over `stdin` (`0x01` report, `0x02` close) | Automatically closes `/dev/uhid` and exits on `EOF` |

**Backend selection (`BackendPreference`):**
- **Auto** *(default)*: Attempts Shizuku first. If Shizuku is running without permission, prompts the user to grant permission. If Shizuku is unavailable or fails, falls back to Root.
- **Shizuku only**: Connects exclusively via Shizuku.
- **Root only**: Connects exclusively via `su`.

### 2.3 Device Lifecycle
- **`MainActivity.onStart()`:** Automatically connects to the configured backend and creates the virtual mouse device.
- **`MainActivity.onStop()`:** Releases all held mouse buttons (sends an all-zero report), writes `UHID_DESTROY`, closes `/dev/uhid`, and unbinds/terminates the backend helper.
- **`MainActivity.onDestroy()`:** Unregisters Shizuku and `DisplayManager` listeners and shuts down the background I/O executor.
- **Configuration changes (`orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden`):** Handled in-place so rotating the phone does not tear down the active virtual mouse.
- All HID writes are serialized on a single background thread (`uhid-io`) so Binder/pipe I/O never blocks the UI thread.

---

## 3. Touchpad Input & Gestures

Touch input is captured by the native Compose touchpad `Canvas` (`Modifier.pointerInput`, which isolates sibling pointers cleanly from the Left/Right click buttons via Compose's `HitPathTracker`) and processed by the pure-Kotlin `TouchpadGestureEngine` state machine.

### 3.1 Supported Gestures

| Gesture | Action | Rules / Thresholds |
| :--- | :--- | :--- |
| **1-finger drag** | Move mouse pointer | Starts once travel exceeds `8 dp` slop (`TAP_SLOP_DP`) |
| **1-finger tap** | Left click (instant) | Max 1 finger, travel `< 8 dp`, duration `≤ 200 ms` (`TAP_TIMEOUT_MS`); requires `Tap to Click` enabled |
| **2-finger tap** | Right click | Max 2 fingers, travel `< 8 dp`, duration `≤ 260 ms` (`TWO_FINGER_TAP_TIMEOUT_MS`); requires `Tap to Click` enabled |
| **3-finger tap** | Middle click | Max 3 fingers, travel `< 8 dp`, duration `≤ 260 ms`; requires `Tap to Click` enabled |
| **2-finger drag** | Vertical & horizontal scroll | Starts once either finger exceeds `8 dp` slop (`SCROLL_SLOP_DP`), or immediately when a second finger lands during 1-finger movement |
| **Hold Left Click + 1-finger drag** | Click-and-drag (windows, text, files) | Independent multi-touch between the bottom button bar and the touchpad surface |

### 3.2 Pointer Motion & Acceleration
- Pixel deltas are normalized by display density (`dp = px / density`) and scaled by `pointerSensitivity × 1.6`.
- **Pointer acceleration** *(enabled by default)*: Computes instantaneous finger speed (`dp/s`, `dt` clamped to `[2 ms, 100 ms]`). Below `60 dp/s`, multiplier is `1.0x`; ramps linearly up to `2.6x` at `900 dp/s`.
- **Sub-pixel accumulation:** Fractional remainders (`residualX`, `residualY`) are retained across frames so slow, precise movements are never lost to integer truncation.

### 3.3 Two-Finger Scrolling
- Computes the average `(dx, dy)` delta across active pointers.
- **Axis stabilization:** When movement along one axis exceeds `1.6×` the other axis, the minor axis is zeroed for that frame to prevent diagonal drift.
- **Natural scrolling** *(enabled by default)*:
  - Fingers sliding down → positive vertical wheel (viewport up / content down).
  - Fingers sliding left → positive horizontal pan (viewport right / content left).
  - Toggling **Natural Scrolling** off inverts both axes to match classic mouse wheel direction.
- **Lift protection:** When lifting one finger out of a 2-finger scroll, remaining movement is ignored (`IGNORE_UNTIL_UP`) until all fingers lift so the cursor never jumps unexpectedly.

### 3.4 Configurable Click Button Bar (Dockable & Resizable)
- **Dock Positions (`ClickBarPosition`):** `Bottom` (horizontal L/R split), `Left` (vertical L-top / R-bottom stack), `Right` (vertical L-top / R-bottom stack), or `Hidden` (100% touchpad area).
- **Orientation-Specific Defaults:** Saved independently for Portrait (`Bottom` by default) and Landscape (`Left` by default, giving full vertical height to the touchpad in landscape).
- **Adjustable Size & Dead-Zone Gap:** Configurable thickness (`44`–`140 dp` height when docked Bottom, `56`–`160 dp` width when docked Left/Right) and a non-interactive dead-zone gap (`0`–`28 dp`, default `10 dp`) separating the touchpad surface from the click buttons.
- Press fires immediately on finger down (`changedToDownIgnoreConsumed`) and tracks that specific `PointerId` until it lifts (or disposes via `try/finally`), so Left/Right Click stays reliably held during window drags even if your thumb shifts slightly.
- `MouseBackendManager` merges `barButtons or gestureButtons` under a lock so holding **Left Click** (or **Right Click**) while moving or scrolling on the touchpad keeps the button bitmask active in every HID report.

---

## 4. Android Desktop Mode & Multi-Display Features

### 4.1 External Display Detection
- `MainActivity` registers a `DisplayManager.DisplayListener` and tracks `displayManager.displays.size > 1`.
- Highlights the **"To Desktop"** header control when an external display is attached.

### 4.2 Auto-Jump & 1-Tap "To Desktop" Cursor Warp
On Android 16, newly created `/dev/uhid` mice spawn on Display 0 (the phone screen), and `InputDispatcher` inside `system_server` drops simultaneous `SOURCE_TOUCHSCREEN` moves on Display 0 whenever `SOURCE_MOUSE` hovers over Display 0 windows. To keep the cursor smoothly on the Desktop monitor:

- **Auto-Jump on Connect:** When `ConnectionState` becomes `Connected` while an external display is attached (or when an external display is plugged in while already connected) and `Auto-Jump Cursor to Desktop` is enabled, DeskTouchpad waits `350 ms` for `InputReader` to register the new mouse and sends a smooth burst (`14` steps × `240 px`, `8 ms` apart = `3360 px` total) across the display boundary onto the Desktop monitor while no finger is touching the phone screen.
- **1-Tap "To Desktop" Button:** Always available in the top status bar while connected. Waits `180 ms` after tap release so the phone screen has no active touch, then sends the same warp burst to move the cursor back onto the Desktop display.
- **Direction Detection (`DesktopDirection`):**
  - `AUTO` *(default)*: Parses `displayId(0):AdjacentDisplays: [...]` from Android 16's `DisplayTopologyGraph` (`dumpsys input`) via `UhidUserService` / Root (`DisplayTopologyParser`), falling back to `RIGHT` if unavailable.
  - Manual overrides: `RIGHT`, `LEFT`, `TOP`, `BOTTOM`.

### 4.3 Self-Interaction Protection & Ergonomics
- **Mouse event filtering:**
  - `MainActivity.dispatchGenericMotionEvent()` and `MainActivity.dispatchTouchEvent()` swallow all events matching `SOURCE_MOUSE`, `SOURCE_MOUSE_RELATIVE`, or `TOOL_TYPE_MOUSE` (`MouseEventFilter`) before they reach `AndroidComposeView`.
  - Both the touchpad `pointerInput` surface and `TouchpadClickButton` also filter out `PointerType.Mouse` as defense-in-depth.
- **Edge-gesture exclusion:** The touchpad surface applies `Modifier.systemGestureExclusion()` (API 29+) so swiping near screen edges does not trigger Android's Back gesture.
- **Desktop Focus Preservation (`FLAG_NOT_FOCUSABLE`, focus-handoff aware):** When `Keep Desktop Focus` is enabled, the virtual mouse is `Connected`, an external display is attached, Settings is closed, and `MainActivity` has handed window focus over to the external Desktop display (`onWindowFocusChanged(false)` while still resumed), `MainActivity` applies `WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE`. While DeskTouchpad itself owns focus (`onResume` / `onTopResumedActivityChanged(true)`), `FLAG_NOT_FOCUSABLE` stays cleared to avoid `InputDispatcher` `NO_WINDOW` ANRs. Touch input continues normally on the phone screen without stealing popup or keyboard focus from the Desktop monitor.
- **Orientation Lock (`OrientationLock`):** Independently locks `MainActivity.requestedOrientation` to `Auto` (`SCREEN_ORIENTATION_UNSPECIFIED`), `Portrait`, `Landscape`, or `Landscape (180°)` (`SCREEN_ORIENTATION_REVERSE_LANDSCAPE`) without restarting the activity or disconnecting `/dev/uhid`.
- **Immersive Full-Screen Mode (`ImmersiveMode`):** Hides Android status and navigation bars (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`) while respecting display cutouts (`WindowInsets.displayCutout`). Configurable as `Landscape` *(default)*, `Always`, or `Off`.
- **Keep Screen Awake:** Dynamically applies `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` whenever `Keep Screen Awake` is enabled and the virtual mouse is `Connected`.

---

## 5. User Interface & Settings

### 5.1 Main Screen Layout & Themes
Edge-to-edge Material 3 layout (`DeskTouchpadTheme`) supporting **3 selectable themes** (`AppTheme`):
- **Midnight** *(default)*: Dark slate/navy palette with subtle dot grid and soft blue touch rings.
- **Retro Beige**: Light theme inspired by classic 1990s beige/off-white desktop computer mice—warm putty/off-white surfaces, molded plastic bevel highlights, tighter vintage corner radii, matte stipple texture, DOS-style terminal typography (`VT323`, SIL OFL 1.1), retro teal-slate accent, and dark Android system bar icons.
- **Salmon**: Dark and light salmon (`#3A1D1C` / `#562B28` / `#E9967A` DarkSalmon / `#FFA07A` LightSalmon) palette with overlapping salmon-scale touchpad texture, subtle centered salmon silhouette watermark, and double water-ripple touch rings.

The main screen maximizes usable touchpad area:
1. **Main Touchpad Surface** (extends full height to the top edge of the screen):
   - Subtle tactile dot grid with touch-contact indicator rings for active fingers.
   - **Collapsible Floating Corner Header Pill** anchored in the top-right corner of the touchpad (or top-left when the click bar is docked on the Right):
     - **Collapsed** *(default in landscape)*: Compact status dot + expand chevron (~`32 dp` tall), keeping the entire top edge pure touchpad.
     - **Expanded**: Adds 1-tap **"To Desktop"** pill (highlighted when an external monitor is attached) and **Settings** icon button.
     - **Disconnect / Reconnect protection:** No bare single-tap Disconnect button on the main screen—disconnect/reconnect is triggered by **long-pressing the status dot** (with haptic confirmation) or from the **Virtual Mouse** control inside Settings.
   - Subtle bottom gesture hint when connected.
   - Contextual **Connection Overlay Card** when not connected (`Connecting`, `ShizukuPermissionRequired`, `Error`, `Disconnected`).
2. **Dockable Click Button Bar:** Horizontal (`Bottom`) or vertical (`Left` / `Right`) **Left Click** and **Right Click** buttons separated by the configurable dead-zone gap, or `Hidden` for 100% touchpad area.

### 5.2 Persisted Settings (`SharedPreferences`: `desk_touchpad_prefs`)

| Setting | Type | Default | Range / Options |
| :--- | :--- | :--- | :--- |
| Theme | `Enum` | `MIDNIGHT` | `Midnight`, `Retro Beige`, `Salmon` |
| Orientation Lock | `Enum` | `AUTO` | `Auto`, `Portrait`, `Landscape`, `Landscape (180°)` |
| Immersive Full-Screen | `Enum` | `LANDSCAPE` | `Landscape`, `Always`, `Off` |
| Landscape Click Bar Position | `Enum` | `LEFT` | `Bottom`, `Left`, `Right`, `Hidden` |
| Portrait Click Bar Position | `Enum` | `BOTTOM` | `Bottom`, `Left`, `Right`, `Hidden` |
| Bottom Click Bar Height | `Float` | `84 dp` | `44 dp` – `140 dp` |
| Side Click Bar Width | `Float` | `96 dp` | `56 dp` – `160 dp` |
| Click Bar Dead-Zone Gap | `Float` | `10 dp` | `0 dp` – `28 dp` |
| Pointer Sensitivity | `Float` | `1.8x` | `0.5x` – `4.5x` |
| Pointer Acceleration | `Boolean` | `true` | On / Off |
| Two-Finger Scroll Speed | `Float` | `1.2x` | `0.4x` – `3.5x` |
| Natural Scrolling | `Boolean` | `true` | On / Off |
| Tap to Click | `Boolean` | `true` | On / Off (1/2/3-finger tap) |
| Haptic Feedback | `Boolean` | `true` | On / Off |
| Keep Screen Awake | `Boolean` | `true` | On / Off |
| Auto-Jump Cursor to Desktop | `Boolean` | `true` | On / Off |
| Keep Desktop Focus | `Boolean` | `true` | On / Off |
| Desktop Monitor Position | `Enum` | `AUTO` | `Auto`, `Right`, `Left`, `Top`, `Bottom` |
| UHID Mouse Backend | `Enum` | `AUTO` | `Auto`, `Shizuku`, `Root` |

The bottom of the Settings sheet displays the installed build version and commit SHA (`DeskTouchpad v<versionName>`, e.g., `0.1.0-<sha>`).

---

## 6. Build, Testing & Deployment

### 6.1 Unit Test Suites (`./gradlew testDebugUnitTest`)
- `HidMouseDescriptorTest` — Verifies `UHID_CREATE2`, `UHID_INPUT2`, and `UHID_DESTROY` binary struct layouts, HID report clamping, and safe name truncation.
- `TouchpadGestureEngineTest` — Verifies single-finger movement, instant tap-to-click, quick double-tap, 2-finger right-click, 3-finger middle-click, and 2-finger natural vertical scrolling.
- `DisplayTopologyParserTest` — Verifies parsing of `LEFT`, `TOP`, `RIGHT`, `BOTTOM`, and empty `AdjacentDisplays` entries from Android 16 `dumpsys input`.

### 6.2 GitHub Actions CI & Signing (`.github/workflows/android-ci.yml`)
- Runs on every push/PR to `main` and supports manual `workflow_dispatch`.
- Executes `./gradlew testDebugUnitTest` followed by `./gradlew assembleDebug` (JDK 17, Gradle 8.10.2).
- Signs `main` debug builds using a private PKCS12 keystore stored in encrypted GitHub Actions Secrets (`DEBUG_KEYSTORE_BASE64`, `DEBUG_KEYSTORE_PASSWORD`, `DEBUG_KEY_ALIAS`), decoded into `${RUNNER_TEMP}` only during the build and deleted in an `if: always()` step. Fork PRs and local builds fall back to AGP's default debug keystore.
- Uploads the built APK as the `DeskTouchpad-debug-apk` workflow artifact with the short Git SHA stamped into `versionName`.

### 6.3 Wireless Deployment (`scripts/install-latest.sh`)
- Downloads the latest passing `DeskTouchpad-debug-apk` artifact via `gh` (with automatic retries for transient API/TLS errors) and installs via `adb install -r`.
- Supports `--pair <ip:port>`, `--connect <ip:port>`, `--serial <serial>`, `--run <run-id>`, and `--launch`.
- Automatically handles `INSTALL_FAILED_UPDATE_INCOMPATIBLE` by uninstalling and reinstalling if a signing key transition occurs.
