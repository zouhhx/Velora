package com.zouhu.speedlimit.di

import android.content.Context
import com.zouhu.speedlimit.BuildConfig
import com.zouhu.speedlimit.data.gateway.GatewayApi
import com.zouhu.speedlimit.data.gateway.GatewayConfiguration
import com.zouhu.speedlimit.data.location.LocationRepository
import com.zouhu.speedlimit.data.map.baidu.BaiduCruiseApi
import com.zouhu.speedlimit.data.settings.SettingsRepository
import com.zouhu.speedlimit.provider.RemoteProvider
import com.zouhu.speedlimit.provider.SpeedLimitProvider
import com.zouhu.speedlimit.provider.baidu.BaiduCruiseProvider
import com.zouhu.speedlimit.provider.baidu.BaiduHorizonProvider
import com.zouhu.speedlimit.provider.baidu.MergedBaiduProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

object AppGraph {
    val providerFlow = MutableStateFlow<SpeedLimitProvider>(RemoteProvider(null))
    val provider: SpeedLimitProvider get() = providerFlow.value
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var locationRepo: LocationRepository? = null
    private var settingsRepo: SettingsRepository? = null
    private var initialized = false
    private var uiOwners = 0
    private var serviceActive = false
    private val active: Boolean get() = uiOwners > 0 || serviceActive

    fun locationRepository(context: Context): LocationRepository =
        locationRepo ?: LocationRepository(context.applicationContext).also { locationRepo = it }

    fun settingsRepository(context: Context): SettingsRepository =
        settingsRepo ?: SettingsRepository(context.applicationContext).also { settingsRepo = it }

    private fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        scope.launch {
            settingsRepository(context).settings
                .map { Triple(it.providerMode, it.gatewayUrl + "\u0000" + it.gatewayToken, it.directAk) }
                .distinctUntilChanged()
                .collect { (mode, gateway, ak) ->
                    when (mode) {
                        "direct", "simulation" -> useDirect(ak)
                        else -> {
                            val parts = gateway.split("\u0000", limit = 2)
                            useRemote(parts[0], parts.getOrElse(1) { "" })
                        }
                    }
                }
        }
    }

    private fun startProvider() {
        provider.connect()
        provider.startCruise()
        if (serviceActive) locationRepo?.latest?.value?.let { provider.updateLocation(it) }
    }

    private fun stopIfUnused() {
        if (!active) {
            provider.stopCruise()
            provider.disconnect()
        }
    }

    fun attachUi(context: Context) {
        uiOwners++
        initialize(context.applicationContext)
        startProvider()
    }

    fun detachUi() {
        uiOwners = (uiOwners - 1).coerceAtLeast(0)
        stopIfUnused()
    }

    fun attachService(context: Context) {
        serviceActive = true
        initialize(context.applicationContext)
        startProvider()
    }

    fun detachService() {
        serviceActive = false
        // Invalidate live road data when GPS stops, even if an activity still owns the provider.
        provider.updateLocation(com.zouhu.speedlimit.domain.model.GpsSample())
        stopIfUnused()
    }

    private fun switchProvider(next: SpeedLimitProvider) {
        val old = provider
        if (old === next) return
        old.stopCruise()
        old.disconnect()
        providerFlow.value = next
        if (active) startProvider()
    }

    fun useDirect(ak: String) {
        if (ak.isBlank()) {
            switchProvider(RemoteProvider(null))
            return
        }
        val http = BaiduCruiseProvider(BaiduCruiseApi(ak))
        val horizon = BaiduHorizonProvider(ak)
        switchProvider(MergedBaiduProvider(http, horizon))
    }

    fun useRemote(url: String, token: String) {
        val api = if (GatewayConfiguration.isValid(url, token, BuildConfig.DEBUG)) {
            GatewayApi(url, token, allowLocalHttp = BuildConfig.DEBUG)
        } else null
        switchProvider(RemoteProvider(api))
    }
}
