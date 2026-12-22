# Myth Camera — Architecture Plan

**Version:** 1.0
**Status:** Draft
**Owner:** Ajju (Javali Ajayakumar)
**Related docs:** PRD.md, TRD.md, Navigation-plan.md

---

## 1. High-Level Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                         UI (Compose)                         │
│   CameraScreen · GalleryScreen · SettingsScreen · Editor      │
└───────────────────────────┬────────────────────────────────┘
                            │ StateFlow<UiState>
┌───────────────────────────▼────────────────────────────────┐
│                         ViewModels                            │
│  CameraViewModel · GalleryViewModel · SettingsViewModel ·     │
│  MotionViewModel                                               │
└───────────────────────────┬────────────────────────────────┘
                            │ suspend / Flow
┌───────────────────────────▼────────────────────────────────┐
│                       Domain / Controllers                    │
│  CameraController · FocusController · ExposureController ·    │
│  LensController · WatermarkEngine · MediaManager               │
└───────────────────────────┬────────────────────────────────┘
                            │
┌───────────────────────────▼────────────────────────────────┐
│                     CameraX / Camera2 Interop                 │
│  ProcessCameraProvider · UseCases (Preview, ImageCapture,      │
│  VideoCapture) · CameraCharacteristics                         │
└───────────────────────────┬────────────────────────────────┘
                            │
┌───────────────────────────▼────────────────────────────────┐
│                        Device Camera Hardware                 │
└─────────────────────────────────────────────────────────────┘

Cross-cutting (consumed by UI layer directly, not funneled through domain):
  MotionPreferenceRepository → LocalMotionPreference (CompositionLocal)
  Room (profiles, watermark presets, gallery index)
  DataStore (settings incl. motion, storage mode, privacy)
  MediaStore (system gallery integration)
```

## 2. Module Map (mirrors TRD Section 3)

```
app/
├── camera/     — capability detection, mode state machine, focus/exposure/lens control
├── capture/    — per-mode capture pipelines (photo, video, slow-mo, night, portrait)
├── ai/         — scene detection, gesture detection, composition assistant, voice commands
├── gallery/    — MediaStore + Room-backed gallery access
├── storage/    — storage mode switching, media management
├── watermark/  — watermark rendering engine + presets
├── editor/     — photo editing tools
├── settings/   — settings screen + repositories for all settings categories
├── motion/     — MotionPreference model, repository, CompositionLocal, animation helpers (new)
└── ui/         — Compose screens and shared components
```

Each feature module exposes a small public API (ViewModel + a couple of data classes) and depends on `camera/` and `motion/` as shared foundations; it does not depend on sibling feature modules directly (e.g., `watermark/` does not depend on `gallery/`).

## 3. Dependency Injection (Hilt)

- `@Singleton` scope: `CameraCapabilities`, `ProcessCameraProvider`, `MotionPreferenceRepository`, Room database instance, DataStore instance.
- `@ViewModelScoped`/`@Inject`: individual controllers (`FocusController`, `ExposureController`, `LensController`) injected into `CameraViewModel`.
- `@ActivityRetainedScoped`: `CameraController` — survives configuration changes so the camera pipeline is not torn down on rotation.

## 4. State Management Principles

- Each screen has exactly one `UiState` data class, exposed as `StateFlow<UiState>` from its ViewModel — no scattered `mutableStateOf` for cross-cutting concerns.
- `CameraMode` (sealed class, TRD Section 5) is the single source of truth for which mode is active; UI derives visible controls from it plus `CameraCapabilities`.
- Settings (including `MotionPreference`) live in repositories backed by DataStore/Room and are exposed as `Flow`s collected with `collectAsStateWithLifecycle()` — never read imperatively inside composables.

## 5. Motion/Animation System Architecture *(new subsystem)*

This elaborates TRD Section 6 at the architecture level — where it sits and how it's wired.

```
                     ┌────────────────────────────┐
                     │ MotionPreferenceRepository  │  (DataStore-backed, @Singleton)
                     └──────────────┬─────────────┘
                                    │ Flow<MotionPreference>
                     ┌──────────────▼─────────────┐
                     │       MotionViewModel        │
                     └──────────────┬─────────────┘
                                    │ StateFlow<MotionPreference>
                     ┌──────────────▼─────────────┐
                     │  LocalMotionPreference       │  (CompositionLocal,
                     │  provided at MythCameraApp    │   app root)
                     │  root)                        │
                     └──────────────┬─────────────┘
                                    │ read by
      ┌─────────────────┬──────────┼──────────┬─────────────────┐
      ▼                 ▼          ▼          ▼                 ▼
 ModeCarousel      ZoomSlider   ShutterButton  QuickSettings   Settings
 (Crossfade)       (animate     (ripple/flash  Panel           expand/
                    FloatAsState) via Animatable) (AnimatedVis.) collapse
```

**Design decision:** the motion system is deliberately placed as a *cross-cutting root-level provider*, not inside any single feature module, because animation decisions happen at the UI/Compose layer across every screen (camera, gallery, settings) — it is architecturally a peer to theming (`MaterialTheme`), not a peer to `camera/` or `gallery/`.

**Wiring at the app root:**

```kotlin
@Composable
fun MythCameraApp() {
    val motionViewModel: MotionViewModel = hiltViewModel()
    val motion by motionViewModel.motionPreference.collectAsStateWithLifecycle()

    MythCameraTheme {
        CompositionLocalProvider(LocalMotionPreference provides motion) {
            MythCameraNavHost()
        }
    }
}
```

**Boundary enforcement:** the `motion/` module owns `motionAwareTween()` and `mythAnimatedVisibility()` (TRD 6.3) as the *only* sanctioned way to animate UI chrome. A lint rule / code-review checklist item should flag any raw `tween()`/`AnimatedVisibility` usage outside `motion/`'s helpers to prevent an animation that silently bypasses the user's preference — this is an architectural guardrail, not just a coding convention.

**Isolation from the capture pipeline:** `motion/` has zero dependency on `camera/` or `capture/`, and vice versa — this is what guarantees (per TRD 6.4 and the PRD acceptance criteria) that changing the animation level can never affect preview latency, AF/AE convergence, or shutter actuation timing. The only two things that read `LocalMotionPreference` in the camera-related modules are `ui/` components (`ModeCarousel`, `ZoomSlider`, `ShutterButton` chrome), never `camera/` or `capture/` domain logic.

## 6. Data Flow: Capture Pipeline (for context — unaffected by motion system)

```
User taps shutter
   → ShutterButton (UI) fires chrome animation via motion/ helper (decorative only)
   → CameraViewModel.onCapture()
   → CameraController.capture(mode)
   → mode-specific pipeline in capture/ (PhotoCapture / VideoCapture / NightMode / ...)
   → CameraX ImageCapture/VideoCapture UseCase
   → MediaManager writes to MediaStore or app-managed folder (per StorageSettings)
   → GalleryRepository/ MediaStoreRepository picks up new media for gallery display
```

The chrome animation and the actual capture operation fire concurrently and are not sequentially dependent — disabling animation (`MotionPreference.OFF`) removes the visual ripple but does not delay or skip any step in the capture pipeline.

## 7. Build & Release Structure

- Single-module Gradle setup initially (per MVP scope in PRD Section 7); consider splitting into Gradle feature modules (`:camera`, `:gallery`, `:settings`, `:motion`, etc.) once Phase 3+ (Pro/AI features) adds enough code volume to justify build-time isolation.
- Distribution via Google Play; use Play In-App Update API for the update flow described in PRD 5.11 rather than a custom updater.

## 8. Risks & Mitigations

| Risk | Mitigation |
|---|---|
| Animation logic creeps outside `motion/` helpers over time | Code-review checklist + optional custom lint rule flagging raw `tween()`/`AnimatedVisibility` calls in `ui/` |
| Capability detection false negatives hide supported features | Device-matrix testing (TRD Section 10) across high/mid/low-end hardware before each release |
| Mode switching recreates camera pipeline, causing jank | `ProcessCameraProvider` session reuse, rebind only changed `UseCase`s (TRD Section 5) |
| Reduce-motion auto-detect (TRD 6.5) surprises users | One-time dismissible explanation shown in Settings → Accessibility when auto-applied |
