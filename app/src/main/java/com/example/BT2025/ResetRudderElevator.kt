package com.example.BT2025

import android.content.Context

class ResetRudderElevator(private val context: Context) {
    private val sharedPref = context.getSharedPreferences("MyAppPrefs", Context.MODE_PRIVATE)

    private val rudderKey = "rudderValue"
    private val elevatorKey = "elevatorValue"
    private val pitchKey = "pitchValue"
    private val rollKey = "rollValue"
    private val altKey = "altValue"

    fun saveRudder(rudder: Float) {
        with(sharedPref.edit()) {
            putFloat(rudderKey, rudder)
            apply()
        }
    }

    fun saveElevator(elevator: Float) {
        with(sharedPref.edit()) {
            putFloat(elevatorKey, elevator)
            apply()
        }
    }

    fun savePitch(pitch: Float) {
        with(sharedPref.edit()) {
            putFloat(pitchKey, pitch)
            apply()
        }
    }

    fun saveRoll(roll: Float) {
        with(sharedPref.edit()) {
            putFloat(rollKey, roll)
            apply()
        }
    }

    fun saveAlt(alt: Float) {
        with(sharedPref.edit()) {
            putFloat(altKey, alt)
            apply()
        }
    }

    fun getRudder(): Float {
        return sharedPref.getFloat(rudderKey, 0.0f) // デフォルト値は 0.0f
    }

    fun getElevator(): Float {
        return sharedPref.getFloat(elevatorKey, 0.0f) // デフォルト値は 0.0f
    }

    fun getPitch(): Float {
        return sharedPref.getFloat(pitchKey, 0.0f) // デフォルト値は 0.0f
    }

    fun getRoll(): Float {
        return sharedPref.getFloat(rollKey, 0.0f) // デフォルト値は 0.0f
    }

    fun getAlt(): Float {
        return sharedPref.getFloat(altKey, 0.0f) // デフォルト値は 0.0f
    }


}