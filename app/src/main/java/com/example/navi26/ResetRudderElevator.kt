package com.example.navi26

import android.content.Context

class ResetRudderElevator(private val context: Context) {
    private val sharedPref = context.getSharedPreferences("MyAppPrefs", Context.MODE_PRIVATE)

    private val rudderKey = "rudderValue"
    private val elevatorKey = "elevatorValue"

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

    fun getRudder(): Float {
        return sharedPref.getFloat(rudderKey, 0.0f) // デフォルト値は 0.0f
    }

    fun getElevator(): Float {
        return sharedPref.getFloat(elevatorKey, 0.0f) // デフォルト値は 0.0f
    }
}