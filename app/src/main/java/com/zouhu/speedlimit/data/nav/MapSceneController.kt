package com.zouhu.speedlimit.data.nav

import android.content.Context
import android.content.res.Configuration
import com.baidu.mapsdkplatform.comapi.commonutils.DayNightModeManager
import com.baidu.navisdk.adapter.BaiduNaviManagerFactory
import com.baidu.navisdk.comapi.mapcontrol.BNMapController

/**
 * Controls the *shared* Baidu map engine that both the map-SDK view and the navi engine
 * render into.
 *
 * Confirmed on device (2026-11-15/16):
 *  - Navigation switches the engine into a "nav scene": tilted camera, navi palette,
 *    highlighted route layer and the navi car logo. `onDestroy(false)` does not undo it,
 *    so the cruise map (and the home corner map) kept rendering the nav scene — dark,
 *    with a leftover green route and the car cursor.
 *  - The palette is ours to choose via [BNMapController.setDayNightMode]; the SDK's own
 *    day/night logic re-decides by wall-clock time unless we re-assert.
 *
 * Layer ids are intentionally not passed to `clearLayer`: those constants are not
 * documented and a wrong id clears the wrong layer. Car logo + car result layer are
 * explicit, reversible APIs; the route itself is dropped by `onDestroy`.
 */
object MapSceneController {
    const val MODE_DAY = "day"
    const val MODE_NIGHT = "night"
    const val MODE_SYSTEM = "system"

    // com.baidu.navisdk.comapi.mapcontrol.MapParams.Const.MapStyleMode
    private const val STYLE_MAP_DAY = 2
    private const val STYLE_NAV_DAY = 4
    private const val STYLE_NAV_NIGHT = 5

    fun isValidMode(mode: String): Boolean = mode in setOf(MODE_DAY, MODE_NIGHT, MODE_SYSTEM)

    /** "system" follows the phone's dark-mode flag; never the clock. */
    fun naviStyle(context: Context, mode: String): Int = when (mode) {
        MODE_DAY -> STYLE_NAV_DAY
        MODE_NIGHT -> STYLE_NAV_NIGHT
        else -> {
            val night = (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            if (night) STYLE_NAV_NIGHT else STYLE_NAV_DAY
        }
    }

    /**
     * Entering navigation: the engine is shared with cruise and the previous session left
     * it flat, so clear the 2D flag and restore the car visuals before the guide renders
     * its first frame.
     */
    fun enterNaviScene() {
        val c = controller() ?: return
        runCatching { c.setMap2DLook(false) }
            .onFailure { NavTrace.log("SCENE", "enter: setMap2DLook threw ${it.javaClass.simpleName}") }
        runCatching { c.setCarLogoVisible(true) }
        runCatching { c.showCarResultLayer(true) }
        NavTrace.log("SCENE", "enter nav scene 2d=false carLogo=true")
    }

    /**
     * Apply the user's choice to the navi map. Called before the guide is created, right
     * after it is created, and again after onStart — the SDK re-applies its own auto
     * decision at several points, so one call is not enough.
     */
    fun applyNaviDayNight(context: Context, mode: String): Boolean {
        val style = naviStyle(context, mode)
        val c = controller()
        val applied = runCatching { c?.setDayNightMode(style) ?: false }
            .onFailure { NavTrace.log("SCENE", "setDayNightMode($style) threw ${it.javaClass.simpleName}") }
            .getOrDefault(false)
        NavTrace.log(
            "SCENE",
            "navi dayNight mode=$mode style=$style applied=$applied mapSdkMode=${mapSdkMode()}",
        )
        return applied
    }

    /**
     * Hand the engine back to cruise. Called twice per session on purpose (P1 timing):
     *  - `pre-destroy`: while the engine still accepts layer calls;
     *  - `post-destroy`: after teardown, because the SDK's async teardown can put the car
     *    logo / navi palette back.
     */
    fun restoreCruiseScene(stage: String) {
        val c = controller()
        if (c == null) {
            NavTrace.log("SCENE", "restore($stage) skipped: controller unavailable")
            return
        }
        val logo = runCatching { c.setCarLogoVisible(false) }.getOrDefault(false)
        runCatching { c.showCarResultLayer(false) }
            .onFailure { NavTrace.log("SCENE", "restore($stage) showCarResultLayer threw ${it.javaClass.simpleName}") }
        runCatching { c.setMap2DLook(true) }
            .onFailure { NavTrace.log("SCENE", "restore($stage) setMap2DLook threw ${it.javaClass.simpleName}") }
        val day = runCatching { c.setDayNightMode(STYLE_MAP_DAY) }.getOrDefault(false)
        NavTrace.log(
            "SCENE",
            "restore($stage) carLogoOff=$logo map2d=true mapDay=$day mapSdkMode=${mapSdkMode()}",
        )
    }

    /**
     * Navi guidance zoom. The SDK's own guidance default is level 18
     * (`MapParams.Const.NAV_DEFAULT_SCALE_LEVEL_GUIDE`); the map was instead sitting at
     * the minimum guide level (~15), which is exactly where the lane-level road detail
     * disappears. Applied a couple of times at start, never continuously.
     */
    fun applyNaviZoom(level: Float = 18f): Boolean {
        val c = controller() ?: return false
        val ok = runCatching { c.setLevel(level) }
            .onFailure { NavTrace.log("SCENE", "setLevel threw ${it.javaClass.simpleName}") }
            .isSuccess
        val now = runCatching { c.mapLevel }.getOrNull()
        NavTrace.log("SCENE", "navi level=$level applied=$ok now=$now")
        return ok
    }

    /**
     * Stop the guidance camera from pulling itself back out.
     *
     * Symptoms this targets: the map opens zoomed out, and any manual zoom-in is
     * reverted a moment later. Both point at the engine's overview/auto-zoom logic
     * rather than at our own camera writes (which are disabled during guidance).
     */
    /**
     * Turn the engine's "zoom back out to the overview" behaviour on or off.
     *
     * On while driving (so a manual zoom is not reverted), off while the user is in the
     * explicit 总览 mode (so the overview itself is allowed to fit the whole route).
     */
    fun setOverviewAutoZoomInterrupted(interrupted: Boolean) {
        val c = controller() ?: return
        runCatching { c.setInterruptOverviewAutoZoom(interrupted) }
            .onFailure { NavTrace.log("SCENE", "interruptOverview threw ${it.javaClass.simpleName}") }
        NavTrace.log("SCENE", "interruptOverviewAutoZoom=$interrupted")
    }

    fun pinNaviView() {
        val c = controller() ?: return
        val setting = runCatching { BaiduNaviManagerFactory.getProfessionalNaviSettingManager() }
            .getOrNull()
        val autoBefore = if (setting != null) {
            runCatching { "${setting.isAutoScale(0)}/${setting.isAutoScale(1)}" }.getOrElse { "n/a" }
        } else "n/a"
        setOverviewAutoZoomInterrupted(true)
        val autoOff = if (setting != null) {
            runCatching { setting.setAutoScale(false, 0) }
                .onFailure { NavTrace.log("SCENE", "setAutoScale threw ${it.javaClass.simpleName}") }
                .isSuccess
        } else false
        val levelled = applyNaviZoom()
        NavTrace.log(
            "SCENE",
            "pin autoBefore=$autoBefore autoScaleOff=$autoOff level=$levelled",
        )
    }

    private fun controller(): BNMapController? = runCatching { BNMapController.getInstance() }
        .onFailure { NavTrace.log("SCENE", "controller unavailable: ${it.javaClass.simpleName}") }
        .getOrNull()

    /** Map-SDK global day/night mode, diagnostics only. 1=day 2=night 3=auto. */
    private fun mapSdkMode(): String = runCatching {
        DayNightModeManager.getInstance().currentMode.toString()
    }.getOrElse { "n/a" }
}
