package com.marven.app.ai.scene

import com.marven.app.camera.CameraMode

enum class DetectedScene(
    val label: String,
    val description: String,
    val recommendedMode: CameraMode? = null,
    val hintText: String = ""
) {
    NONE(
        label = "Standard",
        description = "Balanced lighting and framing",
        hintText = ""
    ),
    LOW_LIGHT(
        label = "Night / Low Light",
        description = "Dark environment detected",
        recommendedMode = CameraMode.Night,
        hintText = "Night Mode recommended for cleaner exposure"
    ),
    PORTRAIT(
        label = "Portrait",
        description = "Subject framed in center",
        recommendedMode = CameraMode.Portrait,
        hintText = "Switch to Portrait for background blur"
    ),
    DOCUMENT(
        label = "Document / Text",
        description = "High-contrast document edges detected",
        recommendedMode = CameraMode.Document,
        hintText = "Switch to Document Scanner to flatten text"
    ),
    SUNSET(
        label = "Sunset / Sunrise",
        description = "Warm sky gradient detected",
        hintText = "Vibrant warm saturation recommended"
    ),
    FOOD(
        label = "Food / Dish",
        description = "Close warm textured subject detected",
        hintText = "Enhanced color contrast recommended"
    ),
    LANDSCAPE(
        label = "Landscape",
        description = "Sky & terrain horizon framing detected",
        hintText = "Wide deep field of view recommended"
    )
}
