package com.example.capstone_design.ui

import android.content.Context

object FontSizeManager {

    private const val PREFS_NAME = "font_prefs"
    private const val KEY_STEP   = "font_step"

    // 3단계: 0=기본, 1=크게, 2=아주크게
    const val STEP_SMALL  = 0
    const val STEP_MEDIUM = 1
    const val STEP_LARGE  = 2

    private val SCALES = floatArrayOf(1.0f, 1.3f, 1.6f)
    private val LABELS = arrayOf("가+", "가\n++", "가\n+++")

    fun getStep(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_STEP, 0)

    fun getCurrentStep(context: Context): Int = getStep(context)

    fun setStep(context: Context, step: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_STEP, step.coerceIn(0, 2)).apply()
    }

    fun nextStep(context: Context): Int {
        val next = (getStep(context) + 1) % 3
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_STEP, next).apply()
        return next
    }

    fun getScale(context: Context): Float = SCALES[getStep(context)]

    fun getLabel(context: Context): String = LABELS[getStep(context)]
}
