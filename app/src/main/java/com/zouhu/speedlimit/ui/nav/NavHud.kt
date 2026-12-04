package com.zouhu.speedlimit.ui.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zouhu.speedlimit.domain.engine.TrafficLightResolver
import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.LaneDirection
import com.zouhu.speedlimit.domain.model.NavEta
import com.zouhu.speedlimit.domain.model.NavTrafficLight
import com.zouhu.speedlimit.domain.model.NavTurn
import com.zouhu.speedlimit.domain.model.NavUiState
import com.zouhu.speedlimit.domain.model.TrafficLightInfo
import com.zouhu.speedlimit.domain.model.TrafficLightPhase
import com.zouhu.speedlimit.ui.component.CameraCapsule
import com.zouhu.speedlimit.ui.component.ManeuverVectorIcon
import com.zouhu.speedlimit.ui.component.MiniLimitSign
import com.zouhu.speedlimit.ui.component.NavLaneGuideRow
import com.zouhu.speedlimit.ui.component.SharedLaneGlyph
import com.zouhu.speedlimit.ui.component.TrafficLightCapsule
import com.zouhu.speedlimit.ui.component.resolveSharedLaneGlyph
import com.zouhu.speedlimit.ui.theme.LocalSlmColors
import com.zouhu.speedlimit.ui.theme.SlmMotion
import com.zouhu.speedlimit.ui.theme.SlmShapes
import com.zouhu.speedlimit.ui.theme.SlmSpace
import com.zouhu.speedlimit.ui.theme.SlmTypeTokens
import com.zouhu.speedlimit.ui.theme.SlmTypography
import com.zouhu.speedlimit.ui.theme.rememberReducedMotion
import com.zouhu.speedlimit.ui.theme.slmFloatingCard
import com.zouhu.speedlimit.ui.theme.slmPressable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Format turn distance so highway distances (e.g. 12.5 km) never overflow the turn card. */
internal fun formatNavTurnDistance(distanceM: Int): Pair<String, String> {
    val meters = distanceM.coerceAtLeast(0)
    return if (meters >= 1_000) {
        String.format(Locale.US, "%.1f", meters / 1_000.0) to " 公里"
    } else {
        meters.toString() to " 米"
    }
}

/** Format remaining duration concisely so long trips do not squeeze ETA buttons. */
internal fun formatNavEtaDuration(remainingSec: Int): String {
    val sec = remainingSec.coerceAtLeast(0)
    if (sec == 0) return "0 分钟"
    if (sec < 60) return "<1 分钟"
    val totalMin = sec / 60
    val hours = totalMin / 60
    val mins = totalMin % 60
    return when {
        hours <= 0 -> "$totalMin 分钟"
        mins == 0 -> "$hours 小时"
        else -> "$hours 小时 $mins 分钟"
    }
}

/** Format remaining route distance for the ETA strip. */
internal fun formatNavEtaDistance(distanceM: Int): String {
    val meters = distanceM.coerceAtLeast(0)
    return if (meters >= 1_000) {
        "${String.format(Locale.US, "%.1f", meters / 1_000.0)} 公里"
    } else {
        "$meters 米"
    }
}

/**
 * Which shape a lane box draws. Preserved in `com.zouhu.speedlimit.ui.nav` for unit tests
 * (`LaneGlyphTest`) and delegates directly to the unified `LaneGuide` glyph resolver.
 */
internal enum class LaneGlyph {
    STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, UTURN,
    FORK_LEFT, FORK_RIGHT, FORK_BOTH, DOUBLE_BRANCH, UTURN_COMBO,
}

internal fun laneGlyphFor(dirs: List<LaneDirection>): LaneGlyph = when (resolveSharedLaneGlyph(dirs)) {
    SharedLaneGlyph.STRAIGHT -> LaneGlyph.STRAIGHT
    SharedLaneGlyph.LEFT -> LaneGlyph.LEFT
    SharedLaneGlyph.RIGHT -> LaneGlyph.RIGHT
    SharedLaneGlyph.SLIGHT_LEFT -> LaneGlyph.SLIGHT_LEFT
    SharedLaneGlyph.SLIGHT_RIGHT -> LaneGlyph.SLIGHT_RIGHT
    SharedLaneGlyph.UTURN -> LaneGlyph.UTURN
    SharedLaneGlyph.FORK_LEFT -> LaneGlyph.FORK_LEFT
    SharedLaneGlyph.FORK_RIGHT -> LaneGlyph.FORK_RIGHT
    SharedLaneGlyph.FORK_BOTH -> LaneGlyph.FORK_BOTH
    SharedLaneGlyph.DOUBLE_BRANCH -> LaneGlyph.DOUBLE_BRANCH
    SharedLaneGlyph.UTURN_COMBO -> LaneGlyph.UTURN_COMBO
}

@Composable
private fun NavAnimated(
    visible: Boolean,
    modifier: Modifier = Modifier,
    fromTop: Boolean = true,
    content: @Composable () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val enterFade = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeInSpec)
    val exitFade = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeOutSpec)
    val enterScale = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.SnappySpring)
    val enterSlide = SlmMotion.motionOrSnap<IntOffset>(reducedMotion, SlmMotion.snappySpring())
    val exitScale = SlmMotion.motionOrSnap(reducedMotion, tween<Float>(140))

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(enterFade) +
            scaleIn(enterScale, initialScale = 0.95f) +
            slideInVertically(enterSlide) { if (fromTop) -it / 4 else it / 4 },
        exit = fadeOut(exitFade) +
            scaleOut(exitScale, targetScale = 0.96f),
    ) { content() }
}

@Composable
private fun TurnCard(turn: NavTurn) {
    val colors = LocalSlmColors.current
    val (distValue, distUnit) = formatNavTurnDistance(turn.distanceM)
    Row(
        Modifier
            .slmFloatingCard(shape = SlmShapes.lg, strongBorder = true)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ManeuverVectorIcon(maneuver = turn.maneuver, color = colors.accent, size = 56.dp)
        Column(Modifier.weight(1f, fill = false)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = distValue,
                    color = colors.text,
                    style = SlmTypography.displayLarge,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = distUnit,
                    color = colors.muted,
                    style = SlmTypography.bodyLarge,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
            if (turn.roadName.isNotBlank()) {
                Text(
                    text = turn.roadName,
                    color = colors.text.copy(alpha = 0.86f),
                    style = SlmTypography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun EtaStrip(
    eta: NavEta?,
    fullView: Boolean,
    onToggleFullView: () -> Unit,
    onExit: () -> Unit,
) {
    val colors = LocalSlmColors.current
    val reducedMotion = rememberReducedMotion()
    // Keyed on the resolved Locale: once `locale` is declared in configChanges the
    // Activity is no longer recreated on a language change, so an unkeyed formatter
    // would keep the previous locale's pattern for the whole composition.
    val arrivalLocale = Locale.getDefault()
    val fmt = remember(arrivalLocale) { SimpleDateFormat("HH:mm", arrivalLocale) }
    val colorSpec = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.ThemeColorSpec)
    val overviewBg by animateColorAsState(
        targetValue = if (fullView) colors.accentDim else colors.surface2,
        animationSpec = colorSpec,
        label = "etaOverviewBg",
    )
    val overviewFg by animateColorAsState(
        targetValue = if (fullView) colors.accent else colors.text,
        animationSpec = colorSpec,
        label = "etaOverviewFg",
    )
    val overviewBorder by animateColorAsState(
        targetValue = if (fullView) colors.accent else Color.Transparent,
        animationSpec = colorSpec,
        label = "etaOverviewBorder",
    )

    // Concentric radii: 24dp outer card = 10dp padding + 14dp inner action buttons.
    Row(
        Modifier
            .fillMaxWidth()
            .slmFloatingCard(shape = SlmShapes.card, strongBorder = true)
            .padding(SlmSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SlmSpace.sm),
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(start = 6.dp),
        ) {
            Text(
                text = if (eta != null) formatNavEtaDuration(eta.remainingSec) else "--",
                color = colors.text,
                style = SlmTypeTokens.tabular.copy(
                    fontSize = 19.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (eta != null) {
                    "${formatNavEtaDistance(eta.distanceM)} · ${fmt.format(Date(eta.arrivalEpoch))} 到达"
                } else {
                    ""
                },
                color = colors.muted,
                style = SlmTypeTokens.tabular.copy(
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = SlmSpace.touchMin)
                    .clip(SlmShapes.md)
                    .background(overviewBg)
                    .border(0.5.dp, overviewBorder, SlmShapes.md)
                    .slmPressable(
                        onClickLabel = if (fullView) "回到跟随视角" else "查看路线总览",
                        onClick = onToggleFullView,
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (fullView) "跟随" else "总览",
                    color = overviewFg,
                    style = SlmTypography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Box(
                modifier = Modifier
                    .heightIn(min = SlmSpace.touchMin)
                    .clip(SlmShapes.md)
                    .background(colors.surface2)
                    .slmPressable(
                        onClickLabel = "退出导航",
                        onClick = onExit,
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "退出",
                    color = colors.text,
                    style = SlmTypography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
fun NavHud(
    nav: NavUiState,
    onExit: () -> Unit,
    onToggleFullView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSlmColors.current
    Box(modifier.fillMaxSize()) {
        NavAnimated(
            visible = nav.reroute || nav.arrived,
            fromTop = true,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 14.dp, start = 14.dp, end = 14.dp),
        ) {
            val accent = if (nav.arrived) colors.green else colors.amber
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .slmFloatingCard(shape = SlmShapes.md, strongBorder = false)
                    .border(0.5.dp, accent.copy(alpha = 0.55f), SlmShapes.md)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
            ) {
                Text(
                    text = if (nav.arrived) "已到达目的地" else "偏航 · 正在重新规划路线…",
                    color = accent,
                    style = SlmTypography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Turn card and lane row share a column with symmetric horizontal margins so long
        // road names and wide multi-lane junctions never clip past the right screen edge.
        Column(
            Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(top = 14.dp, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NavAnimated(visible = nav.turn != null && !nav.reroute && !nav.arrived, fromTop = true) {
                nav.turn?.let { TurnCard(it) }
            }
            NavAnimated(visible = nav.lanes.isNotEmpty() && !nav.reroute && !nav.arrived, fromTop = true) {
                NavLaneGuideRow(lanes = nav.lanes)
            }
        }

        // Bottom HUD stack measured as a single Column instead of hardcoded bottom offsets:
        // guarantees a crisp gap between the speed card and EtaStrip across all font scales
        // and densities, and keeps alert capsules clear of both the speed card and ETA bar.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(14.dp),
        ) {
            val camType = nav.camera?.type ?: CameraType.OTHER
            val camLabel = when (camType) {
                CameraType.SPEED -> "测速"
                CameraType.MOBILE -> "移动测速"
                CameraType.INTERVAL -> "区间测速"
                CameraType.OTHER -> "电子眼"
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CameraCapsule(
                    visible = nav.camera != null && !nav.arrived,
                    cameraType = camType,
                    distText = "${nav.camera?.distanceM ?: 0}m",
                    label = camLabel,
                    limit = nav.camera?.limit,
                    compact = true,
                )
                TrafficLightCapsule(
                    info = navTrafficLightInfo(nav.trafficLight),
                    compact = true,
                )
            }

            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    Modifier
                        .widthIn(min = 66.dp)
                        .slmFloatingCard(shape = SlmShapes.lg, strongBorder = true)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = nav.speedKmh.toString(),
                        color = colors.text,
                        style = SlmTypeTokens.heroNumber(34.sp, FontWeight.Light),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = "KM/H",
                        color = colors.muted,
                        style = SlmTypography.labelSmall.copy(letterSpacing = 1.5.sp),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(top = 2.dp, start = 0.75.dp),
                    )
                }
                MiniLimitSign(nav.speedLimit, size = 38.dp)
            }

            Spacer(Modifier.height(10.dp))
            EtaStrip(nav.eta, nav.fullView, onToggleFullView, onExit)
        }
    }
}

/**
 * Navi light -> shared capsule model.
 *
 * The timestamp must come from the reading, not from composition: keying the capsule on
 * a fresh `now` restarts the countdown whenever an unrelated HUD field changes (VA-L03).
 * `distanceM` is only the capsule's range gate here, not a displayed distance.
 */
internal fun navTrafficLightInfo(tl: NavTrafficLight?): TrafficLightInfo? {
    if (tl == null) return null
    val countdown = tl.countdownSec
    return TrafficLightInfo(
        distanceM = 0.0,
        timestampMs = tl.receivedAtMs,
        phases = listOf(
            TrafficLightPhase(
                tl.state,
                countdown ?: TrafficLightResolver.UNKNOWN_COUNTDOWN,
                (countdown ?: 60) + 1,
            ),
        ),
    )
}
