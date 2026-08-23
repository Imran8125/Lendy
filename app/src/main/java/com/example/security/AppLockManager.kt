package com.example.security

import android.content.Context
import android.content.SharedPreferences

class AppLockManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("lendy_security_prefs", Context.MODE_PRIVATE)

    var isLockEnabled: Boolean
        get() = prefs.getBoolean("key_app_lock_enabled", false)
        set(value) = prefs.edit().putBoolean("key_app_lock_enabled", value).apply()

    var savedPin: String
        get() = prefs.getString("key_saved_pin", "1234") ?: "1234"
        set(value) = prefs.edit().putString("key_saved_pin", value).apply()

    var isOnboardingCompleted: Boolean
        get() = prefs.getBoolean("key_onboarding_completed", false)
        set(value) = prefs.edit().putBoolean("key_onboarding_completed", value).apply()

    var shopName: String
        get() = prefs.getString("key_shop_name", "My Kirana Store") ?: "My Kirana Store"
        set(value) = prefs.edit().putString("key_shop_name", value).apply()

    fun verifyPin(pin: String): Boolean {
        return pin == savedPin
    }
}
