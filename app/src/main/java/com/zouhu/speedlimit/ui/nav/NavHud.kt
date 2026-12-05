package com.zouhu.speedlimit.ui.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zouhu.speedlimit.domain.engine.TrafficLightResolver
import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.LaneDirection
import com.zouhu.speedlimit.domain.model.NavEta
import com.zouhu.speedlimit.domain.model.NavLane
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
import com.zouhu.speedlimit.ui.component.SlmDialog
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
 * Pure visibility predicate for the conditional navigation recenter button:
 * hidden during normal car-follow and overview (where the bottom bar already shows "跟随"),
 * shown only after the user pans or pinches away from the car.
 */
internal fun shouldShowNavRecenter(navDetached: Boolean, fullView: Boolean): Boolean =
    navDetached && !fullView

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

/**
 * Full-width unified top guidance card combining the primary maneuver readout and the
 * embedded high-contrast lane tray into one balanced floating surface for glanceable driving.
 */
@Composable
private fun UnifiedNavGuideCard(
    turn: NavTurn?,
    lanes: List<NavLane>,
) {
    val colors = LocalSlmColors.current
    val reducedMotion = rememberReducedMotion()
    val sizeSpec = SlmMotion.motionOrSnap<IntSize>(reducedMotion, SlmMotion.snappySpring())
    val fadeInSpec = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeInSpec)
    val fadeOutSpec = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeOutSpec)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .slmFloatingCard(shape = SlmShapes.card, strongBorder = true),
    ) {
        if (turn != null) {
            val (distValue, distUnit) = formatNavTurnDistance(turn.distanceM)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ManeuverVectorIcon(maneuver = turn.maneuver, color = colors.accent, size = 52.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = distValue,
                            color = colors.text,
                            style = SlmTypeTokens.tabular.copy(
                                fontSize = 38.sp,
                                lineHeight = 40.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.03f).sp,
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = distUnit,
                            color = colors.muted,
                            style = SlmTypography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    if (turn.roadName.isNotBlank()) {
                        Text(
                            text = turn.roadName,
                            color = colors.text.copy(alpha = 0.88f),
                            style = SlmTypography.titleMedium.copy(
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = lanes.isNotEmpty(),
            enter = expandVertically(sizeSpec, expandFrom = Alignment.Top) + fadeIn(fadeInSpec),
            exit = shrinkVertically(sizeSpec, shrinkTowards = Alignment.Top) + fadeOut(fadeOutSpec),
        ) {
            Column(Modifier.fillMaxWidth()) {
                if (turn != null) {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.hairline)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface2)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NavLaneGuideRow(
                        lanes = lanes,
                        embedded = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun NavRecenterPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSlmColors.current
    val tint = colors.accent
    Row(
        modifier = modifier
            .height(46.dp)
            .slmFloatingCard(shape = SlmShapes.pill, strongBorder = true)
            .semantics { contentDescription = "回到车标跟随" }
            .slmPressable(
                role = Role.Button,
                onClickLabel = "回到车标跟随",
                onClick = onClick,
            )
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Spacer(
            modifier = Modifier
                .size(18.dp)
                .drawWithCache {
                    val r = size.minDimension / 2f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val strokeW = 1.9.dp.toPx()
                    val stroke = Stroke(strokeW)
                    val ticks = listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f).map { (dx, dy) ->
                        Offset(c.x + dx * r * 0.62f, c.y + dy * r * 0.62f) to
                            Offset(c.x + dx * r * 0.98f, c.y + dy * r * 0.98f)
                    }
                    onDrawBehind {
                        drawCircle(color = tint, radius = r * 0.42f, center = c, style = stroke)
                        drawCircle(color = tint, radius = r * 0.12f, center = c)
                        ticks.forEach { (start, end) ->
                            drawLine(
                                color = tint,
                                start = start,
                                end = end,
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                },
        )
        Text(
            text = "回正",
            color = colors.text,
            style = SlmTypography.labelLarge,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun EtaStrip(
    eta: NavEta?,
    fullView: Boolean,
    onToggleFullView: () -> Unit,
    onRequestExit: () -> Unit,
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
                    fontSize = 21.sp,
                    lineHeight = 25.sp,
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
                    fontSize = 13.5.sp,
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
            // Destructive styling clearly separates Exit from Overview during one-handed driving.
            Box(
                modifier = Modifier
                    .heightIn(min = SlmSpace.touchMin)
                    .clip(SlmShapes.md)
                    .background(colors.redDim)
                    .border(0.5.dp, colors.red.copy(alpha = 0.32f), SlmShapes.md)
                    .slmPressable(
                        onClickLabel = "退出导航",
                        onClick = onRequestExit,
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "退出",
                    color = colors.red,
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
    navDetached: Boolean = false,
    onNavRecenter: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalSlmColors.current
    var showExitConfirm by remember { mutableStateOf(false) }

    Box(modifier.fillMaxSize()) {
        NavAnimated(
            visible = nav.reroute || nav.arrived,
            fromTop = true,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 6.dp, start = 12.dp, end = 12.dp),
        ) {
            val accent = if (nav.arrived) colors.green else colors.amber
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .slmFloatingCard(shape = SlmShapes.md, strongBorder = false)
                    .border(0.5.dp, accent.copy(alpha = 0.55f), SlmShapes.md)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = if (nav.arrived) "已到达目的地" else "偏航 · 正在重新规划路线…",
                    color = accent,
                    style = SlmTypography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Unified full-width top guidance card (maneuver + embedded lane tray).
        NavAnimated(
            visible = (nav.turn != null || nav.lanes.isNotEmpty()) && !nav.reroute && !nav.arrived,
            fromTop = true,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 6.dp, start = 12.dp, end = 12.dp),
        ) {
            UnifiedNavGuideCard(turn = nav.turn, lanes = nav.lanes)
        }

        // Bottom HUD stack measured as a single Column instead of hardcoded bottom offsets:
        // guarantees a crisp gap between the speed/recenter row and EtaStrip across all font
        // scales and densities, and keeps alert capsules clear of both rows.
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val limit = nav.speedLimit?.takeIf { it > 0 }
                val overLimit = limit != null && nav.speedKmh > limit
                Row(
                    modifier = Modifier
                        .slmFloatingCard(shape = SlmShapes.lg, strongBorder = true)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.widthIn(min = 50.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = nav.speedKmh.toString(),
                            color = if (overLimit) colors.red else colors.text,
                            style = SlmTypeTokens.heroNumber(38.sp, FontWeight.Medium),
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "KM/H",
                            color = colors.muted,
                            style = SlmTypography.labelSmall.copy(letterSpacing = 1.4.sp),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(top = 2.dp, start = 0.7.dp),
                        )
                    }
                    if (limit != null) {
                        MiniLimitSign(limit, size = 42.dp)
                    }
                }

                NavAnimated(
                    visible = shouldShowNavRecenter(navDetached, nav.fullView),
                    fromTop = false,
                ) {
                    NavRecenterPill(onClick = onNavRecenter)
                }
            }

            Spacer(Modifier.height(10.dp))
            EtaStrip(
                eta = nav.eta,
                fullView = nav.fullView,
                onToggleFullView = onToggleFullView,
                onRequestExit = {
                    if (nav.arrived) {
                        onExit()
                    } else {
                        showExitConfirm = true
                    }
                },
            )
        }
    }

    if (showExitConfirm) {
        SlmDialog(
            title = "退出导航？",
            onDismiss = { showExitConfirm = false },
            confirmLabel = "退出",
            confirmDestructive = true,
            onConfirm = {
                showExitConfirm = false
                onExit()
            },
        ) {
            Text(
                text = "将结束当前路线引导并返回地图浏览。",
                color = colors.muted,
                style = SlmTypography.bodyMedium,
            )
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
