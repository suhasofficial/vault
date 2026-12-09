package com.suhasofficially.vault.utils

import android.content.Context

object OnboardingManager {
    private const val PREFS_NAME = "vault_prefs"
    private const val KEY_ONBOARDING_DONE = "onboarding_completed"
    private const val KEY_USER_NAME_SET = "user_name"
    private const val KEY_CURRENCY_SET = "currency_symbol"

    fun isOnboardingCompleted(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ONBOARDING_DONE, false)
    }

    fun markOnboardingCompleted(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ONBOARDING_DONE, true)
            .apply()
    }
}
