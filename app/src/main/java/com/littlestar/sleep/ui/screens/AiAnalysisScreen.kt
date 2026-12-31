package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import com.littlestar.sleep.R
import com.littlestar.sleep.ui.components.Sticker
import com.littlestar.sleep.ui.components.ModelBadge
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.littlestar.sleep.data.AiModelProfile
import com.littlestar.sleep.data.AiReportRecord
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.ui.components.CartoonIcon
import com.littlestar.sleep.ui.components.CartoonIconKind
import com.littlestar.sleep.ui.components.GlassCard
import com.littlestar.sleep.ui.components.MarkdownReportView
import com.littlestar.sleep.ui.theme.LocalGlassColors
import com.littlestar.sleep.ui.theme.StatusHeavy
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusRefreshed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiAnalysisScreen(
    activeBaby: BabyProfile?,
    aiProfiles: List<AiModelProfile>,
    activeProfile: AiModelProfile?,
    recordsCount: Int,
    reports: List<AiReportRecord>,
    isLoading: Boolean,
    onSwitchProfile: (String) -> Unit,
    onGenerateReport: (Int) -> Unit,
    onDeleteReport: (AiReportRecord) -> Unit,
    onGoToAiConfig: () -> Unit,
    onMessage: (String) -> Unit
) {
    val glass = LocalGlassColors.current
    val clipboard = LocalClipboardManager.current
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    var showSwitchDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    CartoonIcon(CartoonIconKind.AI_SPARKLE, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("AI 睡眠深度诊断", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text(
                            text = if (activeProfile != null && activeProfile.isConfigured) {
                                "已保存 ${aiProfiles.size} 个模型 · 支持随时切换备用"
                            } else {
                                "尚未配置可用模型，点击右侧去添加"
                            },
                            fontSize = 12.sp,
                            color = if (activeProfile?.isConfigured == true) StatusRefreshed else StatusMild,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onGoToAiConfig) {
                    Sticker(R.drawable.q_robot, 28.dp, "管理AI模型")
                }
            }

            // 就地当前主力模型条（CC-Switch 风格：1 秒切备用，无惧单接口限流）
            if (activeProfile != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = {
                        if (aiProfiles.size > 1) showSwitchDialog = true else onGoToAiConfig()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = glass.chipSurface.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.dp,
                        if (activeProfile.lastTestSuccess == true) StatusRefreshed.copy(alpha = 0.55f) else glass.glassBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ModelBadge(activeProfile.presetId)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val dotColor = when (activeProfile.lastTestSuccess) {
                                    true -> StatusRefreshed
                                    false -> StatusHeavy
                                    null -> StatusMild
                                }
                                Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                                Text(
                                    text = "当前主力：${activeProfile.name}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            val latencySuffix = activeProfile.lastLatencyMs?.let { " · ${it}ms" } ?: ""
                            Text(
                                text = "${activeProfile.modelName} · ${activeProfile.protocol.label}$latencySuffix",
                                fontSize = 11.sp,
                                color = glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = if (aiProfiles.size > 1) "切换" else "管理",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "结合「${activeBaby?.name ?: "宝宝"}」的年龄、夜睡、白天小睡、夜醒、睡前标签与备注，生成 Markdown 结构化育儿分析报告。",
                fontSize = 12.sp,
                color = glass.textSecondary,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(12.dp))

            if (activeProfile == null || !activeProfile.isConfigured) {
                Button(
                    onClick = onGoToAiConfig,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("前往配置 AI 模型（支持多模型一键切换）", fontWeight = FontWeight.Bold)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onGenerateReport(7) },
                        enabled = !isLoading && recordsCount > 0,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("生成 7 天周报", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onGenerateReport(30) },
                        enabled = !isLoading && recordsCount > 0,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                    ) {
                        Text("生成 30 天月报", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                if (recordsCount == 0) {
                    Spacer(Modifier.height(6.dp))
                    Text("当前宝宝暂无睡眠记录，先在「每日记录」保存数据后再生成报告。", fontSize = 12.sp, color = StatusMild)
                }
            }
        }

        if (reports.isEmpty()) {
            GlassCard {
                Text(
                    text = "暂无已生成的 AI 睡眠分析报告。\n前往「我的 → AI 模型配置」添加 DeepSeek / OpenAI / Gemini 或自定义中转，即可随时一键切换模型并生成排版美观的周报/月报。",
                    fontSize = 13.sp,
                    color = glass.textSecondary,
                    lineHeight = 20.sp
                )
            }
        } else {
            reports.forEach { report ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(shape = RoundedCornerShape(12.dp), color = glass.chipSurface) {
                                    Text(
                                        text = "近 ${report.rangeDays} 天报告",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = report.modelName,
                                    fontSize = 11.sp,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text("生成于 ${dateFmt.format(Date(report.createdAt))}", fontSize = 11.sp, color = glass.textSecondary)
                        }
                        Row {
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(report.content))
                                onMessage("已复制 AI 分析报告全文")
                            }) {
                                Sticker(R.drawable.q_clipboard, 22.dp, "复制报告")
                            }
                            IconButton(onClick = { onDeleteReport(report) }) {
                                Sticker(R.drawable.q_remove, 22.dp, "删除报告")
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = glass.glassBorder)
                    MarkdownReportView(markdown = report.content)
                }
            }
        }

        OutlinedButton(
            onClick = onGoToAiConfig,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("管理已保存的 AI 模型列表与连通性测试", fontSize = 13.sp)
        }

        Spacer(Modifier.height(16.dp))
    }

    // 就地一键切换 AI 模型高遮罩毛玻璃弹窗
    if (showSwitchDialog) {
        Dialog(
            onDismissRequest = { showSwitchDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val shape = RoundedCornerShape(26.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .heightIn(max = 520.dp)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(glass.dialogFillTop, glass.dialogFillBottom)))
                    .border(1.2.dp, glass.dialogBorder, shape)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("切换当前主力模型", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                            Text("点击任意已保存配置立即生效", fontSize = 11.sp, color = glass.textSecondary)
                        }
                        IconButton(onClick = { showSwitchDialog = false }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "关闭", tint = glass.textSecondary)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        aiProfiles.forEach { profile ->
                            val isSel = profile.id == activeProfile?.id
                            Surface(
                                onClick = {
                                    onSwitchProfile(profile.id)
                                    showSwitchDialog = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else glass.chipSurface.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    if (isSel) 1.5.dp else 1.dp,
                                    if (isSel) MaterialTheme.colorScheme.primary else glass.glassBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    ModelBadge(profile.presetId)
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = profile.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = glass.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val statusStr = when (profile.lastTestSuccess) {
                                                true -> profile.lastLatencyMs?.let { "${it}ms" } ?: "正常"
                                                false -> "失败"
                                                null -> "待测试"
                                            }
                                            val statusColor = when (profile.lastTestSuccess) {
                                                true -> StatusRefreshed
                                                false -> StatusHeavy
                                                null -> StatusMild
                                            }
                                            Text("● $statusStr", fontSize = 11.sp, color = statusColor, fontWeight = FontWeight.SemiBold)
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${profile.modelName} · ${profile.displayHost()}",
                                            fontSize = 11.sp,
                                            color = glass.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSel) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "已启用",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            showSwitchDialog = false
                            onGoToAiConfig()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("前往模型管理页新增或编辑配置", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
