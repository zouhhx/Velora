package com.zouhu.speedlimit.ui.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zouhu.speedlimit.domain.model.LaneDirection
import com.zouhu.speedlimit.domain.model.NavEta
import com.zouhu.speedlimit.domain.model.NavLane
import com.zouhu.speedlimit.domain.model.NavManeuver
import com.zouhu.speedlimit.domain.model.NavTurn
import com.zouhu.speedlimit.domain.model.NavUiState
import com.zouhu.speedlimit.domain.engine.TrafficLightResolver
import com.zouhu.speedlimit.domain.model.NavTrafficLight
import com.zouhu.speedlimit.domain.model.TrafficLightInfo
import com.zouhu.speedlimit.domain.model.TrafficLightPhase
import com.zouhu.speedlimit.ui.component.CameraCapsule
import com.zouhu.speedlimit.ui.component.MiniLimitSign
import com.zouhu.speedlimit.ui.component.TrafficLightCapsule
import com.zouhu.speedlimit.ui.theme.LocalSlmColors
import com.zouhu.speedlimit.ui.theme.LocalSlmDarkTheme
import com.zouhu.speedlimit.ui.theme.SlmColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SlmEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Crisp floating-card border across both bright day maps and dark night maps. */
private fun hudCardBorder(colors: SlmColors, isDark: Boolean): Color =
    colors.text.copy(alpha = if (isDark) 0.22f else 0.16f)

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
 * All arrow geometry lives here, normalised to 0..1 and stroked with a heavy round cap.
 *
 * Everything is drawn as a vector rather than a text glyph: a "←" has a hairline stroke
 * that stays thin at any font size, and text glyphs cannot express "straight or right"
 * as one shape. The same stroke weight is reused by the turn card and the lane row so
 * the two no longer look like they came from different apps.
 */
private fun maneuverPath(p: Path, m: NavManeuver, w: Float, h: Float) {
    fun move(x: Float, y: Float) = p.moveTo(x * w, y * h)
    fun line(x: Float, y: Float) = p.lineTo(x * w, y * h)
    fun quad(cx: Float, cy: Float, x: Float, y: Float) = p.quadraticBezierTo(cx * w, cy * h, x * w, y * h)
    when (m) {
        NavManeuver.ARRIVE -> {
            move(0.36f, 0.88f); line(0.36f, 0.18f)
            move(0.36f, 0.20f); line(0.74f, 0.33f); line(0.36f, 0.46f)
        }
        NavManeuver.LEFT -> {
            // Smooth 90-degree road elbow with generous stem height and open arrowhead clearance.
            move(0.68f, 0.88f); line(0.68f, 0.54f)
            quad(0.68f, 0.38f, 0.52f, 0.38f); line(0.22f, 0.38f)
            move(0.38f, 0.21f); line(0.20f, 0.38f); line(0.38f, 0.55f)
        }
        NavManeuver.RIGHT -> {
            move(0.32f, 0.88f); line(0.32f, 0.54f)
            quad(0.32f, 0.38f, 0.48f, 0.38f); line(0.78f, 0.38f)
            move(0.62f, 0.21f); line(0.80f, 0.38f); line(0.62f, 0.55f)
        }
        NavManeuver.SLIGHT_LEFT -> {
            // Vertical approach curving smoothly 45 degrees up-left.
            move(0.64f, 0.88f); line(0.64f, 0.62f)
            quad(0.64f, 0.50f, 0.54f, 0.40f); line(0.30f, 0.22f)
            move(0.31f, 0.42f); line(0.28f, 0.20f); line(0.50f, 0.21f)
        }
        NavManeuver.SLIGHT_RIGHT -> {
            move(0.36f, 0.88f); line(0.36f, 0.62f)
            quad(0.36f, 0.50f, 0.46f, 0.40f); line(0.70f, 0.22f)
            move(0.50f, 0.21f); line(0.72f, 0.20f); line(0.69f, 0.42f)
        }
        NavManeuver.UTURN -> {
            move(0.68f, 0.88f); line(0.68f, 0.44f)
            p.cubicTo(0.68f * w, 0.16f * h, 0.32f * w, 0.16f * h, 0.32f * w, 0.44f * h)
            line(0.32f, 0.66f)
            move(0.17f, 0.52f); line(0.32f, 0.69f); line(0.47f, 0.52f)
        }
        NavManeuver.ROUNDABOUT -> {
            p.addArc(
                androidx.compose.ui.geometry.Rect(0.22f * w, 0.22f * h, 0.78f * w, 0.78f * h),
                125f, 280f,
            )
            move(0.36f, 0.12f); line(0.60f, 0.22f); line(0.40f, 0.35f)
        }
        else -> {
            move(0.50f, 0.88f); line(0.50f, 0.20f)
            move(0.29f, 0.40f); line(0.50f, 0.18f); line(0.71f, 0.40f)
        }
    }
}

/**
 * "Straight *or* left/right" lane glyph: a clean through shaft paired with a smooth 90-degree
 * horizontal turn elbow branching off mid-shaft, matching standard road-lane markings.
 */
private fun forkPath(p: Path, w: Float, h: Float, toRight: Boolean) {
    val s = if (toRight) 1f else -1f
    val trunk = if (toRight) 0.35f else 0.65f
    fun move(x: Float, y: Float) = p.moveTo(x * w, y * h)
    fun line(x: Float, y: Float) = p.lineTo(x * w, y * h)
    fun quad(cx: Float, cy: Float, x: Float, y: Float) = p.quadraticBezierTo(cx * w, cy * h, x * w, y * h)
    // Through movement.
    move(trunk, 0.88f); line(trunk, 0.18f)
    move(trunk - 0.15f, 0.34f); line(trunk, 0.17f); line(trunk + 0.15f, 0.34f)
    // Smooth 90-degree horizontal turn arm leaving the shaft.
    val armY = 0.49f
    val tipX = if (toRight) 0.84f else 0.16f
    move(trunk, 0.66f)
    quad(trunk, armY, trunk + s * 0.18f, armY)
    line(tipX, armY)
    val wingX = tipX - s * 0.15f
    move(wingX, armY - 0.13f); line(tipX, armY); line(wingX, armY + 0.13f)
}

/** Straight + left + right: one through shaft with symmetric 90-degree left/right elbows. */
private fun forkBothPath(p: Path, w: Float, h: Float) {
    fun move(x: Float, y: Float) = p.moveTo(x * w, y * h)
    fun line(x: Float, y: Float) = p.lineTo(x * w, y * h)
    fun quad(cx: Float, cy: Float, x: Float, y: Float) = p.quadraticBezierTo(cx * w, cy * h, x * w, y * h)
    move(0.50f, 0.88f); line(0.50f, 0.18f)
    move(0.36f, 0.33f); line(0.50f, 0.17f); line(0.64f, 0.33f)

    val armY = 0.50f
    // Left 90-degree branch.
    move(0.50f, 0.66f); quad(0.50f, armY, 0.34f, armY); line(0.14f, armY)
    move(0.27f, armY - 0.12f); line(0.13f, armY); line(0.27f, armY + 0.12f)
    // Right 90-degree branch.
    move(0.50f, 0.66f); quad(0.50f, armY, 0.66f, armY); line(0.86f, armY)
    move(0.73f, armY - 0.12f); line(0.87f, armY); line(0.73f, armY + 0.12f)
}

/**
 * Left *or* right with no through movement (T-junction): one vertical stem splitting cleanly
 * via smooth 90-degree elbows into horizontal left and right arrows, instead of a 45-degree V.
 */
private fun doubleBranchPath(p: Path, w: Float, h: Float) {
    fun move(x: Float, y: Float) = p.moveTo(x * w, y * h)
    fun line(x: Float, y: Float) = p.lineTo(x * w, y * h)
    fun quad(cx: Float, cy: Float, x: Float, y: Float) = p.quadraticBezierTo(cx * w, cy * h, x * w, y * h)
    val armY = 0.42f
    // Shared approach stem.
    move(0.50f, 0.88f); line(0.50f, 0.56f)
    // Smooth 90-degree left arm.
    move(0.50f, 0.58f); quad(0.50f, armY, 0.34f, armY); line(0.16f, armY)
    move(0.30f, armY - 0.14f); line(0.14f, armY); line(0.30f, armY + 0.14f)
    // Smooth 90-degree right arm.
    move(0.50f, 0.58f); quad(0.50f, armY, 0.66f, armY); line(0.84f, armY)
    move(0.70f, armY - 0.14f); line(0.86f, armY); line(0.70f, armY + 0.14f)
}

/**
 * Which shape a lane box draws. Pure so the mapping can be unit-tested — getting this
 * wrong points the driver the wrong way (left+right used to render as straight+right,
 * and any unlisted mix fell back to a plain straight arrow).
 */
internal enum class LaneGlyph {
    STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, UTURN,
    FORK_LEFT, FORK_RIGHT, FORK_BOTH, DOUBLE_BRANCH, UTURN_COMBO,
}

internal fun laneGlyphFor(dirs: List<LaneDirection>): LaneGlyph {
    val set = dirs.toSet()
    if (set.isEmpty()) return LaneGlyph.STRAIGHT
    if (set.size == 1) return when (dirs.first()) {
        LaneDirection.LEFT -> LaneGlyph.LEFT
        LaneDirection.RIGHT -> LaneGlyph.RIGHT
        LaneDirection.SLIGHT_LEFT -> LaneGlyph.SLIGHT_LEFT
        LaneDirection.SLIGHT_RIGHT -> LaneGlyph.SLIGHT_RIGHT
        LaneDirection.UTURN -> LaneGlyph.UTURN
        else -> LaneGlyph.STRAIGHT
    }
    val straight = LaneDirection.STRAIGHT in set
    val left = set.any { it == LaneDirection.LEFT || it == LaneDirection.SLIGHT_LEFT }
    val right = set.any { it == LaneDirection.RIGHT || it == LaneDirection.SLIGHT_RIGHT }
    return when {
        LaneDirection.UTURN in set -> LaneGlyph.UTURN_COMBO
        straight && left && right -> LaneGlyph.FORK_BOTH
        straight && right -> LaneGlyph.FORK_RIGHT
        straight && left -> LaneGlyph.FORK_LEFT
        left && right -> LaneGlyph.DOUBLE_BRANCH
        // Unknown mix (slight-left + slight-right): keep the primary movement.
        else -> dirs.first().toManeuverGlyph()
    }
}

private fun LaneDirection.toManeuverGlyph(): LaneGlyph = when (this) {
    LaneDirection.LEFT -> LaneGlyph.LEFT
    LaneDirection.RIGHT -> LaneGlyph.RIGHT
    LaneDirection.SLIGHT_LEFT -> LaneGlyph.SLIGHT_LEFT
    LaneDirection.SLIGHT_RIGHT -> LaneGlyph.SLIGHT_RIGHT
    LaneDirection.UTURN -> LaneGlyph.UTURN
    else -> LaneGlyph.STRAIGHT
}

@Composable
private fun ManeuverIcon(m: NavManeuver, color: Color, size: Dp = 56.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path()
        maneuverPath(p, m, w, h)
        drawPath(
            p,
            color,
            style = Stroke(width = w * 0.125f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun LaneIcon(dirs: List<LaneDirection>, color: Color, size: Dp = 32.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val set = dirs.toSet()
        val straight = LaneDirection.STRAIGHT in set
        val left = set.any { it == LaneDirection.LEFT || it == LaneDirection.SLIGHT_LEFT }
        val right = set.any { it == LaneDirection.RIGHT || it == LaneDirection.SLIGHT_RIGHT }
        val uturn = LaneDirection.UTURN in set

        // Thinner relative stroke than the turn card keeps multi-branch lane arrows crisp.
        fun emit(p: Path, aw: Float) {
            drawPath(
                p,
                color,
                style = Stroke(width = aw * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        when (laneGlyphFor(dirs)) {
            LaneGlyph.STRAIGHT -> {
                val p = Path(); maneuverPath(p, NavManeuver.STRAIGHT, w, h); emit(p, w)
            }
            LaneGlyph.LEFT -> {
                val p = Path(); maneuverPath(p, NavManeuver.LEFT, w, h); emit(p, w)
            }
            LaneGlyph.RIGHT -> {
                val p = Path(); maneuverPath(p, NavManeuver.RIGHT, w, h); emit(p, w)
            }
            LaneGlyph.SLIGHT_LEFT -> {
                val p = Path(); maneuverPath(p, NavManeuver.SLIGHT_LEFT, w, h); emit(p, w)
            }
            LaneGlyph.SLIGHT_RIGHT -> {
                val p = Path(); maneuverPath(p, NavManeuver.SLIGHT_RIGHT, w, h); emit(p, w)
            }
            LaneGlyph.UTURN -> {
                val p = Path(); maneuverPath(p, NavManeuver.UTURN, w, h); emit(p, w)
            }
            LaneGlyph.FORK_LEFT -> {
                val p = Path(); forkPath(p, w, h, toRight = false); emit(p, w)
            }
            LaneGlyph.FORK_RIGHT -> {
                val p = Path(); forkPath(p, w, h, toRight = true); emit(p, w)
            }
            LaneGlyph.FORK_BOTH -> {
                val p = Path(); forkBothPath(p, w, h); emit(p, w)
            }
            LaneGlyph.DOUBLE_BRANCH -> {
                val p = Path(); doubleBranchPath(p, w, h); emit(p, w)
            }
            LaneGlyph.UTURN_COMBO -> {
                // U-turn plus the other movement, side by side at reduced size — never
                // silently drop a direction.
                val second = set.firstOrNull { it != LaneDirection.UTURN }
                val aw = w * 0.54f
                val p1 = Path(); maneuverPath(p1, NavManeuver.UTURN, aw, h); emit(p1, aw)
                if (second != null) {
                    val p2 = Path(); maneuverPath(p2, second.toManeuver(), aw, h)
                    translate(left = w - aw) { emit(p2, aw) }
                }
            }
        }
    }
}

private fun LaneDirection.toManeuver(): NavManeuver = when (this) {
    LaneDirection.LEFT -> NavManeuver.LEFT
    LaneDirection.RIGHT -> NavManeuver.RIGHT
    LaneDirection.SLIGHT_LEFT -> NavManeuver.SLIGHT_LEFT
    LaneDirection.SLIGHT_RIGHT -> NavManeuver.SLIGHT_RIGHT
    LaneDirection.UTURN -> NavManeuver.UTURN
    else -> NavManeuver.STRAIGHT
}

@Composable
private fun NavAnimated(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(400)) +
            slideInVertically(tween(550, easing = SlmEase)) { it } +
            expandVertically(tween(550, easing = SlmEase)),
        exit = fadeOut(tween(300)) +
            slideOutVertically(tween(450, easing = SlmEase)) { it } +
            shrinkVertically(tween(450, easing = SlmEase)),
    ) { content() }
}

@Composable
private fun TurnCard(turn: NavTurn) {
    val colors = LocalSlmColors.current
    val isDark = LocalSlmDarkTheme.current
    val (distValue, distUnit) = formatNavTurnDistance(turn.distanceM)
    Row(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, hudCardBorder(colors, isDark), RoundedCornerShape(18.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ManeuverIcon(turn.maneuver, colors.mint, size = 56.dp)
        Column(Modifier.weight(1f, fill = false)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    distValue,
                    color = colors.text,
                    fontSize = 40.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    distUnit,
                    color = colors.muted,
                    fontSize = 15.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
            if (turn.roadName.isNotBlank()) {
                Text(
                    turn.roadName,
                    color = colors.text.copy(alpha = 0.84f),
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun NavLaneGuide(lanes: List<NavLane>) {
    val colors = LocalSlmColors.current
    val isDark = LocalSlmDarkTheme.current
    val hasRecommended = lanes.any { it.recommended }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        lanes.forEach { lane ->
            // Highlight SDK-recommended lanes in mint; mute non-recommended lanes when at
            // least one lane is recommended so the driver picks the right lane at a glance.
            val tint = when {
                lane.recommended -> colors.mint
                hasRecommended -> colors.text.copy(alpha = if (isDark) 0.48f else 0.38f)
                else -> colors.text
            }
            Box(
                Modifier
                    .size(width = 46.dp, height = 54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(
                        if (lane.recommended) 1.5.dp else 1.dp,
                        if (lane.recommended) colors.mint else hudCardBorder(colors, isDark),
                        RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                LaneIcon(lane.directions, tint, size = 32.dp)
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
    val isDark = LocalSlmDarkTheme.current
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val buttonBorder = colors.text.copy(alpha = if (isDark) 0.28f else 0.22f)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, hudCardBorder(colors, isDark), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (eta != null) formatNavEtaDuration(eta.remainingSec) else "--",
                color = colors.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (eta != null) {
                    "${formatNavEtaDistance(eta.distanceM)} · ${fmt.format(Date(eta.arrivalEpoch))} 到达"
                } else {
                    ""
                },
                color = colors.muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (fullView) "取消总览" else "总览",
                color = if (fullView) colors.mint else colors.text.copy(alpha = 0.82f),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .then(
                        if (fullView) Modifier.background(colors.mint.copy(alpha = if (isDark) 0.16f else 0.10f))
                        else Modifier,
                    )
                    .border(
                        1.5.dp,
                        if (fullView) colors.mint else buttonBorder,
                        RoundedCornerShape(999.dp),
                    )
                    .clickable(onClick = onToggleFullView)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Text(
                "退出",
                color = colors.text.copy(alpha = 0.86f),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.5.dp, buttonBorder, RoundedCornerShape(999.dp))
                    .clickable(onClick = onExit)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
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
    val isDark = LocalSlmDarkTheme.current
    Box(modifier.fillMaxSize()) {
        NavAnimated(
            visible = nav.reroute || nav.arrived,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 14.dp, start = 14.dp, end = 14.dp),
        ) {
            Text(
                if (nav.arrived) "已到达目的地" else "偏航 · 正在重新规划路线…",
                color = if (nav.arrived) colors.green else colors.amber,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface)
                    .border(1.dp, (if (nav.arrived) colors.green else colors.amber).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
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
            NavAnimated(visible = nav.turn != null && !nav.reroute && !nav.arrived) {
                nav.turn?.let { TurnCard(it) }
            }
            NavAnimated(visible = nav.lanes.isNotEmpty() && !nav.reroute && !nav.arrived) {
                NavLaneGuide(nav.lanes)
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
            val camType = nav.camera?.type ?: com.zouhu.speedlimit.domain.model.CameraType.OTHER
            val camLabel = when (camType) {
                com.zouhu.speedlimit.domain.model.CameraType.SPEED -> "测速"
                com.zouhu.speedlimit.domain.model.CameraType.MOBILE -> "移动测速"
                com.zouhu.speedlimit.domain.model.CameraType.INTERVAL -> "区间测速"
                com.zouhu.speedlimit.domain.model.CameraType.OTHER -> "电子眼"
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
                        .widthIn(min = 64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .border(1.dp, hudCardBorder(colors, isDark), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        nav.speedKmh.toString(),
                        color = colors.text,
                        fontSize = 34.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Light,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        "KM/H",
                        color = colors.muted,
                        fontSize = 10.sp,
                        letterSpacing = 1.5.sp,
                        maxLines = 1,
                        softWrap = false,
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
