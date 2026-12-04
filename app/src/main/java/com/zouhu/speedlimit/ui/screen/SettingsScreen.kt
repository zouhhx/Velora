package com.zouhu.speedlimit.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zouhu.speedlimit.BuildConfig
import com.zouhu.speedlimit.data.service.ServiceHealth
import com.zouhu.speedlimit.data.service.ServiceStatus
import com.zouhu.speedlimit.data.service.label
import com.zouhu.speedlimit.data.settings.AppSigningInfo
import com.zouhu.speedlimit.feature.accel.ui.AccelActivity
import com.zouhu.speedlimit.ui.theme.LocalSlmColors

private const val GITHUB_URL = "https://github.com/zouhhx/Velora"
private val SettingsEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

data class SettingsUi(
    val thresholdPct: Int = 10,
    val soundEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val ttsEnabled: Boolean = true,
    val dayNightMode: String = "day",
    val serverAkMasked: String = "",
    val serverAkConfigured: Boolean = false,
    val serverSkMasked: String = "",
    val serverSkConfigured: Boolean = false,
    val mimoMasked: String = "",
    val mimoConfigured: Boolean = false,
    val mapAkMasked: String = "",
    val mapAkConfigured: Boolean = false,
    val serviceStatus: ServiceStatus = ServiceStatus(),
)

@Composable
fun SettingsScreen(
    state: SettingsUi,
    onThreshold: (Int) -> Unit,
    onSound: (Boolean) -> Unit,
    onTts: (Boolean) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onDayNight: (String) -> Unit,
    onSaveServerAk: (String) -> Unit,
    onSaveServerSk: (String) -> Unit,
    onSaveMimoKey: (String) -> Unit,
    onSaveMapAk: (String) -> Unit,
    onResetServerAk: () -> Unit,
    onResetServerSk: () -> Unit,
    onResetMimoKey: () -> Unit,
    onResetMapAk: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalSlmColors.current
    val context = LocalContext.current
    var showDataServices by rememberSaveable { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val bgParallax by animateFloatAsState(
        targetValue = if (showDataServices) -0.14f else 0f,
        animationSpec = tween(if (showDataServices) 320 else 300, easing = SettingsEase),
        label = "settings_bg_parallax",
    )

    BackHandler(enabled = showDataServices) { showDataServices = false }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = size.width * bgParallax }
                .background(colors.bg)
                // Intercept hit-testing (like Material3 Surface) so touches on empty space
                // never fall through to MapChrome/TextureMapView underneath, without
                // consuming PointerEventPass.Final and cancelling child clicks/scrolls.
                .pointerInput(Unit) {}
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            SettingsTopBar(title = "设置", onBack = onClose)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                SettingsSection(title = "驾驶与播报") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "超速预警阈值",
                                color = colors.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                "+${state.thresholdPct}%",
                                color = colors.mint,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0, 5, 10, 15, 20).forEach { value ->
                                Segment(
                                    text = "+$value%",
                                    selected = state.thresholdPct == value,
                                    modifier = Modifier.weight(1f),
                                ) { onThreshold(value) }
                            }
                        }
                    }
                    SettingsDivider()
                    ToggleRow(
                        label = "超速提示音",
                        subtitle = "车速超过限速阈值时发出警示音",
                        checked = state.soundEnabled,
                        onChange = onSound,
                    )
                    SettingsDivider()
                    ToggleRow(
                        label = "导航语音播报",
                        subtitle = "播报导航路口转向与电子眼提示",
                        checked = state.ttsEnabled,
                        onChange = onTts,
                    )
                }

                SettingsSection(
                    title = "画面与显示",
                    footer = "导航地图日夜模式在导航开始时生效，不按时段自动切换。",
                ) {
                    ToggleRow(
                        label = "保持屏幕常亮",
                        subtitle = "巡航与导航期间防止自动息屏",
                        checked = state.keepScreenOn,
                        onChange = onKeepScreenOn,
                    )
                    SettingsDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            "导航地图日夜",
                            color = colors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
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
                    }
                }

                SettingsSection(title = "工具与服务") {
                    NavigationRow(
                        title = "零百加速",
                        subtitle = "0–100 km/h · 分段计时与历史最佳",
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(context, AccelActivity::class.java))
                            }
                        },
                    )
                    SettingsDivider()
                    NavigationRow(
                        title = "数据服务与密钥",
                        subtitle = serviceSummary(state),
                        statusColor = serviceSummaryColor(state),
                        onClick = { showDataServices = true },
                    )
                }

                if (BuildConfig.DEBUG) {
                    SettingsSection(title = "开发诊断") {
                        NavigationRow(
                            title = "超视距路测诊断",
                            subtitle = "查看实时 WS 数据流与红绿灯字段",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent().setClassName(
                                            context.packageName,
                                            "com.zouhu.speedlimit.diag.HorizonDiagActivity",
                                        ),
                                    )
                                }
                            },
                        )
                        SettingsDivider()
                        NavigationRow(
                            title = "导航诊断与日志",
                            subtitle = "查看导航轨迹并导出诊断日志",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent().setClassName(
                                            context.packageName,
                                            "com.zouhu.speedlimit.diag.NavDiagActivity",
                                        ),
                                    )
                                }
                            },
                        )
                    }
                }

                SettingsSection(
                    title = "关于",
                    footer = "本机保存的 AK/Key 仅保存在应用私有加密存储中，不写入日志；开源构建默认不含任何真实密钥。",
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                "Velora",
                                color = colors.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "巡航限速与导航助手",
                                color = colors.muted,
                                fontSize = 11.5.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.surface2)
                                .border(
                                    1.dp,
                                    colors.text.copy(alpha = 0.08f),
                                    RoundedCornerShape(999.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                "v${BuildConfig.VERSION_NAME}",
                                color = colors.muted,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    SettingsDivider()
                    NavigationRow(
                        title = "GitHub 开源项目",
                        subtitle = GITHUB_URL,
                        subtitleColor = colors.mint,
                        onClick = {
                            val opened = runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)))
                            }.isSuccess
                            if (!opened) {
                                Toast.makeText(context, "未找到可打开链接的浏览器", Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }

                Spacer(Modifier.height(20.dp))
            }
        }

        AnimatedVisibility(
            visible = showDataServices,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(320, easing = SettingsEase)),
            exit = fadeOut(tween(300, easing = SettingsEase)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.24f)),
            )
        }

        AnimatedVisibility(
            visible = showDataServices,
            modifier = Modifier.fillMaxSize(),
            enter = slideInHorizontally(tween(320, easing = SettingsEase)) { it },
            exit = slideOutHorizontally(tween(300, easing = SettingsEase)) { it },
        ) {
            DataServicesPage(
                state = state,
                onSaveServerAk = onSaveServerAk,
                onSaveMimoKey = onSaveMimoKey,
                onSaveMapAk = onSaveMapAk,
                onResetServerAk = onResetServerAk,
                onResetMimoKey = onResetMimoKey,
                onResetMapAk = onResetMapAk,
                onBack = { showDataServices = false },
            )
        }
    }
}

private enum class SecretField(
    val title: String,
    val help: String,
    val placeholder: String,
) {
    SERVER_AK(
        "服务端 AK",
        "百度服务端 AK（超视距/HTTP 巡航/红绿灯）。保存后立即重连。",
        "粘贴服务端 AK",
    ),
    MIMO(
        "MiMo / TTS Key",
        "小米 MiMo 语音合成 Key；保存后下一次播报生效。",
        "粘贴 MiMo Key",
    ),
    MAP(
        "Android 应用端 AK",
        "地图/导航/搜索 AK，必须绑定包名 com.zouhu.speedlimit 与签名 SHA-1；保存后重启 App。",
        "粘贴 Android 应用端 AK",
    ),
}

@Composable
private fun DataServicesPage(
    state: SettingsUi,
    onSaveServerAk: (String) -> Unit,
    onSaveMimoKey: (String) -> Unit,
    onSaveMapAk: (String) -> Unit,
    onResetServerAk: () -> Unit,
    onResetMimoKey: () -> Unit,
    onResetMapAk: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalSlmColors.current
    val context = LocalContext.current
    var editing by remember { mutableStateOf<SecretField?>(null) }
    var editText by remember { mutableStateOf("") }
    var resetTarget by remember { mutableStateOf<SecretField?>(null) }

    fun openEditor(field: SecretField) {
        editing = field
        editText = ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .pointerInput(Unit) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        SettingsTopBar(title = "数据服务与密钥", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            SettingsSection(
                title = "密钥配置",
                footer = "修改服务端 AK 会立即重连；修改 Android 应用端 AK 需重启应用后生效。",
            ) {
                SecretRow(
                    label = "服务端 AK",
                    masked = state.serverAkMasked,
                    configured = state.serverAkConfigured,
                    onEdit = { openEditor(SecretField.SERVER_AK) },
                    onReset = { resetTarget = SecretField.SERVER_AK },
                )
                SettingsDivider()
                SecretRow(
                    label = "Android 应用端 AK",
                    masked = state.mapAkMasked,
                    configured = state.mapAkConfigured,
                    onEdit = { openEditor(SecretField.MAP) },
                    onReset = { resetTarget = SecretField.MAP },
                )
                SettingsDivider()
                SecurityCodeRow(context)
                SettingsDivider()
                SecretRow(
                    label = "MiMo / TTS Key",
                    masked = state.mimoMasked,
                    configured = state.mimoConfigured,
                    onEdit = { openEditor(SecretField.MIMO) },
                    onReset = { resetTarget = SecretField.MIMO },
                )
            }

            SettingsSection(title = "实时服务状态") {
                ServiceStatusRow("超视距", state.serviceStatus.horizon)
                SettingsDivider()
                ServiceStatusRow("红绿灯", state.serviceStatus.lamp)
                SettingsDivider()
                ServiceStatusRow("HTTP 巡航", state.serviceStatus.cruise)
            }

            Spacer(Modifier.height(20.dp))
        }
    }

    editing?.let { field ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(field.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(field.help, color = colors.muted, fontSize = 12.sp)
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        placeholder = { Text(field.placeholder) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "留空不会保存；如需清除本机值，请使用“恢复内置”。",
                        color = colors.dim,
                        fontSize = 10.5.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editText.isNotBlank(),
                    onClick = {
                        val value = editText.trim()
                        when (field) {
                            SecretField.SERVER_AK -> onSaveServerAk(value)
                            SecretField.MIMO -> onSaveMimoKey(value)
                            SecretField.MAP -> onSaveMapAk(value)
                        }
                        editing = null
                        editText = ""
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("取消") }
            },
        )
    }

    resetTarget?.let { field ->
        AlertDialog(
            onDismissRequest = { resetTarget = null },
            title = { Text("恢复内置：${field.title}") },
            text = {
                Text(
                    if (field == SecretField.MAP) {
                        "将清除本机保存的地图 AK，改用构建内置值。重启 App 后生效。"
                    } else {
                        "将清除本机保存的值，改用构建内置值；若构建也未配置，则该项保持未配置。"
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    when (field) {
                        SecretField.SERVER_AK -> onResetServerAk()
                        SecretField.MIMO -> onResetMimoKey()
                        SecretField.MAP -> onResetMapAk()
                    }
                    resetTarget = null
                }) { Text("恢复") }
            },
            dismissButton = {
                TextButton(onClick = { resetTarget = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SettingsTopBar(title: String, onBack: () -> Unit) {
    val colors = LocalSlmColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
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
        Text(
            title,
            color = colors.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalSlmColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            title,
            color = colors.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 8.dp, bottom = 7.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.text.copy(alpha = 0.07f), RoundedCornerShape(18.dp)),
            content = content,
        )
        if (!footer.isNullOrBlank()) {
            Text(
                footer,
                color = colors.dim,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 7.dp),
            )
        }
    }
}

@Composable
private fun SettingsDivider() {
    val colors = LocalSlmColors.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = colors.text.copy(alpha = 0.08f),
    )
}

@Composable
private fun NavigationRow(
    title: String,
    subtitle: String,
    subtitleColor: Color? = null,
    statusColor: Color? = null,
    onClick: () -> Unit,
) {
    val colors = LocalSlmColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                title,
                color = colors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (statusColor != null) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                }
                Text(
                    subtitle,
                    color = subtitleColor ?: colors.muted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        RowChevron(colors.dim)
    }
}

@Composable
private fun RowChevron(color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.36f, size.height * 0.22f)
            lineTo(size.width * 0.66f, size.height * 0.5f)
            lineTo(size.width * 0.36f, size.height * 0.78f)
        }
        drawPath(
            path,
            color,
            style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun SecurityCodeRow(context: Context) {
    val colors = LocalSlmColors.current
    val sha1 = remember(context) { AppSigningInfo.sha1(context) }
    val packageName = context.packageName
    val copyText = "SHA-1: $sha1; package: $packageName"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                "当前安全码（SHA-1 / 包名）",
                color = colors.muted,
                fontSize = 11.sp,
            )
            Text(
                sha1,
                color = colors.text,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                packageName,
                color = colors.dim,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "复制",
            color = colors.mint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(colors.mint.copy(alpha = 0.12f))
                .clickable {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Velora signing", copyText))
                    Toast.makeText(context, "安全码已复制", Toast.LENGTH_SHORT).show()
                }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

private fun serviceSummary(state: SettingsUi): String {
    if (!state.serverAkConfigured) return "未配置服务端 AK"
    val http = when (state.serviceStatus.cruise) {
        ServiceHealth.ACTIVE -> "HTTP 正常"
        ServiceHealth.EXPIRED -> "HTTP 不可用"
        ServiceHealth.QUOTA -> "HTTP 配额用尽"
        ServiceHealth.CONNECTING -> "HTTP 连接中"
        else -> "HTTP 待连接"
    }
    val advanced = when {
        state.serviceStatus.horizon == ServiceHealth.ACTIVE &&
            state.serviceStatus.lamp == ServiceHealth.ACTIVE -> "超视距/红绿灯正常"
        state.serviceStatus.horizon == ServiceHealth.EXPIRED ||
            state.serviceStatus.lamp == ServiceHealth.EXPIRED -> "超视距/红绿灯不可用"
        state.serviceStatus.horizon == ServiceHealth.QUOTA ||
            state.serviceStatus.lamp == ServiceHealth.QUOTA -> "超视距/红绿灯配额用尽"
        else -> "超视距/红绿灯检查中"
    }
    return "$http · $advanced"
}

@Composable
private fun serviceSummaryColor(state: SettingsUi): Color {
    val colors = LocalSlmColors.current
    if (!state.serverAkConfigured) return colors.amber
    val statuses = listOf(
        state.serviceStatus.cruise,
        state.serviceStatus.horizon,
        state.serviceStatus.lamp,
    )
    return when {
        statuses.all { it == ServiceHealth.ACTIVE } -> colors.green
        statuses.any {
            it == ServiceHealth.EXPIRED ||
                it == ServiceHealth.QUOTA ||
                it == ServiceHealth.UNAVAILABLE
        } -> colors.amber
        statuses.any { it == ServiceHealth.CONNECTING } -> colors.blue
        else -> colors.dim
    }
}

@Composable
private fun SecretRow(
    label: String,
    masked: String,
    configured: Boolean,
    onEdit: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = LocalSlmColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(label, color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                if (configured) "已配置：$masked" else "未配置",
                color = if (configured) colors.muted else colors.amber,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "修改",
            color = colors.mint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onEdit)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
        if (configured) {
            Text(
                "恢复内置",
                color = colors.dim,
                fontSize = 11.5.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onReset)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun ServiceStatusRow(label: String, health: ServiceHealth) {
    val colors = LocalSlmColors.current
    val color = when (health) {
        ServiceHealth.ACTIVE -> colors.green
        ServiceHealth.EXPIRED, ServiceHealth.QUOTA, ServiceHealth.UNAVAILABLE -> colors.amber
        ServiceHealth.CONNECTING -> colors.blue
        ServiceHealth.UNCONFIGURED, ServiceHealth.IDLE -> colors.dim
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = colors.text, fontSize = 13.5.sp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Text(
                if (health == ServiceHealth.UNCONFIGURED) "未配置（不请求）" else health.label(),
                color = color,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val colors = LocalSlmColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                label,
                color = colors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                subtitle,
                color = colors.muted,
                fontSize = 11.5.sp,
            )
        }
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
            .padding(vertical = 9.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) colors.mint else colors.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
