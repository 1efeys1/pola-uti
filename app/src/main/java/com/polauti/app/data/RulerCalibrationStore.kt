package com.polauti.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RulerCalibrationStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val defaultPxPerCm: Float = (context.resources.displayMetrics.xdpi / 2.54f)
        .coerceIn(MIN_PX_PER_CM, MAX_PX_PER_CM)

    private val _pxPerCm = MutableStateFlow(loadSaved())
    val pxPerCm: StateFlow<Float> = _pxPerCm.asStateFlow()

    private fun loadSaved(): Float {
        val saved = prefs.getFloat(KEY_PX_PER_CM, -1f)
        return if (saved in MIN_PX_PER_CM..MAX_PX_PER_CM) saved else defaultPxPerCm
    }

    fun save(value: Float) {
        val clamped = value.coerceIn(MIN_PX_PER_CM, MAX_PX_PER_CM)
        prefs.edit().putFloat(KEY_PX_PER_CM, clamped).apply()
        _pxPerCm.value = clamped
    }

    fun resetToDefault() {
        prefs.edit().remove(KEY_PX_PER_CM).apply()
        _pxPerCm.value = defaultPxPerCm
    }

    companion object {
        private const val PREFS_NAME = "pola_uti_ruler"
        private const val KEY_PX_PER_CM = "px_per_cm"
        const val MIN_PX_PER_CM = 25f
        const val MAX_PX_PER_CM = 240f
    }
}
