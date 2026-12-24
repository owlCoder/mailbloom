package com.stative.mailbloom.core.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
)
