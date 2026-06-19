package com.recallingmemories.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import com.tencent.mm.opensdk.modelmsg.SendMessageToWX
import com.tencent.mm.opensdk.modelmsg.WXImageObject
import com.tencent.mm.opensdk.modelmsg.WXMediaMessage
import com.tencent.mm.opensdk.modelbase.BaseReq
import com.tencent.mm.opensdk.modelbase.BaseResp
import com.tencent.mm.opensdk.openapi.IWXAPI
import com.tencent.mm.opensdk.openapi.IWXAPIEventHandler
import com.tencent.mm.opensdk.openapi.WXAPIFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

@Singleton
class WeChatService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var wxApi: IWXAPI? = null

    var lastAuthCode: String? = null
        private set

    val isWeChatInstalled: Boolean
        get() = wxApi?.isWXAppInstalled ?: false

    init {
        try {
            val appId = context.getString(
                context.resources.getIdentifier(
                    "wechat_app_id", "string", context.packageName
                ).takeIf { it != 0 } ?: 0
            ).ifBlank { "wxYOUR_WECHAT_APP_ID" }

            wxApi = WXAPIFactory.createWXAPI(context, appId, false)
            wxApi?.registerApp(appId)
        } catch (e: Exception) {
            wxApi = null
        }
    }

    suspend fun authLogin(): Result<String> {
        if (!isWeChatInstalled) {
            return Result.failure(Exception("尚未安装微信"))
        }

        return try {
            val code = suspendCancellableCoroutine { cont ->
                // TODO: Implement actual WeChat auth flow
                cont.resume("")
            }
            if (code.isNotEmpty()) {
                lastAuthCode = code
                Result.success(code)
            } else {
                Result.failure(Exception("用户拒绝授权"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun shareImage(imageData: ByteArray, scene: SharingScene): Boolean {
        if (!isWeChatInstalled) return false

        return try {
            val imageObject = WXImageObject().apply {
                this.imageData = imageData
            }

            val message = WXMediaMessage().apply {
                mediaObject = imageObject
                title = "拾忆"
            }

            val req = SendMessageToWX.Req().apply {
                this.message = message
                this.scene = when (scene) {
                    SharingScene.FRIEND -> 0
                    SharingScene.TIMELINE -> 1
                    SharingScene.FAVORITE -> 2
                }
            }

            wxApi?.sendReq(req)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun signOut() {
        lastAuthCode = null
    }

    enum class SharingScene {
        FRIEND,
        TIMELINE,
        FAVORITE
    }
}
