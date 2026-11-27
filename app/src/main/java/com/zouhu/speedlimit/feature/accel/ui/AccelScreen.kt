package com.zouhu.speedlimit.feature.accel.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zouhu.speedlimit.feature.accel.AccelAction
import com.zouhu.speedlimit.feature.accel.AccelUiState
import com.zouhu.speedlimit.feature.accel.AccelViewModel
import com.zouhu.speedlimit.ui.theme.LocalSlmColors

private val tabular = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun AccelScreen(viewModel: AccelViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSlmColors.current

    BackHandler(onBack = onBack)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val gaugeSize = if (maxWidth < 340.dp) (maxWidth - 32.dp).coerceAtLeast(220.dp) else 296.dp
        Column(Modifier.fillMaxSize()) {
            Header(onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(14.dp))
                Text(
                    state.modeLabel,
                    color = colors.muted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                )
                Text(
                    "静止起步 · 分段计时",
                    color = colors.dim,
                    fontSize = 10.5.sp,
                    modifier = Modifier.padding(top = 3.dp),
                )
                Spacer(Modifier.height(10.dp))
                AccelGauge(
                    state = state,
                    diameter = gaugeSize,
                )
                Spacer(Modifier.height(12.dp))
                StatusPill(state)
                Spacer(Modifier.height(14.dp))
                ScoreCard(state)
                Spacer(Modifier.height(12.dp))
                Text(
                    "成绩只保存在本机；不发起百度请求，也不影响巡航主页。",
                    color = colors.dim,
                    fontSize = 9.5.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
            ActionBar(state, viewModel)
        }
    }
}

@Composable
private fun Header(onBack: () -> Unit) {
    val colors = LocalSlmColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(20.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.62f, size.height * 0.2f)
                    lineTo(size.width * 0.35f, size.height * 0.5f)
                    lineTo(size.width * 0.62f, size.height * 0.8f)
                }
                drawPath(
                    path,
                    colors.text,
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
        Column(Modifier.padding(start = 6.dp)) {
            Text(
                "零百加速",
                color = colors.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text("性能测试", color = colors.dim, fontSize = 10.sp, modifier = Modifier.padding(top = 1.dp))
        }
    }
}

@Composable
private fun AccelGauge(state: AccelUiState, diameter: Dp) {
    val colors = LocalSlmColors.current
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = diameter.toPx() * 0.0405f
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = colors.gaugeTrack,
                startAngle = 45f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (state.progress > 0f) {
                drawArc(
                    color = colors.mint,
                    startAngle = 45f,
                    sweepAngle = 270f * state.progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                state.timerText,
                color = colors.text,
                fontSize = (diameter.value * 0.27f).sp,
                lineHeight = (diameter.value * 0.30f).sp,
                fontWeight = FontWeight.Light,
                style = tabular,
            )
            Text(
                "SEC",
                color = colors.dim,
                fontSize = 11.sp,
                letterSpacing = 3.sp,
                modifier = Modifier.padding(top = 7.dp),
            )
            Text(
                "${state.speedKmh} km/h",
                color = colors.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                style = tabular,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun StatusPill(state: AccelUiState) {
    val colors = LocalSlmColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(1.dp, RoundedCornerShape(999.dp), clip = false)
            .clip(RoundedCornerShape(999.dp))
            .background(colors.surface)
            .border(1.dp, colors.text.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            state.statusTitle,
            color = colors.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            state.statusDetail,
            color = colors.muted,
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

@Composable
private fun ScoreCard(state: AccelUiState) {
    val colors = LocalSlmColors.current
    val result = state.result
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(1.dp, RoundedCornerShape(18.dp), clip = false)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.text.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "成绩",
                color = colors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (result?.isNewBest == true) {
                Text("新最佳", color = colors.mint, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScoreMetric(
                label = "0–60",
                value = result?.zeroTo60Text ?: "—",
                modifier = Modifier.weight(1f),
            )
            ScoreMetric(
                label = "0–100",
                value = result?.zeroTo100Text ?: "—",
                modifier = Modifier.weight(1f),
            )
            ScoreMetric(
                label = "历史最佳",
                value = result?.bestText ?: state.bestText,
                modifier = Modifier.weight(1f),
            )
        }
        if (result != null) {
            Text(
                buildString {
                    append(result.qualityText)
                    if (result.isNewBest) append(" · 新最佳")
                    result.reason?.let { append(" · ").append(it) }
                },
                color = if (result.valid) colors.muted else colors.amber,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun ScoreMetric(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalSlmColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            color = colors.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            style = tabular,
            maxLines = 1,
        )
        Text(
            label,
            color = colors.dim,
            fontSize = 9.5.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun ActionBar(state: AccelUiState, viewModel: AccelViewModel) {
    val colors = LocalSlmColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (state.action == AccelAction.END) colors.red else colors.mint)
                .clickable { viewModel.onPrimaryAction() },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                actionLabel(state.action),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            "重置",
            color = colors.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable { viewModel.reset() }
                .padding(horizontal = 14.dp, vertical = 14.dp),
        )
    }
}

private fun actionLabel(action: AccelAction): String = when (action) {
    AccelAction.START -> "开始准备"
    AccelAction.CANCEL_STANDBY -> "取消准备"
    AccelAction.END -> "结束"
    AccelAction.RETRY -> "再测一次"
}
