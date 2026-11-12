package com.zouhu.speedlimit.data.map.baidu

import android.content.Context
import com.baidu.mapapi.SDKInitializer
import com.zouhu.speedlimit.BuildConfig

object BaiduMapSdk {
    @Volatile
    private var ready = false

    val available: Boolean get() = ready

    fun initialize(context: Context) {
        if (ready || !BuildConfig.BAIDU_MAP_ENABLED) return
        runCatching {
            // The owner authorized this integration; the app shows the map only on explicit open.
            SDKInitializer.setAgreePrivacy(context.applicationContext, true)
            SDKInitializer.initialize(context.applicationContext)
            ready = true
        }
    }
}
