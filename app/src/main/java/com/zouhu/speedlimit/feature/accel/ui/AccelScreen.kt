package com.zouhu.speedlimit.feature.accel.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zouhu.speedlimit.feature.accel.AccelAction
import com.zouhu.speedlimit.feature.accel.AccelHistoryDetail
import com.zouhu.speedlimit.feature.accel.AccelHistoryFormatter
import com.zouhu.speedlimit.feature.accel.AccelHistoryItem
import com.zouhu.speedlimit.feature.accel.AccelStatusKind
import com.zouhu.speedlimit.feature.accel.AccelUiState
import com.zouhu.speedlimit.feature.accel.AccelViewModel
import com.zouhu.speedlimit.ui.component.SlmBackButton
import com.zouhu.speedlimit.ui.component.SlmDialog
import com.zouhu.speedlimit.ui.component.SlmTopBar
import com.zouhu.speedlimit.ui.theme.LocalSlmColors
import com.zouhu.speedlimit.ui.theme.SlmColors
import com.zouhu.speedlimit.ui.theme.SlmMotion
import com.zouhu.speedlimit.ui.theme.SlmShapes
import com.zouhu.speedlimit.ui.theme.SlmSpace
import com.zouhu.speedlimit.ui.theme.SlmTypeTokens
import com.zouhu.speedlimit.ui.theme.SlmTypography
import com.zouhu.speedlimit.ui.theme.rememberReducedMotion
import com.zouhu.speedlimit.ui.theme.slmPressable

@Composable
fun AccelScreen(
    viewModel: AccelViewModel,
    onBack: () -> Unit,
    locationGranted: Boolean = true,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSlmColors.current
    val reducedMotion = rememberReducedMotion()
    var showHistory by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        if (showHistory) {
            showHistory = false
        } else {
            onBack()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AnimatedContent(
            targetState = showHistory,
            transitionSpec = {
                val enterFade = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeInSpec)
                val exitFade = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeOutSpec)
                fadeIn(enterFade) togetherWith fadeOut(exitFade)
            },
            label = "accelMainOrHistory",
        ) { inHistory ->
            if (!inHistory) {
                AccelMeasureView(
                    state = state,
                    locationGranted = locationGranted,
                    onBack = onBack,
                    onToggleAssist = viewModel::setAssistEnabled,
                    onOpenHistory = { showHistory = true },
                    onPrimaryAction = viewModel::onPrimaryAction,
                    onReset = viewModel::reset,
                )
            } else {
                AccelHistoryView(
                    state = state,
                    onBack = { showHistory = false },
                    onToggleExpand = viewModel::toggleExpandHistory,
                    onDelete = viewModel::deleteHistoryRecord,
                    onClearAll = viewModel::clearHistory,
                )
            }
        }
    }
}

@Composable
private fun AccelMeasureView(
    state: AccelUiState,
    locationGranted: Boolean,
    onBack: () -> Unit,
    onToggleAssist: (Boolean) -> Unit,
    onOpenHistory: () -> Unit,
    onPrimaryAction: () -> Unit,
    onReset: () -> Unit,
) {
    val canOpenHistory = state.statusKind != AccelStatusKind.RUNNING
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gaugeSize = if (maxWidth < 340.dp) (maxWidth - 34.dp).coerceAtLeast(220.dp) else 296.dp
        Column(Modifier.fillMaxSize()) {
            Header(
                state = state,
                canOpenHistory = canOpenHistory,
                onBack = onBack,
                onOpenHistory = onOpenHistory,
                onToggleAssist = onToggleAssist,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SlmSpace.screenH),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(30.dp))
                AccelGauge(state, gaugeSize)
                Spacer(Modifier.height(18.dp))
                StatusLine(state, locationGranted)
                Spacer(Modifier.height(22.dp))
                ScoreStrip(
                    state = state,
                    canOpenHistory = canOpenHistory,
                    onOpenHistory = onOpenHistory,
                )
                Spacer(Modifier.height(20.dp))
            }
            ActionBar(state, onPrimaryAction, onReset)
        }
    }
}

@Composable
private fun Header(
    state: AccelUiState,
    canOpenHistory: Boolean,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onToggleAssist: (Boolean) -> Unit,
) {
    val colors = LocalSlmColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SlmSpace.screenH, vertical = SlmSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SlmBackButton(onClick = onBack)
        Text(
            text = "零百加速",
            color = colors.text,
            style = SlmTypography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        HistoryPill(
            count = state.history.size,
            enabled = canOpenHistory,
            onClick = onOpenHistory,
        )
        AssistPill(state, onToggleAssist)
    }
}

@Composable
private fun HistoryPill(
    count: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalSlmColors.current
    val label = if (count > 0) "记录 $count" else "记录"
    Box(
        modifier = Modifier
            .heightIn(min = SlmSpace.touchMin)
            .clip(SlmShapes.pill)
            .background(colors.surface)
            .border(0.5.dp, colors.hairline, SlmShapes.pill)
            .semantics {
                contentDescription = if (count > 0) "历史记录，共 $count 条" else "历史记录"
            }
            .slmPressable(
                enabled = enabled,
                pressedScale = 0.94f,
                role = Role.Button,
                onClickLabel = "查看历史记录",
                onClick = onClick,
            )
            .padding(horizontal = SlmSpace.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (enabled) colors.text else colors.dim,
            style = SlmTypeTokens.tabular.copy(
                fontSize = SlmTypography.labelSmall.fontSize,
                lineHeight = SlmTypography.labelSmall.lineHeight,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AssistPill(state: AccelUiState, onToggle: (Boolean) -> Unit) {
    val colors = LocalSlmColors.current
    val available = state.assistAvailable
    val toggleEnabled = available && state.assistToggleEnabled
    // Shortened from "加速度计辅助计算 …" so the pill stops competing with the title
    // on a 360dp row; the full meaning is carried by the accessibility label below.
    val label = when {
        !available -> "辅助 不可用"
        state.assistEnabled -> "辅助 开"
        else -> "辅助 关"
    }
    Box(
        modifier = Modifier
            .heightIn(min = SlmSpace.touchMin)
            .clip(SlmShapes.pill)
            .background(if (state.assistEnabled && available) colors.accentDim else colors.surface)
            .border(0.5.dp, colors.hairline, SlmShapes.pill)
            .semantics {
                contentDescription = "加速度计辅助计算"
                stateDescription = when {
                    !available -> "不可用"
                    state.assistEnabled -> "开"
                    else -> "关"
                }
            }
            .slmPressable(
                enabled = toggleEnabled,
                pressedScale = 0.94f,
                role = Role.Switch,
                onClickLabel = "加速度计辅助计算",
                onClick = { onToggle(!state.assistEnabled) },
            )
            .padding(horizontal = SlmSpace.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = when {
                !available -> colors.dim
                state.assistEnabled -> colors.accent
                else -> colors.muted
            },
            style = SlmTypography.labelSmall,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccelGauge(state: AccelUiState, diameter: Dp) {
    val colors = LocalSlmColors.current
    val reducedMotion = rememberReducedMotion()
    // Read in the Canvas draw phase so a 20 Hz progress change never recomposes the tree.
    val progressState = animateFloatAsState(
        targetValue = state.progress.coerceIn(0f, 1f),
        animationSpec = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.AccelGaugeSpring),
        label = "accelGaugeProgress",
    )
    // toSp() locks the hero numerals to the gauge geometry; raw `.sp` made them scale
    // with the system font size and burst out of the ring at fontScale >= 1.5.
    val heroSize = with(LocalDensity.current) { (diameter * 0.30f).toSp() }

    Box(
        Modifier
            .size(diameter)
            .semantics {
                contentDescription = "零百加速计时 ${state.timerText} 秒，当前时速 ${state.speedKmh} 公里"
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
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
            val p = progressState.value
            if (p > 0f) {
                drawArc(
                    color = colors.accent,
                    startAngle = 45f,
                    sweepAngle = 270f * p,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = state.timerText,
                color = colors.text,
                style = SlmTypeTokens.heroNumber(heroSize, FontWeight.ExtraLight),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "SEC",
                color = colors.muted,
                style = SlmTypography.labelSmall.copy(letterSpacing = 2.6.sp),
                maxLines = 1,
                modifier = Modifier.padding(top = 9.dp),
            )
            Text(
                text = "${state.speedKmh} km/h",
                color = colors.muted,
                style = SlmTypeTokens.tabular.copy(
                    fontSize = SlmTypography.labelSmall.fontSize,
                    lineHeight = SlmTypography.labelSmall.lineHeight,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
    }
}

@Composable
private fun StatusLine(state: AccelUiState, locationGranted: Boolean) {
    val colors = LocalSlmColors.current
    // Branch on the structured kind; comparing display copy was the previous failure mode.
    val text = when {
        // Without this the screen said "等待 GPS 定位" forever and the user could not tell
        // a denied permission from a missing satellite fix.
        !locationGranted -> "需要位置权限才能测速"
        state.statusKind == AccelStatusKind.FINISHED_VALID ||
            state.statusKind == AccelStatusKind.FINISHED_INVALID ->
            "${state.statusTitle} · ${state.statusDetail}"
        state.statusKind == AccelStatusKind.WAITING_GPS -> "等待 GPS 定位"
        else -> state.statusDetail
    }
    val invalid = state.statusKind == AccelStatusKind.FINISHED_INVALID
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = text,
            color = if (invalid) colors.amber else colors.muted,
            style = SlmTypography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // Previously computed in AccelResultUi but never rendered.
        val extra = listOfNotNull(
            state.resultQuality?.takeIf { state.result != null },
            state.resultReason?.takeIf { !state.isNewBest },
            if (state.isNewBest) "新纪录" else null,
        ).joinToString(" · ")
        if (extra.isNotBlank()) {
            Text(
                text = extra,
                color = if (state.isNewBest) colors.accent else colors.muted,
                style = SlmTypography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun ScoreStrip(
    state: AccelUiState,
    canOpenHistory: Boolean,
    onOpenHistory: () -> Unit,
) {
    val colors = LocalSlmColors.current
    val result = state.result
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SlmShapes.lg)
            // Opaque surface + 0.5dp hairline: the old 72% alpha was unblurred fake glass.
            .background(colors.surface)
            .border(0.5.dp, colors.hairline, SlmShapes.lg)
            .slmPressable(
                enabled = canOpenHistory,
                pressedScale = 0.99f,
                pressedAlpha = 0.85f,
                haptic = false,
                onClickLabel = "查看零百历史记录",
                onClick = onOpenHistory,
            )
            .padding(horizontal = SlmSpace.xs, vertical = SlmSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScoreMetric("0–60", result?.zeroTo60Text ?: "—", Modifier.weight(1f), colors)
        ThinDivider(colors)
        ScoreMetric("0–100", result?.zeroTo100Text ?: "—", Modifier.weight(1f), colors)
        ThinDivider(colors)
        ScoreMetric("历史最佳", result?.bestText ?: state.bestText, Modifier.weight(1f), colors)
    }
}

@Composable
private fun ThinDivider(colors: SlmColors) {
    Box(
        Modifier
            .width(0.5.dp)
            .height(24.dp)
            .background(colors.hairline),
    )
}

@Composable
private fun ScoreMetric(
    label: String,
    value: String,
    modifier: Modifier,
    colors: SlmColors,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = colors.text,
            style = SlmTypeTokens.tabular.copy(
                fontSize = SlmTypography.bodyLarge.fontSize,
                lineHeight = SlmTypography.bodyLarge.lineHeight,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            color = colors.dim,
            style = SlmTypography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

@Composable
private fun ActionBar(
    state: AccelUiState,
    onPrimaryAction: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = LocalSlmColors.current
    val isEnd = state.action == AccelAction.END
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SlmSpace.screenH, vertical = SlmSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SlmSpace.xs),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(SlmShapes.pill)
                .background(if (isEnd) colors.redDim else colors.accentDim)
                .border(0.5.dp, if (isEnd) colors.red else colors.accent, SlmShapes.pill)
                .slmPressable(
                    role = Role.Button,
                    onClickLabel = actionLabel(state.action),
                    onClick = onPrimaryAction,
                )
                .padding(horizontal = SlmSpace.sm),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = actionLabel(state.action),
                color = if (isEnd) colors.red else colors.accent,
                style = SlmTypography.labelLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .heightIn(min = SlmSpace.touchMin)
                .clip(SlmShapes.pill)
                .slmPressable(
                    role = Role.Button,
                    onClickLabel = "重置",
                    onClick = onReset,
                )
                .padding(horizontal = SlmSpace.md),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "重置",
                color = colors.muted,
                style = SlmTypography.bodySmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AccelHistoryView(
    state: AccelUiState,
    onBack: () -> Unit,
    onToggleExpand: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onClearAll: () -> Unit,
) {
    val colors = LocalSlmColors.current
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        SlmTopBar(
            title = "历史记录",
            onBack = onBack,
            trailing = {
                if (state.history.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = SlmSpace.touchMin)
                            .clip(SlmShapes.pill)
                            .slmPressable(
                                role = Role.Button,
                                onClickLabel = "清空全部历史记录",
                                onClick = { showClearConfirm = true },
                            )
                            .padding(horizontal = SlmSpace.sm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "清空",
                            color = colors.red,
                            style = SlmTypography.bodyMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            },
        )

        if (state.history.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = SlmSpace.screenH),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "暂无测试记录",
                        color = colors.text,
                        style = SlmTypography.bodyLarge,
                    )
                    Text(
                        text = "完成一次零百加速后将自动保存",
                        color = colors.muted,
                        style = SlmTypography.bodySmall,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = SlmSpace.screenH,
                    end = SlmSpace.screenH,
                    top = SlmSpace.xs,
                    bottom = SlmSpace.sectionGap,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "summary") {
                    HistorySummaryCard(
                        bestText = state.bestText,
                        bestDateMs = state.bestDateMs,
                        validCount = state.historyValidCount,
                        totalCount = state.history.size,
                    )
                }
                items(state.history, key = { it.id }) { item ->
                    val expanded = state.expandedHistoryId == item.id
                    val detail = state.expandedDetail?.takeIf { it.id == item.id }
                    val loading = state.loadingDetailId == item.id
                    AccelHistoryCard(
                        item = item,
                        expanded = expanded,
                        detail = detail,
                        loading = loading,
                        onToggleExpand = { onToggleExpand(item.id) },
                        onDelete = { onDelete(item.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        SlmDialog(
            title = "清空全部记录？",
            onDismiss = { showClearConfirm = false },
            confirmLabel = "清空",
            confirmDestructive = true,
            onConfirm = {
                showClearConfirm = false
                onClearAll()
            },
        ) {
            Text(
                text = "将删除本机保存的全部 ${state.history.size} 条零百记录与历史最佳成绩，此操作不可恢复。",
                color = colors.muted,
                style = SlmTypography.bodyMedium,
            )
        }
    }
}

@Composable
private fun HistorySummaryCard(
    bestText: String,
    bestDateMs: Long?,
    validCount: Int,
    totalCount: Int,
) {
    val colors = LocalSlmColors.current
    val bestDate = bestDateMs?.let { AccelHistoryFormatter.formatTimestamp(it) }.orEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SlmShapes.lg)
            .background(colors.surface)
            .border(0.5.dp, colors.hairline, SlmShapes.lg)
            .padding(horizontal = SlmSpace.md, vertical = SlmSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "历史最佳",
                color = colors.muted,
                style = SlmTypography.labelSmall,
            )
            Text(
                text = bestText,
                color = if (bestText != "—") colors.accent else colors.text,
                style = SlmTypeTokens.tabular.copy(
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (bestDate.isNotBlank()) {
                Text(
                    text = bestDate,
                    color = colors.dim,
                    style = SlmTypography.labelSmall,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        ThinDivider(colors)
        Column(
            modifier = Modifier
                .weight(0.8f)
                .padding(start = SlmSpace.md),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = "有效 / 总计",
                color = colors.muted,
                style = SlmTypography.labelSmall,
            )
            Text(
                text = "$validCount / $totalCount",
                color = colors.text,
                style = SlmTypeTokens.tabular.copy(
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun AccelHistoryCard(
    item: AccelHistoryItem,
    expanded: Boolean,
    detail: AccelHistoryDetail?,
    loading: Boolean,
    onToggleExpand: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSlmColors.current
    val reducedMotion = rememberReducedMotion()
    val sizeSpec = SlmMotion.motionOrSnap<IntSize>(reducedMotion, SlmMotion.snappySpring())
    val fadeInSpec = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeInSpec)
    val fadeOutSpec = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeOutSpec)

    val timeLabel = AccelHistoryFormatter.formatTimestamp(item.startedAtMs)
    val meta = listOfNotNull(
        timeLabel.takeIf { it.isNotBlank() },
        item.qualityText,
        item.gpsRateText.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SlmShapes.lg)
            .background(colors.surface)
            .border(
                width = 0.5.dp,
                color = if (item.isBest) colors.accent.copy(alpha = 0.45f) else colors.hairline,
                shape = SlmShapes.lg,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SlmSpace.md, end = SlmSpace.xs, top = SlmSpace.sm, bottom = SlmSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(SlmShapes.sm)
                    .slmPressable(
                        pressedScale = 0.99f,
                        pressedAlpha = 0.80f,
                        haptic = false,
                        role = Role.Button,
                        onClickLabel = if (expanded) "收起详情" else "展开详情",
                        onClick = onToggleExpand,
                    )
                    .padding(vertical = 2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (item.valid) item.durationText else "无效",
                        color = if (item.valid) colors.text else colors.amber,
                        style = SlmTypeTokens.tabular.copy(
                            fontSize = 20.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                    )
                    if (item.isBest) {
                        Box(
                            modifier = Modifier
                                .clip(SlmShapes.xs)
                                .background(colors.accentDim)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "最佳",
                                color = colors.accent,
                                style = SlmTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = colors.muted,
                        style = SlmTypeTokens.tabular.copy(
                            fontSize = SlmTypography.bodySmall.fontSize,
                            lineHeight = SlmTypography.bodySmall.lineHeight,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (!item.reason.isNullOrBlank()) {
                    Text(
                        text = item.reason,
                        color = colors.dim,
                        style = SlmTypography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "删除记录" }
                    .slmPressable(
                        pressedScale = 0.92f,
                        pressedAlpha = 0.72f,
                        onClickLabel = "删除该条记录",
                        onClick = onDelete,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Spacer(
                    modifier = Modifier
                        .size(9.dp)
                        .drawWithCache {
                            val sw = 1.6.dp.toPx()
                            onDrawBehind {
                                drawLine(
                                    color = colors.dim,
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width, size.height),
                                    strokeWidth = sw,
                                    cap = StrokeCap.Round,
                                )
                                drawLine(
                                    color = colors.dim,
                                    start = Offset(size.width, 0f),
                                    end = Offset(0f, size.height),
                                    strokeWidth = sw,
                                    cap = StrokeCap.Round,
                                )
                            }
                        },
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(sizeSpec, expandFrom = Alignment.Top) + fadeIn(fadeInSpec),
            exit = shrinkVertically(sizeSpec, shrinkTowards = Alignment.Top) + fadeOut(fadeOutSpec),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = SlmSpace.md, end = SlmSpace.md, bottom = SlmSpace.md),
            ) {
                HorizontalDivider(thickness = 0.5.dp, color = colors.hairline)
                Spacer(Modifier.height(10.dp))
                if (loading && detail == null) {
                    Text(
                        text = "读取分段明细…",
                        color = colors.muted,
                        style = SlmTypography.bodySmall,
                    )
                } else if (detail != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SlmShapes.md)
                            .background(colors.surface2)
                            .padding(horizontal = SlmSpace.xs, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DetailMetric("0–60", detail.zeroTo60Text, Modifier.weight(1f), colors)
                        ThinDivider(colors)
                        DetailMetric("平均加速", detail.totalGText, Modifier.weight(1f), colors)
                        ThinDivider(colors)
                        DetailMetric("加速度计", detail.assistText, Modifier.weight(1f), colors)
                    }
                    if (detail.segments.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        val rows = detail.segments.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            rows.forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    pair.forEach { seg ->
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(SlmShapes.sm)
                                                .background(colors.surface2)
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = seg.rangeLabel,
                                                color = colors.muted,
                                                style = SlmTypeTokens.tabular.copy(
                                                    fontSize = 11.sp,
                                                    lineHeight = 14.sp,
                                                ),
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = seg.durationText,
                                                color = if (seg.valid) colors.text else colors.dim,
                                                style = SlmTypeTokens.tabular.copy(
                                                    fontSize = 12.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetric(
    label: String,
    value: String,
    modifier: Modifier,
    colors: SlmColors,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = colors.text,
            style = SlmTypeTokens.tabular.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            color = colors.dim,
            style = SlmTypography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

private fun actionLabel(action: AccelAction): String = when (action) {
    AccelAction.START -> "开始准备"
    AccelAction.CANCEL_STANDBY -> "取消准备"
    AccelAction.END -> "取消测试"
    AccelAction.RETRY -> "再测一次"
}
