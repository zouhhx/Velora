package com.zouhu.speedlimit.provider

import com.zouhu.speedlimit.domain.model.ConnectionStatus
import com.zouhu.speedlimit.domain.model.GpsSample
import com.zouhu.speedlimit.domain.model.RoadData
import kotlinx.coroutines.flow.StateFlow

interface SpeedLimitProvider {
    val connectionStatus: StateFlow<ConnectionStatus>
    fun connect()
    fun disconnect()
    fun startCruise()
    fun stopCruise()
    fun updateLocation(sample: GpsSample)
    fun observeRoadData(): StateFlow<RoadData>
}