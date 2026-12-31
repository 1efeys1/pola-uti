package com.polauti.app.ui.components

import java.util.Locale

fun formatCm(value: Float): String {
    return String.format(Locale.US, "%.1f cm", value).replace('.', ',')
}

fun formatCmNumber(value: Float): String {
    return String.format(Locale.US, "%.1f", value).replace('.', ',')
}
