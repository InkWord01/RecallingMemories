package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EasterEggService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("recalling_memories_prefs", Context.MODE_PRIVATE)
    }

    companion object {
        private const val KEY_EGG_UNLOCKED = "easter_egg_unlocked"
        private const val KEY_DEBUG_UNLOCKED = "debug_unlocked"
    }

    val isEggUnlocked: Boolean
        get() = prefs.getBoolean(KEY_EGG_UNLOCKED, false)

    val isDebugUnlocked: Boolean
        get() = prefs.getBoolean(KEY_DEBUG_UNLOCKED, false)

    fun unlockEgg() {
        prefs.edit().putBoolean(KEY_EGG_UNLOCKED, true).apply()
    }

    fun unlockDebug() {
        prefs.edit().putBoolean(KEY_DEBUG_UNLOCKED, true).apply()
    }

    fun lockDebug() {
        prefs.edit().putBoolean(KEY_DEBUG_UNLOCKED, false).apply()
    }
}
