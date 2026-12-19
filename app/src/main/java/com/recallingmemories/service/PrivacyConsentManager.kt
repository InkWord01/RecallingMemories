package com.recallingmemories.service

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.amap.api.location.AMapLocationClient
import com.amap.api.maps.MapsInitializer

/**
 * 隐私合规状态与高德 SDK 初始化门槛。
 *
 * 高德地图/定位 SDK 要求用户在充分知情后主动同意，才能调用隐私合规接口并初始化 SDK。
 * 未同意前，应用只提供本地功能，不初始化高德 SDK；用户可在地图页再次主动同意。
 */
object PrivacyConsentManager {
    private const val TAG = "PrivacyConsent"
    private const val PREFS = "recalling_memories_prefs"
    private const val KEY_DECIDED = "privacy_consent_decided"
    private const val KEY_ACCEPTED = "privacy_consent_accepted"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasDecided(context: Context): Boolean = prefs(context).getBoolean(KEY_DECIDED, false)

    fun isAccepted(context: Context): Boolean = prefs(context).getBoolean(KEY_ACCEPTED, false)

    /** 用户明确同意高德 SDK 隐私说明后调用：先完成 SDK 合规声明，再同步落盘同意状态。 */
    fun accept(context: Context): Boolean {
        val appContext = context.applicationContext
        return try {
            applyAmapPrivacy(appContext)
            prefs(appContext).edit()
                .putBoolean(KEY_DECIDED, true)
                .putBoolean(KEY_ACCEPTED, true)
                .commit()
        } catch (t: Throwable) {
            Log.e(TAG, "初始化高德隐私合规声明失败", t)
            false
        }
    }

    /** 用户选择仅使用本地功能：不初始化高德 SDK，只记录已完成选择。 */
    fun declineLocalOnly(context: Context) {
        prefs(context.applicationContext).edit()
            .putBoolean(KEY_DECIDED, true)
            .putBoolean(KEY_ACCEPTED, false)
            .commit()
    }

    /** 地图/定位能力调用前的守门：未同意则返回 false，不触碰高德 SDK。 */
    fun ensureSdkPrivacyAgreed(context: Context): Boolean {
        val appContext = context.applicationContext
        if (!isAccepted(appContext)) return false
        return try {
            applyAmapPrivacy(appContext)
            true
        } catch (t: Throwable) {
            Log.e(TAG, "高德隐私合规声明失败", t)
            false
        }
    }

    private fun applyAmapPrivacy(context: Context) {
        MapsInitializer.updatePrivacyShow(context, true, true)
        MapsInitializer.updatePrivacyAgree(context, true)
        AMapLocationClient.updatePrivacyShow(context, true, true)
        AMapLocationClient.updatePrivacyAgree(context, true)
    }
}