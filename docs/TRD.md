# Myth Camera — Technical Requirements Document (TRD)

**Version:** 1.0
**Status:** Draft
**Owner:** Ajju (Javali Ajayakumar)
**Related docs:** PRD.md, Navigation-plan.md, architecture-plan.md

---

## 1. Technology Stack

| Layer | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Camera | CameraX (primary), Camera2 Interop (Pro mode manual controls, capability queries) |
| Concurrency | Kotlin Coroutines + Flow |
| State | ViewModel + StateFlow |
| DI | Hilt |
| Local DB | Room |
| Media | MediaStore, Storage Access Framework |
| Voice | Android Speech Recognition |
| On-device ML | ML Kit (face/gesture/scene detection) |
| Persistence for settings | DataStore (preferences), backed by Room where relational (profiles, watermark presets) |

## 2. Architectural Pattern

```
UI (Compose) → ViewModel → Camera Controller → CameraX / Camera2 → Device Camera
```

- MVVM throughout.
- Repository pattern for gallery, storage, and settings data.
- Hilt for dependency injection across all modules.
- State-driven UI: every screen renders from a single immutable UI-state data class exposed via `StateFlow`.
- Coroutines/Flow for camera lifecycle, capture pipelines, and ML inference.

## 3. Module Breakdown

```
app/
├── camera/      CameraController, CameraCapabilities, CameraMode, FocusController,
│                ExposureController, LensController
├── capture/     PhotoCapture, VideoCapture, SlowMotion, NightMode, PortraitMode
├── ai/          SceneDetection, HandGestureDetection, CompositionAssistant, VoiceCommands
├── gallery/     MediaStoreRepository, GalleryRepository, GalleryViewModel
├── storage/     StorageSettings, MediaManager
├── watermark/   WatermarkEngine, WatermarkSettings
├── editor/      PhotoEditor
├── settings/    SettingsViewModel
├── motion/      MotionPreferenceRepository, MotionPreference, LocalMotionPreference  (new)
└── ui/          CameraScreen, ProControls, QuickSettings, GalleryScreen,
                 SettingsScreen, Components
```

The `motion/` module is new versus the source specification's structure (Section 30) and is described in detail in Section 6 below.

## 4. Camera Capability Detection

- On first launch (and cached thereafter, invalidated on hardware/OS change), query `Camera2` `CameraCharacteristics` per available `cameraId`:
  - RAW capability (`REQUEST_AVAILABLE_CAPABILITIES_RAW`)
  - Max resolution, supported output sizes
  - Supported FPS ranges (incl. high-speed/slow-motion ranges)
  - OIS/EIS availability (`LENS_OPTICAL_STABILIZATION_MODE`, `CONTROL_VIDEO_STABILIZATION_MODE`)
  - HDR capability
  - Physical camera IDs for multi-lens zoom mapping
- Encoder capabilities via `MediaCodecInfo`/`CamcorderProfile` for supported resolution × FPS × bitrate combinations.
- Result cached in a `CameraCapabilities` singleton (Hilt `@Singleton`) exposed as immutable data, consumed by every mode's ViewModel to decide what to render/enable.
- Never hardcode zoom ratios, lens counts, or feature availability — always derived from the query above (per PRD Section 5.4).

## 5. Camera Mode State

Sealed class model (per source spec Section 29), extended with an explicit "supported vs. available" split so the UI can distinguish "hidden because unsupported" from "hidden because currently disabled by user":

```kotlin
sealed class CameraMode {
    data object Photo : CameraMode()
    data object Video : CameraMode()
    data object Portrait : CameraMode()
    data object Night : CameraMode()
    data object Pro : CameraMode()
    data object SlowMotion : CameraMode()
    data object TimeLapse : CameraMode()
    data object Panorama : CameraMode()
    data object LongExposure : CameraMode()
    data object Document : CameraMode()
}

data class ModeAvailability(
    val mode: CameraMode,
    val isHardwareSupported: Boolean,
    val isEnabledByUser: Boolean
)
```

Mode switching must not tear down and recreate the `CameraX` pipeline unnecessarily (PRD Section 6 / source spec Section 28) — reuse the `ProcessCameraProvider` session and rebind only the `UseCase`s that change between modes.

## 6. Motion / Animation Control System *(new)*

This is the technical implementation of PRD Section 5.9.

### 6.1 Data Model

```kotlin
enum class MotionPreference {
    FULL,
    REDUCED,
    OFF
}
```

Stored via DataStore (`Preferences` API), exposed as:

```kotlin
class MotionPreferenceRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    val motionPreference: Flow<MotionPreference> = ...
    suspend fun setMotionPreference(pref: MotionPreference) { ... }
}
```

### 6.2 Propagation to Compose UI

Expose the current preference app-wide via `CompositionLocal` so every composable can read it without threading it through every parameter list:

```kotlin
val LocalMotionPreference = compositionLocalOf { MotionPreference.FULL }

@Composable
fun MythCameraApp(motionViewModel: MotionViewModel = hiltViewModel()) {
    val motion by motionViewModel.motionPreference.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalMotionPreference provides motion) {
        // rest of the app
    }
}
```

### 6.3 A Single Animation Helper Layer

Rather than branching on `LocalMotionPreference.current` at every call site, centralize it in thin wrapper functions used everywhere the source spec calls for animation (mode carousel transitions, zoom easing, shutter ripple/flash, quick-settings panel slide-in, settings expand/collapse):

```kotlin
@Composable
fun mythAnimatedVisibility(
    visible: Boolean,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    val motion = LocalMotionPreference.current
    val spec = when (motion) {
        MotionPreference.FULL -> fadeIn(tween(300)) + slideInVertically(tween(300))
        MotionPreference.REDUCED -> fadeIn(tween(100))
        MotionPreference.OFF -> snap()
    }
    AnimatedVisibility(visible = visible, enter = spec, /* ... */) { content() }
}

fun motionAwareTween(motion: MotionPreference, fullDurationMs: Int): AnimationSpec<Float> =
    when (motion) {
        MotionPreference.FULL -> tween(fullDurationMs)
        MotionPreference.REDUCED -> tween((fullDurationMs * 0.3f).toInt().coerceAtLeast(50))
        MotionPreference.OFF -> snap()
    }
```

All existing/planned animated elements (`animateFloatAsState` for zoom, `Crossfade` for mode switching, panel `AnimatedVisibility`, shutter ripple `Animatable`) must be routed through these helpers rather than using raw `tween()`/`spring()` calls directly, so a future engineer cannot accidentally add an animation that bypasses the preference.

### 6.4 Scope Boundary

`MotionPreference` governs **UI chrome only**:
- Mode-switch transitions, panel/tray animations, zoom-slider easing, shutter button ripple/flash, settings expand/collapse, list item enter/exit.

It must **not** govern:
- Camera preview frame delivery/composition (`PreviewView` surface updates).
- Capture-triggered hardware operations (AF/AE convergence timing, shutter actuation).
- Progress/duration display for actual operations (e.g., a real countdown timer for palm-gesture capture is not "decorative" and is unaffected — only its enter/exit chrome animation is).

### 6.5 First-Launch Default

On first app install, check `Settings.Global` / `Settings.Secure` for the OS "remove animations" / animator duration scale, and `AccessibilityManager` for reduce-motion signals where exposed by the platform. If detected, pre-select `REDUCED` and surface a one-time, dismissible note in Settings → Accessibility explaining the choice and that it can be changed. This is a default only — never force it.

### 6.6 Testing Requirements

- Unit tests: `MotionPreferenceRepository` persistence round-trip.
- UI tests: verify `mythAnimatedVisibility`/`motionAwareTween` produce `snap()`-equivalent (zero-duration) behavior at `OFF`, and shortened durations at `REDUCED`, across the mode carousel, quick settings panel, and shutter feedback.
- Performance test: confirm capture latency and preview FPS are statistically unchanged across all three motion levels (guards PRD acceptance criterion "no regression to capture latency").

## 7. Data Models (selected)

```kotlin
data class WatermarkConfig(
    val textLines: List<String>,
    val logoUri: String?,
    val position: WatermarkPosition,
    val font: String,
    val size: Float,
    val opacity: Float,
    val margin: Float
)

data class CameraProfile(
    val name: String,
    val resolution: String,
    val fps: Int,
    val hdr: HdrMode,
    val whiteBalance: WhiteBalanceMode,
    val watermarkEnabled: Boolean
)

data class StorageSettings(
    val mode: StorageMode, // EXISTING_GALLERY | SEPARATE_GALLERY
    val saveLocation: String,
    val folderName: String,
    val showInSystemGallery: Boolean
)
```

## 8. Performance Requirements

- Fast cold start (target: preview visible < 400ms on mid-range hardware, measured post-MVP).
- No dropped-frame regression from mode switching — reuse `ProcessCameraProvider`, rebind only changed `UseCase`s.
- AI features (scene detection, gesture detection) run on background dispatchers, auto-disabled when idle, never block the capture pipeline.
- Motion system (Section 6) must add negligible overhead: `CompositionLocal` reads are cheap; avoid recomposition storms by scoping `LocalMotionPreference` reads to the smallest necessary composable.

## 9. Privacy & Security

- Local-first processing for AI features; no required cloud calls.
- Explicit runtime permission requests for camera, microphone, and location (only when watermark metadata or EXIF location is enabled).
- Visible in-app indicator whenever camera or microphone is actively capturing (in addition to the OS-level indicator).
- EXIF/location stripping option before share.

## 10. Testing Strategy

- Unit tests: ViewModels, repositories, capability-detection logic, motion preference persistence.
- Instrumented UI tests: Compose UI tests for critical flows (capture, mode switch, settings, motion levels).
- Device matrix testing: capability detection must be validated against at least one high-end, one mid-range, and one low-end device to catch false-positive/negative feature exposure.
- Manual QA checklist per phase from the roadmap (see source specification Section 35).
