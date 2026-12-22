# Myth Camera — Project Memory & Architecture Context

## Project Overview
Myth Camera (MarvenCam) is an Android camera application built with Kotlin, Jetpack Compose, Material 3, CameraX, and ML Kit.
It delivers professional camera controls, computational photography, dynamic hardware capability detection, and accessible UI with a first-class Motion/Animation control system.

## Architectural Guidelines & Guardrails
1. **Dynamic Hardware Capabilities**: Never hardcode zoom ratios, lens counts, or modes. Filter modes by CameraCharacteristics and CameraX Extension availability.
2. **Smooth Pipeline & No Recomposition of Viewfinder**: UseCase reuse, `PERFORMANCE` implementation mode, differential unbinding, pre-warmed `ProcessCameraProvider`.
3. **Motion / Accessibility Support**: UI animations must strictly observe `LocalMotionPreference` (FULL, REDUCED, OFF). Never impact camera capture or preview framerate with UI motion settings.
4. **Local-First & Privacy**: All frame analysis, computer vision, face/skin tone processing executes locally on-device. Zero cloud transmission.
5. **Indian Skin Tone Preservation**: Tuned for Fitzpatrick III-V, Monk 4-8. Never lighten, whiten, or hue-shift skin. Only improve exposure/contrast balance and retain 60-70% natural skin texture.

## Feature Phases & Status
- [x] Baseline Codebase Audit (Camera binding, zoom, mode switching, face detection, exposure/WB, image processing, reduce motion)
- [x] Phase 1: Capability Detection + Perf Governor (`DeviceProfile`, `PerfGovernor`, `TiledImageProcessor`, ML Kit dependency, Extensions check for HDR/Night)
- [x] Phase 2: Camera Pipeline (Pre-warm, PERFORMANCE PreviewView, dedicated analysis executor, superset usecase binding, freeze-frame crossfade)
- [x] Phase 3: Zoom + Ultra-Wide (Widest lens detection, pinch low-pass filter, motion-aware zoom steps)
- [x] Phase 4: Skin Analyzer (ML Kit face detection on YUV stream, coordinate mapping, 12x12 cheek sampling -> SkinStats)
- [x] Phase 5: Skin Tone Processing (Face-metered AE/AWB + EV bias, skin mask, S-curve, feathered blending, post-capture)
- [x] Phase 6: Benchmark + QA (Debug benchmark screen, performance metrics, memory/GC verification)

## Work Log
- **2026-11-04**: Conducted complete audit across 26 areas in PRD/TRD/architecture. Created implementation plan. Initialized project memory.
- **2026-11-04**: Completed Phase 1 (Capability Detection + Perf Governor):
  - Created `DeviceProfile` classifying device RAM, low-RAM flag, `MEDIA_PERFORMANCE_CLASS`, CPU cores, and Camera2 hardware level into baseline tiers (LOW, MID, HIGH).
  - Created `PerfGovernor` with Exponential Moving Average (EMA) frame timing; triggers degradation when frame time > 24ms (increases skip up to 5, decreases analysis resolution down to 160x120, drops smoothing taps to 1) and recovery when frame time < 12ms.
  - Implemented `TiledImageProcessor` for full-quality off-thread post-capture processing with 512px / 1024px tiling on low-RAM hardware.
  - Updated `ExtensionsController` to detect and expose `isHdrSupported` alongside `isBokehSupported` and `isNightSupported`.
  - Wired `isHdrSupported` into `CameraUiState`, `TopBar` (shows HDR toggle only when supported), and `QuickSettingsSheet` (shows HDR tile only when supported).
  - Added Google ML Kit Face Detection (`com.google.mlkit:face-detection:16.1.7`) in version catalog and build script.
  - Added comprehensive unit tests in `PerfGovernorTest` validating initial tier baseline, high load degradation, recovery, and upper/lower bounds. All 15+ unit test suites passing.
- **2026-11-04**: Completed Phase 2 (Camera Pipeline Optimization):
  - Confirmed pre-warming of `ProcessCameraProvider` at app launch in `MarvenCamApplication.onCreate()`.
  - Switched `PreviewView` to `ImplementationMode.PERFORMANCE` (SurfaceView direct zero-copy composition, zero dropped frames).
  - Moved `ImageAnalysis` analyzer dispatch from the Android main thread to a dedicated, prioritized background thread (`MythCamera-Analysis`).
  - Implemented full **superset use-case binding** (`preview, imageCapture, imageAnalysis, videoCapture`). When superset is bound, mode switches across Photo, Video, Pro, Document, etc. execute with zero unbinding, zero rebinding, and zero dropped frames.
  - Created `FastBlurHelper` for high-performance bilinear downscaled-upscaled blur transitions.
  - Implemented freeze-frame blurred crossfade during camera flips / rebinds: captures `previewView.bitmap`, shows blurred overlay with `MarvenAnimatedVisibility` (respecting `MotionPreference`), and fades out once the new stream is attached.
  - Hoisted all camera state into `CameraViewModel` and `CameraUiState`, ensuring no recomposition of the preview surface.
  - All unit tests verified: `BUILD SUCCESSFUL in 51s`.
- **2026-11-05**: Completed Phase 3 (Zoom + Ultra-Wide):
  - Updated `CameraCapabilities` with `getAvailableLenses(isFront, minZoom, maxZoom)`: dynamically calculates zoom chips (0.5x, 1x, 2x, 5x); automatically hides 0.5x if minZoom is not below 1.0f and no physical ultra-wide lens exists.
  - Implemented `getWidestCameraSelector(lensFacing, logicalMinZoom)` using CameraFilter: selects physical lens with maximum field-of-view (`sensorWidth / focalLength`) if logical camera does not natively provide ultra-wide.
  - Added low-pass filter ($\alpha=0.35$) in `CameraPreview` for pinch-to-zoom gestures, eliminating micro-tremor stutter.
  - Updated `CameraViewModel.animateZoomTo()` to be motion-preference-aware: uses 250ms with FastOutSlowIn easing for `FULL` motion, 80ms for `REDUCED` motion, and 0ms (instant jump) for `OFF`.
  - Wrapped `ZoomControls` continuous slider expansion with `MarvenAnimatedVisibility` so expand/collapse respects `LocalMotionPreference`.
  - Added unit test suite `LensSelectionTest` verifying dynamic zoom presets on rear and front cameras, ultra-wide detection and hiding, and telephoto thresholds. All unit tests pass.
- **2026-11-05**: Completed Phase 4 (Skin Analyzer — Analysis Stream Only):
  - Created `SkinStats` and `NormalizedRect`: models continuous skin statistics (`medianY`, `medianCb`, `medianCr`), face count, and normalized upright bounds. Strictly adheres to continuous distributions (never discrete categorical skin-type labels).
  - Created `CoordinateMapper`: bi-directional mapping between ML Kit upright coordinate space and raw YUV buffer indices across all 4 camera sensor rotations (0°, 90°, 180°, 270°) with out-of-bounds safety clamping.
  - Created `YuvSampler`: direct $12\times12$ patch sampling around left and right cheek landmarks directly from Y/U/V plane byte buffers respecting `rowStride` and `pixelStride` (planar and semi-planar NV21). Computes medians to inherently reject isolated specular highlights and dark shadows. Zero bitmap allocation.
  - Implemented `SkinAnalyzer`: ML Kit Face Detection with `PERFORMANCE_MODE_FAST`, `LANDMARK_MODE_ALL`, and tracking enabled. Runs synchronously on the dedicated `MythCamera-Analysis` background thread with `AtomicBoolean` busy-lock and frame skipping guided by `PerfGovernor.analysisSkip`. Reports frame duration to `PerfGovernor.reportFrameTime()` to dynamically trigger degradation/recovery.
  - Integrated `SkinAnalyzer` into `CompositeImageAnalyzer`, `CameraController`, and `CameraViewModel.uiState`.
  - Added unit test suites `CoordinateMapperTest` and `YuvSamplerTest` verifying all 4 rotations, upright dimension transformations, normalized rect calculations, direct buffer sampling, median highlight rejection, and NV21 interleaved chroma stride handling. All 69+ tests passing (`BUILD SUCCESSFUL in 1m 8s`), debug APK assembled cleanly in 35s.
- **2026-11-05**: Completed Phase 5 (Skin Tone Processing):
  - Created `SkinProcessor`: computational post-capture image processor tuned specifically for Indian skin tones (Fitzpatrick III-V, Monk tones 4-8).
    - **Never lightens, whitens or hue-shifts skin**: strictly caps luma change to $\le 8\%$ ($|\Delta Y| / 255 \le 0.08$) and clamps hue shift to $\le 5^\circ$.
    - **Skin Mask**: feathered elliptical distance function in YCbCr ($Cb \in [77..127], Cr \in [133..173]$) with smooth cosine falloff; excludes deep shadows ($Y < 30$) and specular highlights ($Y > 235$).
    - **Depth Preservation**: applies a gentle photographic S-curve to luma instead of flat brightening.
    - **Hue & Undertone Protection**: subtle yellow/orange desaturation (5-8%) under warm casts while strictly protecting rich red/brown undertones.
    - **Frequency Separation Smoothing**: edge-preserving separable low-frequency blur layer, retaining $68\%$ ($\sim 60-70\%$) of natural fine skin pore texture.
    - Zero JNI overhead: pure Kotlin RGB $\leftrightarrow$ HSV color transformations.
  - Offloaded post-capture processing to background threads using `TiledImageProcessor` ($512\text{px} / 1024\text{px}$ tiles) on low-RAM devices to guarantee identical image quality across low-end and high-end phones without OOM.
  - Implemented face-metered 3A in `FocusController.triggerFaceMetering()`: centers AE/AWB/AF on face bounding rect without persistent UI clutter.
  - Implemented `ExposureController.applyBacklitFaceBias()`: nudges $+0.33$ to $+0.67$ EV bias when face is underexposed ($<95$ luma) against a bright scene.
  - Integrated `skinProcessor.processPhoto(uri, skinStats)` into `PhotoCapture.takePhoto()` and wired through `CameraViewModel`.
  - Added unit test suite `SkinProcessorTest`: verified skin gamut discrimination, 8% luma ceiling, 5° hue clamp, texture retention, and RGB $\leftrightarrow$ HSV invertibility. All 74 unit tests passing (`BUILD SUCCESSFUL in 44s`), debug APK assembled cleanly in 35s.
- **2026-11-05**: Completed Phase 6 (Benchmark + QA):
  - Built `BenchmarkScreen` and `BenchmarkViewModel` in `ui/settings/`:
    - Real-time telemetry: analysis frame latency (EMA ms), analysis skip ratio, live stream resolution, smoothing taps, and optimal vs degraded governor status badge.
    - System memory monitoring: used heap MB, max heap MB, heap percent bar, native allocated MB, and total device RAM.
    - Device profile inspection: hardware baseline tier (`LOW`, `MID`, `HIGH`), low-RAM device flag, CPU cores, Media Performance Class, and Camera2 hardware support level.
    - Live Indian skin tone analysis telemetry: tracked face count, continuous median luma ($Y$), median $Cb$, median $Cr$, and valid Indian skin gamut indicator (Fitzpatrick III-V, Monk 4-8).
  - Wired navigation routes `settings/benchmark` in `MarvenCamNavHost` and added "Performance & Benchmark" category in `SettingsScreen`.
  - Added unit test suite `BenchmarkViewModelTest` verifying telemetry updates and governor degradation tracking.
  - Comprehensive QA: all 76 unit tests pass (`BUILD SUCCESSFUL in 35s`), debug APK built successfully (`BUILD SUCCESSFUL in 30s`). All 6 phases of the plan fully implemented and verified.
