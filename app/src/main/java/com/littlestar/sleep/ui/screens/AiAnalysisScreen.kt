package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.data.AiModelConfig
import com.littlestar.sleep.data.AiReportRecord
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.ui.components.CartoonIcon
import com.littlestar.sleep.ui.components.CartoonIconKind
import com.littlestar.sleep.ui.components.GlassCard
import com.littlestar.sleep.ui.theme.LocalGlassColors
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusRefreshed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiAnalysisScreen(
    activeBaby: BabyProfile?,
    aiConfig: AiModelConfig,
    recordsCount: Int,
    reports: List<AiReportRecord>,
    isLoading: Boolean,
    onGenerateReport: (Int) -> Unit,
    onDeleteReport: (AiReportRecord) -> Unit,
    onGoToAiConfig: () -> Unit
) {
    val glass = LocalGlassColors.current
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. AI 状态与一键生成控制台
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CartoonIcon(CartoonIconKind.AI_SPARKLE, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("AI 睡眠深度诊断", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text(
                            text = if (aiConfig.isConfigured) {
                                "当前模型：${aiConfig.modelName}"
                            } else {
                                "尚未配置 API Key，点击右侧去配置"
                            },
                            fontSize = 12.sp,
                            color = if (aiConfig.isConfigured) StatusRefreshed else StatusMild
                        )
                    }
                }
                IconButton(onClick = onGoToAiConfig) {
                    Icon(Icons.Default.Settings, contentDescription = "AI配置", tint = glass.textSecondary)
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "结合「${activeBaby?.name ?: "宝宝"}」的年龄、上床/入睡耗时、白天小睡清醒窗口、夜醒、睡前标签与起床状态，生成专属育儿改善方案（仅发往您自行配置的模型接口）。",
                fontSize = 12.sp,
                color = glass.textSecondary,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(12.dp))

            if (!aiConfig.isConfigured) {
                Button(
                    onClick = onGoToAiConfig,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("前往「我的」配置 AI 模型（内置 4 套预设）", fontWeight = FontWeight.Bold)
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
                        shape = RoundedCornerShape(14.dp)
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
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("生成 30 天月报", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                if (recordsCount == 0) {
                    Spacer(Modifier.height(6.dp))
                    Text("当前宝宝暂无睡眠记录，请先在「每日记录」保存数据后再生成报告。", fontSize = 12.sp, color = StatusMild)
                }
            }
        }

        // 2. 历史 AI 报告列表
        if (reports.isEmpty()) {
            GlassCard {
                Text(
                    text = "暂无已生成的 AI 睡眠分析报告。\n配置好 OpenAI / DeepSeek / Gemini 或中转接口后，点击上方按钮即可生成并永久保存在本机。",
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    color = glass.textSecondary
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "生成于 ${dateFmt.format(Date(report.createdAt))}",
                                fontSize = 11.sp,
                                color = glass.textSecondary
                            )
                        }
                        IconButton(onClick = { onDeleteReport(report) }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除报告", tint = glass.textSecondary)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = report.content,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        color = glass.textPrimary
                    )
                }
            }
        }

        // 底部安全提示
        OutlinedButton(
            onClick = onGoToAiConfig,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("修改 AI 接口地址 / 模型 / 自定义提示词", fontSize = 13.sp)
        }

        Spacer(Modifier.height(16.dp))
    }
}
