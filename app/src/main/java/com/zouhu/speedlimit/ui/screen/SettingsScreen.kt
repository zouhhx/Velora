package com.zouhu.speedlimit.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zouhu.speedlimit.BuildConfig
import com.zouhu.speedlimit.ui.theme.LocalSlmColors

data class SettingsUi(
    val thresholdPct: Int = 10,
    val soundEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val directAk: String = "",
    val ttsEnabled: Boolean = true,
    val dayNightMode: String = "day",
)

@Composable
fun SettingsScreen(
    state: SettingsUi,
    onThreshold: (Int) -> Unit,
    onSound: (Boolean) -> Unit,
    onTts: (Boolean) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onDayNight: (String) -> Unit,
    onResetDirectAk: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalSlmColors.current
    var confirmResetAk by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(20.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.62f, size.height * 0.2f)
                        lineTo(size.width * 0.35f, size.height * 0.5f)
                        lineTo(size.width * 0.62f, size.height * 0.8f)
                    }
                    drawPath(path, colors.text, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            Text(
                "设置",
                color = colors.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SectionLabel("提醒")
            SettingsCard {
                Text("超速阈值", color = colors.muted, fontSize = 12.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 5, 10, 15, 20).forEach { value ->
                        Segment(
                            text = "+$value%",
                            selected = state.thresholdPct == value,
                            modifier = Modifier.weight(1f),
                        ) { onThreshold(value) }
                    }
                }
                ToggleRow("超速提示音", state.soundEnabled, onSound)
                ToggleRow("导航语音播报", state.ttsEnabled, onTts)
            }

            SectionLabel("显示")
            SettingsCard {
                ToggleRow("保持屏幕常亮", state.keepScreenOn, onKeepScreenOn)
                Text("导航地图日夜", color = colors.muted, fontSize = 12.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "day" to "白天",
                        "night" to "夜间",
                        "system" to "跟随系统",
                    ).forEach { (value, label) ->
                        Segment(
                            text = label,
                            selected = state.dayNightMode == value,
                            modifier = Modifier.weight(1f),
                        ) { onDayNight(value) }
                    }
                }
                Text(
                    "导航开始时生效；不按时段自动切换。",
                    color = colors.dim,
                    fontSize = 11.sp,
                )
            }

            if (BuildConfig.DEBUG) {
                SectionLabel("诊断（debug）")
                SettingsCard {
                    val ctx = LocalContext.current
                    Text(
                        "超视距路测诊断",
                        color = colors.mint,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching {
                                    ctx.startActivity(
                                        Intent().setClassName(ctx.packageName, "com.zouhu.speedlimit.diag.HorizonDiagActivity")
                                    )
                                }
                            }
                            .padding(vertical = 8.dp),
                    )
                    Text(
                        "导航诊断 / 导出日志",
                        color = colors.mint,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching {
                                    ctx.startActivity(
                                        Intent().setClassName(ctx.packageName, "com.zouhu.speedlimit.diag.NavDiagActivity")
                                    )
                                }
                            }
                            .padding(vertical = 8.dp),
                    )
                }
            }

            SectionLabel("关于")
            SettingsCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Velora", color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(BuildConfig.VERSION_NAME, color = colors.muted, fontSize = 12.5.sp)
                }
                // Q-25: a saved AK from an older install can silently override the
                // built-in one; this is the visible way back without clearing app data.
                Text(
                    "重置巡航 AK 为内置",
                    color = colors.muted,
                    fontSize = 12.5.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { confirmResetAk = true }
                        .padding(top = 12.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmResetAk) {
        AlertDialog(
            onDismissRequest = { confirmResetAk = false },
            title = { Text("重置巡航 AK") },
            text = { Text("将清除本机保存的巡航 AK，改用当前安装包内置的 AK。此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmResetAk = false
                    onResetDirectAk()
                }) { Text("重置") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetAk = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = LocalSlmColors.current
    Text(text, color = colors.muted, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val colors = LocalSlmColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.text.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        content()
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalSlmColors.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = colors.text, fontSize = 13.5.sp)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.mint,
                uncheckedThumbColor = colors.muted,
                uncheckedTrackColor = colors.surface3,
                uncheckedBorderColor = colors.text.copy(alpha = 0.12f),
            ),
        )
    }
}

@Composable
private fun Segment(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalSlmColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.mint.copy(alpha = 0.16f) else colors.surface2)
            .border(1.dp, if (selected) colors.mint else colors.text.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) colors.mint else colors.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
