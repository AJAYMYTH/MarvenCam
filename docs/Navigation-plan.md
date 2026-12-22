# Myth Camera — Navigation Plan

**Version:** 1.0
**Status:** Draft
**Owner:** Ajju (Javali Ajayakumar)
**Related docs:** PRD.md, TRD.md, architecture-plan.md

---

## 1. Top-Level Navigation Graph

```
MythCameraApp
├── CameraScreen (start destination)
│   ├── ModeCarousel (Photo | Portrait | Video | Pro | More)
│   ├── QuickSettingsSheet (bottom sheet, swipe down)
│   ├── ProControlsPanel (swipe up, visible in Pro mode)
│   └── MoreModesSheet (Night, Slow Motion, Time Lapse, Panorama,
│                        Long Exposure, Document, Cinematic, Labs)
├── GalleryScreen (tap gallery thumbnail from CameraScreen)
│   └── MediaDetailScreen
│       └── PhotoEditorScreen
├── SettingsScreen (gear icon from CameraScreen)
│   ├── CameraSettings
│   ├── PhotoSettings
│   ├── VideoSettings
│   ├── GalleryStorageSettings
│   ├── AISettings
│   ├── PrivacySettings
│   ├── AccessibilitySettings        ← new section
│   │   └── MotionAnimationSettings  ← Full / Reduced / Off picker
│   └── AboutScreen
│       └── WhatsNewScreen
└── CameraCapabilityScan (first-launch only, runs before CameraScreen)
```

## 2. Primary Camera Screen Layout

```
┌─────────────────────────────────┐
│ HDR   4K60   RAW    Motion   ⚙  │  ← Motion icon = quick toggle (new)
│                                 │
│          CAMERA PREVIEW         │
│                                 │
│       Focus / Exposure          │
│                                 │
│  0.6x       1x       2x         │
│                                 │
│ Gallery    ● SHUTTER    Flip    │
│                                 │
│ Portrait | Photo | Video | Pro  │
└─────────────────────────────────┘
```

The top bar gains a **Motion** quick-toggle icon alongside HDR/4K60/RAW, so the animation level is reachable in one tap without opening Quick Settings or Settings (satisfies PRD 5.9 access-point requirement #1). Tapping it cycles Full → Reduced → Off with a brief label toast; long-press opens the same 3-level picker inline.

## 3. Quick Settings Panel (swipe down)

```
┌────────────────────────────┐
│ HDR    Flash    Timer   RAW│
│                            │
│ 4K     FPS     Stabilize  │
│                            │
│ Grid   Level   Watermark  │
│                            │
│ Motion: Full ▸             │  ← new row, opens 3-level picker
└────────────────────────────┘
```

## 4. Settings Navigation Detail

```
Settings
├── Camera
│   ├── Default camera
│   ├── Default mode
│   ├── Focus behavior
│   ├── Grid
│   ├── Level
│   ├── Haptic feedback
│   └── Shutter sound
├── Photo
│   ├── Resolution
│   ├── Aspect ratio
│   ├── HDR
│   ├── RAW
│   └── Watermark
├── Video
│   ├── Resolution
│   ├── FPS
│   ├── Bitrate
│   ├── Stabilization
│   └── Audio
├── Gallery & Storage
│   ├── Storage Mode (Existing / Separate)
│   ├── Save Location
│   ├── Folder Name
│   ├── System Gallery Visibility
│   └── Auto Albums
├── AI
│   ├── Scene detection
│   ├── Composition assistant
│   ├── Palm detection
│   ├── Voice commands
│   └── AI processing
├── Privacy
│   ├── Location metadata
│   ├── EXIF controls
│   ├── Analytics
│   └── Microphone behavior
├── Accessibility                         ← new top-level section
│   └── Motion & Animations
│       ├── ○ Full        (all transitions and easing enabled)
│       ├── ○ Reduced     (short crossfades only, functional feedback kept)
│       ├── ○ Off         (instant state changes, no motion)
│       └── ⓘ "Detected from your device's Remove Animations setting"
│              (shown only if auto-detected default was applied, per TRD 6.5)
└── About
    ├── App version
    ├── Changelog
    ├── Update check
    ├── Open-source licenses
    └── Developer information
```

Placing "Motion & Animations" under a dedicated **Accessibility** section (rather than burying it in Camera settings) satisfies discoverability for accessibility-first users, while the top-bar/Quick-Settings shortcuts satisfy fast access for everyone else (PRD 5.9, both access points).

## 5. Gesture Navigation (unaffected by motion setting's scope boundary — TRD 6.4)

| Gesture | Action |
|---|---|
| Swipe left/right | Change mode |
| Swipe up | Advanced controls |
| Swipe down | Quick settings |
| Pinch | Zoom |
| Double tap | Switch camera |
| Long press focus | AE/AF lock |
| Long press shutter | Burst/start video depending on mode |
| Long press Motion icon (new) | Open inline 3-level motion picker |

## 6. Navigation State & Back-Stack Rules

- `CameraScreen` is the single start destination; `GalleryScreen` and `SettingsScreen` are pushed on top and pop back to it.
- Mode switches within `CameraScreen` (Photo ↔ Portrait ↔ Video ↔ Pro) do **not** push new back-stack entries — they mutate `CameraMode` state in place, consistent with TRD Section 5's requirement to avoid pipeline recreation.
- `QuickSettingsSheet`, `ProControlsPanel`, and `MoreModesSheet` are modal/bottom-sheet overlays on `CameraScreen`, not separate destinations — their open/close transitions are exactly the kind of "panel slide-in" animation governed by `MotionPreference` (TRD 6.3).
- `CameraCapabilityScan` runs once on first launch (or after a detected hardware/OS change) and is not part of the normal back-stack.

## 7. Deep Links / Entry Points

- Launcher icon → `CameraScreen` (default mode from Settings → Camera → Default mode).
- Share-target / "capture for [other app]" intents → `CameraScreen` in a constrained capture-and-return flow (photo/video only, no Pro/Labs access), per standard Android `ACTION_IMAGE_CAPTURE`/`ACTION_VIDEO_CAPTURE` handling.
