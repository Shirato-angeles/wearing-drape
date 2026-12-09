package com.wearingdrape.app.ui

import androidx.compose.ui.graphics.Color
import com.wearingdrape.app.data.colorLabelByHex

/** "#RRGGBB" de la paleta → Color opaco (con fallback neutro si viniera malformado). */
fun colorFromHex(hex: String): Color =
    runCatching {
        Color(hex.removePrefix("#").toLong(16) or 0xFF000000)
    }.getOrDefault(Color(0xFF9E9E9E))

/** Nombre amigable en español para mostrar junto al hex en la UI. */
fun colorNameFromHex(hex: String): String =
    colorLabelByHex[hex.uppercase()] ?: hex

/** Determina si un hex es oscuro para elegir contraste del checkmark/texto encima. */
fun isDarkColor(hex: String): Boolean {
    val clean = hex.removePrefix("#")
    if (clean.length != 6) return false
    return runCatching {
        val r = clean.substring(0, 2).toInt(16)
        val g = clean.substring(2, 4).toInt(16)
        val b = clean.substring(4, 6).toInt(16)
        val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        luminance < 0.55
    }.getOrDefault(false)
}
