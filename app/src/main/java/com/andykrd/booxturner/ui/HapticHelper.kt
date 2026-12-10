package com.andykrd.booxturner.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.andykrd.booxturner.model.PageDirection

class HapticHelper(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun vibrateTurn(direction: PageDirection) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = when (direction) {
            PageDirection.NEXT -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            PageDirection.PREVIOUS -> VibrationEffect.createWaveform(
                longArrayOf(0L, 18L, 48L, 18L),
                intArrayOf(0, 150, 0, 150),
                -1
            )
        }
        v.vibrate(effect)
    }

    fun vibrateWarning() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
    }
}
