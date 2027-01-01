package com.mohanli1.quickgestureplus

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider

private const val QG_REPO_URL = "https://github.com/mohanli1/QuickGesturePlus"
private const val QG_GITEE_URL = "https://gitee.com/mohanli1/QuickGesturePlus"
private const val QG_BACKTAP_URL = "https://github.com/JiXiangKing80/XiaoMiBackTapHTTP"
private const val QG_MIUIX_URL = "https://github.com/miuix-kotlin-multiplatform/miuix"
private const val QG_SHIZUKU_URL = "https://github.com/RikkaApps/Shizuku"
private const val QG_LEDGER_URL = "https://github.com/mohanli1/LedgerBoost"

private val QgOk = Color(0xFF34C759)

/** 关于页：应用信息 + 开源与致谢 + 诊断日志（与记账增强风格一致） */
@Composable
fun AboutTab(
    events: List<String>,
    onRefreshLogs: () -> Unit,
    onShowLicense: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val primary = MiuixTheme.colorScheme.primary
    val version = remember { UpdateChecker.currentVersion(ctx) }

    var updateBusy by remember { mutableStateOf(false) }
    var updateText by remember { mutableStateOf("") }
    var updateColor by remember { mutableStateOf(summaryColor) }
    var foundUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    fun checkUpdate() {
        if (updateBusy) return
        scope.launch {
            updateBusy = true
            updateText = "正在检查更新…"
            updateColor = summaryColor
            foundUpdate = null
            val result = withContext(Dispatchers.IO) { UpdateChecker.check(ctx) }
            updateBusy = false
            when (result) {
                is UpdateResult.Newer -> {
                    foundUpdate = result.info
                    showUpdateDialog = true
                    updateText = "发现新版本 v${result.info.version}（当前 v$version · ${result.info.source}）"
                    updateColor = primary
                }
                UpdateResult.Latest -> {
                    updateText = "已是最新版本（v$version）"
                    updateColor = QgOk
                }
                is UpdateResult.Failed -> {
                    updateText = "检查失败：${result.reason}"
                    updateColor = Color(0xFFFF3B30)
                }
            }
        }
    }

    fun openUrl(url: String) {
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            Toast.makeText(ctx, "没有可打开链接的浏览器", Toast.LENGTH_SHORT).show()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

        // 应用信息
        Card {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF4C9CFF), Color(0xFF1765F2))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "快捷手势+",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "v$version · MIT License",
                            fontSize = 12.sp,
                            color = summaryColor
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "把背部轻敲 / AI 键变成 URL Scheme 快捷启动（默认 likejz://ai-scan）。核心功能纯本地运行，配置与日志只保存在本机；仅检查更新 / 下载安装包时联网。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = summaryColor
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QgPillButton(
                        text = "项目主页",
                        primary = false,
                        onClick = { openUrl(QG_REPO_URL) },
                        modifier = Modifier.weight(1f)
                    )
                    QgPillButton(
                        text = if (updateBusy) "检查中…" else "检查更新",
                        primary = true,
                        onClick = { checkUpdate() },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (updateText.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = updateText,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = updateColor,
                            modifier = Modifier.weight(1f)
                        )
                        val info = foundUpdate
                        if (info != null) {
                            Text(
                                text = "查看更新 ›",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primary,
                                modifier = Modifier
                                    .clickable { showUpdateDialog = true }
                                    .padding(start = 8.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "除「检查更新」访问 Gitee / GitHub Releases 获取版本号与更新说明外不联网，不上传任何本机数据。",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = summaryColor
                )
            }
        }

        // 开源信息与致谢
        Card {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "开源与致谢",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "本应用以 MIT 协议开源，欢迎提交 Issue 与 PR。",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = summaryColor
                )
                Spacer(Modifier.height(8.dp))
                QgLinkRow(
                    label = "开源仓库",
                    value = "github.com/mohanli1/QuickGesturePlus",
                    onClick = { openUrl(QG_REPO_URL) }
                )
                QgLinkRow(
                    label = "国内镜像",
                    value = "gitee.com/mohanli1/QuickGesturePlus",
                    onClick = { openUrl(QG_GITEE_URL) }
                )
                QgLinkRow(
                    label = "开源协议",
                    value = "MIT License",
                    onClick = onShowLicense
                )
                QgLinkRow(
                    label = "问题反馈",
                    value = "GitHub / Gitee Issues",
                    onClick = { openUrl("$QG_REPO_URL/issues") }
                )

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(thickness = 0.5.dp, color = MiuixTheme.colorScheme.outline)
                Spacer(Modifier.height(10.dp))

                Text(
                    text = "特别致谢",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                QgCreditRow(
                    title = "静音项目致敬",
                    body = "XiaoMiBackTapHTTP · JiXiangKing80（MIT）\n「背部轻敲绑定静音 → 无障碍监听铃声」的原始思路，原项目版权声明与 MIT 许可条款完整保留",
                    onClick = { openUrl(QG_BACKTAP_URL) }
                )
                QgCreditRow(
                    title = "Miuix for Android",
                    body = "HyperOS 风格的 Jetpack Compose 界面组件库",
                    onClick = { openUrl(QG_MIUIX_URL) }
                )
                QgCreditRow(
                    title = "Shizuku",
                    body = "RikkaApps（Apache-2.0）\n可选的后台保活授权框架",
                    onClick = { openUrl(QG_SHIZUKU_URL) }
                )
                QgCreditRow(
                    title = "记账增强 LedgerBoost",
                    body = "同作者的记账场景增强版：双触发 × 双动作，支持 Like记账 快捷指令与截屏分享",
                    onClick = { openUrl(QG_LEDGER_URL) }
                )
            }
        }

        // 诊断日志
        Card {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "诊断日志",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "复制",
                        fontSize = 13.sp,
                        color = primary,
                        modifier = Modifier.clickable {
                            val text = events.asReversed().joinToString("\n")
                                .ifBlank { "（暂无事件）" }
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("backtap-log", text))
                            Toast.makeText(ctx, "已复制日志", Toast.LENGTH_SHORT).show()
                        }
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "清空",
                        fontSize = 13.sp,
                        color = primary,
                        modifier = Modifier.clickable {
                            EventLog.clear()
                            onRefreshLogs()
                            Toast.makeText(ctx, "已清空", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "保留最近 7 天记录，仅保存在本机。",
                    fontSize = 11.sp,
                    color = summaryColor,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MiuixTheme.colorScheme.outline
                )
                Spacer(Modifier.height(8.dp))

                if (events.isEmpty()) {
                    Text(
                        text = "暂无事件。开启无障碍后轻敲背部试试。",
                        fontSize = 12.sp,
                        color = summaryColor
                    )
                } else {
                    events.asReversed().take(20).forEach { line ->
                        Text(
                            text = line,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 17.sp,
                            color = summaryColor
                        )
                    }
                }
            }
        }
    }

    val pending = foundUpdate
    if (showUpdateDialog && pending != null) {
        UpdateDialog(
            info = pending,
            currentVersion = version,
            onDismiss = { showUpdateDialog = false }
        )
    }
}

@Composable
private fun QgPillButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(
                if (primary) MiuixTheme.colorScheme.primary
                else MiuixTheme.colorScheme.surfaceContainerHigh
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            color = if (primary) Color.White else MiuixTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun QgLinkRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.width(84.dp)
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "›",
            fontSize = 18.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun QgCreditRow(title: String, body: String, onClick: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onClick != null) {
                Text(
                    text = "›",
                    fontSize = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = body,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}
