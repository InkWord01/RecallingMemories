package com.recallingmemories.wxapi

import android.app.Activity
import android.os.Bundle
import com.tencent.mm.opensdk.modelbase.BaseReq
import com.tencent.mm.opensdk.modelbase.BaseResp
import com.tencent.mm.opensdk.openapi.IWXAPI
import com.tencent.mm.opensdk.openapi.IWXAPIEventHandler
import com.tencent.mm.opensdk.openapi.WXAPIFactory

class WXEntryActivity : Activity(), IWXAPIEventHandler {
    private var wxApi: IWXAPI? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        wxApi = WXAPIFactory.createWXAPI(this, "wxYOUR_WECHAT_APP_ID", false)
        wxApi?.handleIntent(intent, this)
    }

    override fun onNewIntent(intent: android.content.Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        wxApi?.handleIntent(intent, this)
    }

    override fun onReq(baseReq: BaseReq?) {
        // WeChat sending request to app
    }

    override fun onResp(baseResp: BaseResp?) {
        // Handle WeChat response (login/share result)
        baseResp?.let {
            // Process result based on type
            when (it.errCode) {
                BaseResp.ErrCode.ERR_OK -> {
                    // Success
                }
                BaseResp.ErrCode.ERR_USER_CANCEL -> {
                    // User cancelled
                }
                BaseResp.ErrCode.ERR_AUTH_DENIED -> {
                    // Auth denied
                }
            }
        }
        finish()
    }
}
