package com.zouhu.speedlimit.data.location

import android.content.Context
import com.zouhu.speedlimit.domain.engine.SpeedFilter
import com.zouhu.speedlimit.domain.model.GpsSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class LocationRepository(context: Context) {
    private val source = GnssLocationSource(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val _latest = MutableStateFlow(GpsSample())
    val latest: StateFlow<GpsSample> = _latest

    val filteredSpeedKmh: Double
        get() = SpeedFilter.filter(_latest.value.speedKmh)

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            source.samples().collect { _latest.value = it }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _latest.value = GpsSample()
    }
}