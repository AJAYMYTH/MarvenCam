# Myth Camera — Product Requirements Document (PRD)

**Version:** 1.0
**Status:** Draft
**Owner:** Ajju (Javali Ajayakumar)
**Related docs:** TRD.md, Navigation-plan.md, architecture-plan.md

---

## 1. Summary

Myth Camera is an Android camera application built with Kotlin, Jetpack Compose, Material 3, and CameraX. It combines a simple point-and-shoot experience for normal users with professional manual controls, computational photography modes, AI-assisted features, gesture and voice control — while dynamically adapting to whatever the device's hardware actually supports.

The product is structured around three experience tiers:

| Tier | Audience | Example controls |
|---|---|---|
| **Smart** | Everyday users | Auto exposure/focus/HDR/WB, one-tap capture |
| **Creator** | Enthusiasts | Portrait, Night, Slow-mo, Time-lapse, watermark, profiles |
| **Pro** | Advanced users | ISO, shutter, manual focus, WB, RAW, histogram, zebra, focus peaking |

Core principle: **simple by default, powerful when needed.**

This revision adds a first-class **motion/animation control** requirement: users must be able to reduce or fully disable in-app UI animations (mode transitions, zoom easing, shutter ripple, panel slide-ins, etc.), matching the "reduce motion" pattern found in modern Android/iOS system settings.

---

## 2. Goals

1. Deliver a camera experience that feels as fast and reliable as the stock camera app, with advanced tools layered on top.
2. Dynamically detect device camera capabilities (Camera2 characteristics, encoder profiles) and only expose supported modes/controls.
3. Provide AI-assisted scene detection, composition guidance, palm gestures, and voice commands — all optional and user-controlled.
4. Respect user privacy: local processing by default, explicit permission prompts, no hidden background capture.
5. Give users full control over storage (existing system gallery vs. separate app gallery).
6. **Give users full control over UI motion** — the ability to reduce or remove animations for accessibility, performance, or personal preference, without needing to leave the app or touch system-wide settings.
7. Ship incrementally: a stable MVP first, then layer in Pro/AI/gesture/voice features.

## 3. Non-Goals

- Replacing every OEM camera feature on every device (the app exposes what hardware actually supports, not a universal feature set).
- Cloud-based photo processing or storage (out of scope; local-first).
- Building a full social/sharing platform around captured media.
- Implementing a custom in-app APK updater when distributed via Google Play (use Play's update mechanisms instead).

---

## 4. User Personas

| Persona | Needs |
|---|---|
| **Casual Priya** | Opens the app, taps shutter, gets a good photo. Wants zero configuration. Sensitive to jank/animation causing perceived lag. |
| **Creator Dev** | Wants Portrait/Night/Slow-mo, watermarking, and a gallery that doesn't duplicate her system photos. |
| **Pro Arjun** | Wants ISO/shutter/WB/RAW/histogram/focus peaking, and predictable, low-latency manual control feedback. |
| **Accessibility-conscious Meera** | Experiences motion sensitivity / vestibular discomfort from UI transitions, or uses a lower-powered device and wants a snappier, animation-free UI. Needs a clear, quick way to reduce or disable animations. |

---

## 5. Feature Requirements

### 5.1 Camera Interface (Core)
- Full-screen preview, tap-to-focus, pinch-to-zoom, lens switching, flash, HDR toggle, timer, gallery shortcut, quick settings, mode carousel.
- Primary nav shows: Photo, Portrait, Video, Pro. Secondary modes (Night, Slow-mo, Time-lapse, Panorama, Long Exposure, Document, Cinematic, Labs) live under "More."

### 5.2 Capture Modes
Smart/Auto, Photo, Portrait, Night, Pro, Video, Slow Motion, Time Lapse, Panorama, Long Exposure, Document Scanner — as specified in the source specification (Sections 5.1–5.11). Each mode only appears if `CameraCapabilities` confirms hardware/API support.

### 5.3 Focus & Exposure
Continuous AF, tap-to-focus, face focus, object tracking (where supported), manual focus slider, AE/AF lock via long-press, focus peaking in Pro mode, exposure compensation, ISO, shutter speed, white balance, metering.

### 5.4 Zoom & Lens
Auto-detected physical lens set (e.g., 0.6×/1×/2× — values generated from device capabilities, never hardcoded), digital zoom, pinch-to-zoom, zoom slider, **smooth zoom animation that respects the global motion setting** (see 5.9).

### 5.5 Gesture & Voice Control
Palm-to-shoot (open palm = capture, peace sign = timer, fist = cancel), on-device where practical, auto-disabled when idle/battery-conscious. Voice commands ("take photo," "start recording," "switch camera," "zoom two times," etc.) via Android Speech Recognition, with a clear mic-active indicator.

### 5.6 AI Features
Scene detection (food, people, sunset, night, documents, etc.) with recommended settings the user must approve (`[Apply Settings]`), composition assistant (rule of thirds, horizon, symmetry guides), optional "AI Camera Assistant" panel.

### 5.7 Watermark System
Text, logo, and metadata watermarks with configurable position, font, size, opacity, alignment, and margin.

### 5.8 Gallery & Storage
Two storage modes — Existing System Gallery (default, via MediaStore) and Separate Camera Gallery (via Room-indexed app-managed folders) — switchable without silent data duplication or moves.

### 5.9 Motion & Animation Control *(new requirement)*

**Problem:** The spec calls for "smooth animations" throughout the Material 3 UI (mode transitions, zoom easing, shutter ripple, panel slide-ins, settings expand/collapse). Some users need or prefer to reduce or remove this motion — for accessibility (vestibular disorders, motion sensitivity), for performance on lower-end devices, or simply by preference — without disabling animations system-wide on the whole phone.

**Requirement:** Add a dedicated, easily discoverable animation control with three levels:

| Level | Behavior |
|---|---|
| **Full** (default) | All current animations run as designed (mode-switch transitions, zoom easing curves, shutter ripple/flash, panel/tray slide-ins, haptics-paired motion). |
| **Reduced** | Non-essential decorative animations are removed or shortened to near-instant (crossfade only, ≤100ms); functional feedback (e.g., focus ring, capture confirmation) is kept but simplified. |
| **Off** | All animations are replaced with instant state changes. No easing curves, no slide/fade transitions, no parallax. Functional feedback becomes a static state flash instead of a motion-based one. |

**Access points (must satisfy both):**
1. **Quick Settings panel** (Section 21 of source spec) — add a one-tap "Reduce Motion" toggle button that cycles Full → Reduced → Off → Full, or opens a small picker, so it's reachable without leaving the camera screen.
2. **Settings → Camera** (or a new **Settings → Accessibility** section) — a persistent, explicit picker with the same three levels, plus a short description of what each level changes.

**Behavior requirements:**
- The setting is a single source of truth (`MotionPreference`) that every animated UI element in the app reads from — not a per-screen flag.
- Changing the setting applies immediately, without an app restart.
- The setting persists across app restarts (stored via DataStore/Room, same persistence layer as other Settings).
- The setting must not disable or interfere with the camera preview feed itself, capture timing, or focus/exposure responsiveness — it only affects UI chrome animation.
- Should optionally default to "Reduced" automatically if the OS-level "Remove animations" / "Reduce motion" accessibility setting is detected on first launch, with the user free to override it inside the app.

**Acceptance criteria:**
- [ ] Toggle/picker visible in Quick Settings within one tap from the camera screen.
- [ ] Full picker with 3 levels visible in Settings.
- [ ] All Compose animation specs (`animateFloatAsState`, `AnimatedVisibility`, `Crossfade`, custom transitions for mode carousel/zoom/shutter/panels) branch on the current `MotionPreference`.
- [ ] Setting persists and applies instantly on change.
- [ ] No regression to capture latency or preview frame rate at any motion level.

### 5.10 Settings
Camera, Photo, Video, Gallery & Storage, AI, Privacy, **Accessibility (new — houses the Animation/Motion control)**, About.

### 5.11 Update System
In-app "What's New" page; use Google Play's update mechanism when distributed via Play (no custom APK updater).

### 5.12 Labs
Clearly labeled experimental features (AI enhancement, object removal, super-resolution, AI sky enhancement, star photography, motion blur, AI color grading, OCR, experimental algorithms).

---

## 6. Non-Functional Requirements

- **Performance:** fast cold start, low preview latency, 60 FPS UI where device allows, minimal dropped frames, efficient memory/battery use, no unnecessary camera-pipeline recreation on mode switch.
- **Compatibility:** dynamic feature exposure based on real Camera2/CameraX capability queries; never claim unsupported hardware features.
- **Privacy:** local-first processing, clear camera/mic permission prompts, EXIF/location controls, no hidden background recording, visible indicator whenever camera/mic is active.
- **Accessibility:** large touch targets, dark/AMOLED theme, accessible typography, haptic feedback, and the motion control described in 5.9.

---

## 7. MVP Scope

```
✓ Camera preview
✓ Photo capture
✓ Video recording
✓ Front/back camera
✓ Zoom
✓ Tap focus
✓ Flash
✓ Photo/video quality selection
✓ Existing Gallery storage
✓ Gallery preview
✓ Basic Material 3 UI
✓ Basic Settings
✓ Motion/Animation control (Full / Reduced / Off) — ships in MVP, not deferred,
  since it affects the base UI system every later feature builds on
```

Pro, Portrait, Night, Slow Motion, AI, gesture, and voice features follow after the MVP is stable (see roadmap phases in the source specification, Section 35).

## 8. Success Metrics

- Cold start time and shutter-to-capture latency at parity with or better than stock camera app.
- Crash-free session rate ≥ 99.5% post-MVP.
- % of users who ever change the motion setting (signals discoverability without implying it should be high or low).
- No measurable capture-latency regression attributable to the motion-control system (validated via the acceptance criteria in 5.9).

## 9. Open Questions

- Should "Reduced" vs "Off" be merged into a single toggle for MVP simplicity, with the 3-level picker deferred to Phase 2? (Current recommendation: ship all 3 levels at once since the underlying `MotionPreference` enum costs little extra to support.)
- Should the OS-level reduce-motion auto-detection (5.9) require explicit user confirmation before applying, or apply silently on first launch?
