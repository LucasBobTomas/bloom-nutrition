package com.example.bloom

import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Retours haptiques courts, via le moteur de vibration du téléphone
 * (aucune permission nécessaire, respecte le réglage "vibrations tactiles" du système).
 */
object Haptics {
    /** Petit "clic" : sélection, décochage. */
    fun tick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Validation : série validée, repas ajouté. */
    fun confirm(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    /** Record battu : double impulsion bien marquée. */
    fun record(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        view.postDelayed({ view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }, 140L)
    }
}

/**
 * Vrai si la série fait mieux que la même série de la séance précédente
 * (plus lourd, plus de reps/temps ou plus de distance, ou plus de volume). Même règle que l'XP "record".
 */
fun isSetRecord(weight: Double?, reps: Int?, previousWeight: Double?, previousReps: Int?): Boolean {
    if (previousWeight == null || previousReps == null) return false
    val cw = weight ?: 0.0
    val cr = reps ?: 0
    if (cw <= 0.0 && cr <= 0) return false
    val beatWeight = cw > previousWeight && cr >= previousReps
    val beatReps = cw >= previousWeight && cr > previousReps
    val beatVolume = (cw * cr) > (previousWeight * previousReps)
    return beatWeight || beatReps || beatVolume
}
