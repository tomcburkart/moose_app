package com.example.moose.data

import android.graphics.drawable.Drawable

/**
 * Lightweight representation of an installed app returned by PackageManager.
 */
data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable
)
