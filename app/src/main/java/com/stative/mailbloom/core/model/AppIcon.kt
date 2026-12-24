package com.stative.mailbloom.core.model

/**
 * The launcher icons the user can choose between; the first is the default. Each has an
 * `activity-alias` named `.icon.<label>` in the manifest.
 */
enum class AppIcon(val label: String) {
    ORIGAMI("Origami"),
    SPROUT("Sprout"),
    TULIP("Tulip"),
    CUT("Cut"),
    SEAL("Seal"),
    MONOGRAM("Monogram"),
    LINE("Line"),
    LAYERS("Layers"),
    ORBIT("Orbit"),
    LETTER("Letter"),
}
