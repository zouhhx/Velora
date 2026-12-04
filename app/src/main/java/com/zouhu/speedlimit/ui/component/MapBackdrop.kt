package com.zouhu.speedlimit.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.zouhu.speedlimit.ui.theme.LocalSlmColors

/**
 * 风格化矢量地图底纹（无真实瓦片时的纯几何降级背景）。
 * 仅绘制抽象路网、路线与定位点，不绘制任何虚构限速牌或电子眼，避免行车误导。
 */
@Composable
fun MapBackdrop(modifier: Modifier = Modifier) {
    val colors = LocalSlmColors.current
    Canvas(modifier) {
        val s = maxOf(size.width / 400f, size.height / 800f)
        val ox = (size.width - 400f * s) / 2f
        val oy = (size.height - 800f * s) / 2f
        fun pt(x: Int, y: Int) = Offset(ox + x * s, oy + y * s)
        fun w(v: Number) = v.toFloat() * s

        drawRect(colors.mapBg)

        val park = Path().apply {
            moveTo(pt(-20, 120).x, pt(-20, 120).y)
            quadraticBezierTo(pt(140, 80).x, pt(140, 80).y, pt(240, 150).x, pt(240, 150).y)
            quadraticBezierTo(pt(340, 220).x, pt(340, 220).y, pt(420, 120).x, pt(420, 120).y)
        }
        drawPath(park, colors.mapPark.copy(alpha = 0.65f), style = Stroke(w(54), cap = StrokeCap.Round))

        polyline(listOf(pt(300, -20), pt(285, 200), pt(330, 420), pt(300, 820))).let {
            drawPath(it, colors.mapRoad, style = Stroke(w(24), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        polyline(listOf(pt(-20, 300), pt(180, 320), pt(320, 280), pt(420, 320))).let {
            drawPath(it, colors.mapRoad, style = Stroke(w(16), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        polyline(listOf(pt(80, -20), pt(120, 260), pt(90, 500), pt(160, 820))).let {
            drawPath(it, colors.mapRoad2, style = Stroke(w(13), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        polyline(listOf(pt(-20, 580), pt(160, 560), pt(300, 600), pt(420, 560))).let {
            drawPath(it, colors.mapRoad2, style = Stroke(w(12), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        val route = polyline(listOf(pt(305, 820), pt(305, 440), pt(290, 280), pt(285, 200), pt(300, 60)))
        drawPath(route, colors.mint.copy(alpha = 0.14f), style = Stroke(w(16), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(route, colors.mint.copy(alpha = 0.95f), style = Stroke(w(7), cap = StrokeCap.Round, join = StrokeJoin.Round))

        drawCircle(colors.mint.copy(alpha = 0.18f), radius = w(26), center = pt(305, 620))
        drawCircle(colors.mint, radius = w(11), center = pt(305, 620))
        drawCircle(colors.mapBg, radius = w(11), center = pt(305, 620), style = Stroke(w(3)))
    }
}

private fun polyline(points: List<Offset>): Path = Path().apply {
    points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
}