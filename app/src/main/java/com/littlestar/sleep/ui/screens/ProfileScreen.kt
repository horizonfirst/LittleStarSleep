package com.littlestar.sleep.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.littlestar.sleep.data.AiModelConfig
import com.littlestar.sleep.data.AiProviderPreset
import com.littlestar.sleep.data.BabyAvatar
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.BedtimeReminderSettings
import com.littlestar.sleep.data.MorningReminderSettings
import com.littlestar.sleep.data.ThemeMode
import com.littlestar.sleep.domain.OptimalSleepAnalysis
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.reminder.NotificationHelper
import com.littlestar.sleep.reminder.ReminderScheduler
import com.littlestar.sleep.ui.components.BabyAvatarBadge
import com.littlestar.sleep.ui.components.BirthDateHelper
import com.littlestar.sleep.ui.components.BirthDateValidation
import com.littlestar.sleep.ui.components.GlassCard
import com.littlestar.sleep.ui.components.GlassSelectTile
import com.littlestar.sleep.ui.components.LockedDashDateVisualTransformation
import com.littlestar.sleep.ui.components.WheelTimePickerDialog
import com.littlestar.sleep.ui.theme.LocalGlassColors
import com.littlestar.sleep.ui.theme.StatusHeavy
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusRefreshed
import com.littlestar.sleep.widget.MiniSleepWidgetProvider
import com.littlestar.sleep.widget.SleepWidgetProvider

private enum class ProfileWheelDialog {
    NONE, BED_REMINDER, MORNING_REMINDER
}

@Composable
fun ProfileScreen(
    babies: List<BabyProfile>,
    activeBaby: BabyProfile?,
    themeMode: ThemeMode,
    aiConfig: AiModelConfig,
    aiLoading: Boolean,
    aiTestStatus: String?,
    bedtimeReminder: BedtimeReminderSettings,
    morningReminder: MorningReminderSettings,
    nextBedtimeLabel: String?,
    nextMorningLabel: String?,
    analysis: OptimalSleepAnalysis,
    ritualSteps: List<String>,
    onSwitchBaby: (Long) -> Unit,
    onAddBaby: (String, String, String, BabyAvatar) -> Unit,
    onUpdateBaby: (BabyProfile) -> Unit,
    onDeleteBaby: (BabyProfile) -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onApplyAiPreset: (AiProviderPreset) -> Unit,
    onSaveAiConfig: (AiModelConfig) -> Unit,
    onTestAiConnection: (AiModelConfig) -> Unit,
    onUpdateBedtimeReminder: ((BedtimeReminderSettings) -> BedtimeReminderSettings) -> Unit,
    onUpdateMorningReminder: ((MorningReminderSettings) -> MorningReminderSettings) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onTestBedtimeNotif: () -> Unit,
    onTestMorningNotif: () -> Unit,
    onUpdateRitualSteps: (List<String>) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val glass = LocalGlassColors.current

    var hasNotifPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var hasExactAlarm by remember { mutableStateOf(ReminderScheduler.canScheduleExactAlarms(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPerm = NotificationHelper.hasNotificationPermission(context)
                hasExactAlarm = ReminderScheduler.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var editingBaby by remember { mutableStateOf<BabyProfile?>(null) }
    var showAddBabyDialog by remember { mutableStateOf(false) }
    var babyToDelete by remember { mutableStateOf<BabyProfile?>(null) }

    var baseUrlInput by remember(aiConfig.baseUrl) { mutableStateOf(aiConfig.baseUrl) }
    var apiKeyInput by remember(aiConfig.apiKey) { mutableStateOf(aiConfig.apiKey) }
    var modelInput by remember(aiConfig.modelName) { mutableStateOf(aiConfig.modelName) }
    var promptInput by remember(aiConfig.customPrompt) { mutableStateOf(aiConfig.customPrompt) }
    var showApiKey by remember { mutableStateOf(false) }

    var activeWheel by remember { mutableStateOf(ProfileWheelDialog.NONE) }
    var showRitualDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ==================== 1. 多宝宝管理与切换 ====================
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "宝宝档案管理",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "多宝家庭一键切换，记录与提醒独立隔离",
                        fontSize = 12.sp,
                        color = glass.textSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { showAddBabyDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("添加宝宝", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                babies.forEach { baby ->
                    val isSelected = baby.id == activeBaby?.id
                    Surface(
                        onClick = { if (!isSelected) onSwitchBaby(baby.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.25f else 0.13f)
                        } else {
                            glass.chipSurface.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else glass.glassBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                BabyAvatarBadge(avatar = baby.avatar, size = 46.dp, selected = isSelected)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = baby.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = glass.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isSelected) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "当前使用",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${baby.gender} · ${baby.formatAgeLabel()}" +
                                            if (baby.birthDate.isNotBlank()) "（${baby.birthDate}）" else "",
                                        fontSize = 12.sp,
                                        color = glass.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { editingBaby = baby },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "编辑宝宝",
                                        tint = glass.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (babies.size > 1) {
                                    IconButton(
                                        onClick = { babyToDelete = baby },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "删除宝宝",
                                            tint = glass.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==================== 2. 外观与护眼主题（等宽 3 栏，零滑动） ====================
        GlassCard {
            Text("外观与护眼主题", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text("一键切换卡通白天、护眼星空夜晚或跟随系统", fontSize = 12.sp, color = glass.textSecondary)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    GlassSelectTile(
                        title = mode.label,
                        selected = themeMode == mode,
                        onClick = { onChangeThemeMode(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ==================== 3. AI 模型配置（2×2 等宽网格直接展示全部 4 套模板，无左右滑动） ====================
        GlassCard {
            Text("AI 睡眠分析模型配置", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text("兼容标准 OpenAI 协议，Key 仅保存在手机本地", fontSize = 12.sp, color = glass.textSecondary)
            Spacer(Modifier.height(12.dp))

            val presetRows = remember {
                listOf(
                    listOf(
                        AiProviderPreset.OPENAI to "官方标准接口",
                        AiProviderPreset.DEEPSEEK to "国内直连推荐"
                    ),
                    listOf(
                        AiProviderPreset.GEMINI to "Google 兼容端点",
                        AiProviderPreset.CUSTOM to "New API / 中转"
                    )
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presetRows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (preset, shortSub) ->
                            GlassSelectTile(
                                title = preset.label,
                                subtitle = shortSub,
                                selected = aiConfig.presetId == preset.id,
                                onClick = {
                                    onApplyAiPreset(preset)
                                    baseUrlInput = preset.defaultBaseUrl
                                    modelInput = preset.defaultModel
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = baseUrlInput,
                onValueChange = { baseUrlInput = it },
                label = { Text("接口地址 (Base URL)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = { Text("API Key") },
                singleLine = true,
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showApiKey = !showApiKey }) {
                        Text(if (showApiKey) "隐藏" else "显示", fontSize = 11.sp)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = modelInput,
                onValueChange = { modelInput = it },
                label = { Text("模型名称 (Model)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                label = { Text("自定义分析偏好（可选）") },
                placeholder = { Text("如：重点分析戒夜奶、语言简洁实用") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onSaveAiConfig(
                            aiConfig.copy(
                                baseUrl = baseUrlInput.trim(),
                                apiKey = apiKeyInput.trim(),
                                modelName = modelInput.trim(),
                                customPrompt = promptInput.trim()
                            )
                        )
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                ) {
                    Text("保存配置", fontSize = 13.sp, maxLines = 1)
                }

                Button(
                    onClick = {
                        onTestAiConnection(
                            aiConfig.copy(
                                baseUrl = baseUrlInput.trim(),
                                apiKey = apiKeyInput.trim(),
                                modelName = modelInput.trim(),
                                customPrompt = promptInput.trim()
                            )
                        )
                    },
                    enabled = !aiLoading,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                ) {
                    if (aiLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("测试连通性", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (!aiTestStatus.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = glass.chipSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = aiTestStatus,
                        fontSize = 12.sp,
                        color = glass.textPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // ==================== 4. 系统级定时提醒（2×2 提前量网格，零左右滑动） ====================
        GlassCard {
            Text("系统级定时提醒通知", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)

            if (!hasNotifPerm) {
                Spacer(Modifier.height(10.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = glass.mildBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "尚未允许通知权限，无法弹出提醒",
                            fontSize = 12.sp,
                            color = StatusMild,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onRequestNotificationPermission,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text("去开启", fontSize = 12.sp, maxLines = 1) }
                    }
                }
            }

            if ((bedtimeReminder.enabled || morningReminder.enabled) &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasExactAlarm
            ) {
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = glass.chipSurface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "建议开启「闹钟与提醒」确保准点推送",
                            fontSize = 12.sp,
                            color = glass.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                try { context.startActivity(intent) } catch (_: Exception) {
                                    onMessage("请在系统设置 → 应用管理 → 小星眠中允许闹钟权限")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text("去设置", fontSize = 12.sp, maxLines = 1) }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("晚间睡前定时提醒", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
                    Text(
                        text = if (bedtimeReminder.enabled) "下次：${nextBedtimeLabel ?: "已开启"}" else "到点提醒洗漱、讲绘本准备上床",
                        fontSize = 12.sp,
                        color = if (bedtimeReminder.enabled) StatusRefreshed else glass.textSecondary
                    )
                }
                Switch(
                    checked = bedtimeReminder.enabled,
                    onCheckedChange = { checked ->
                        if (checked && !hasNotifPerm) onRequestNotificationPermission()
                        onUpdateBedtimeReminder { it.copy(enabled = checked) }
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("自动跟随推算最佳上床时间", fontSize = 13.sp, color = glass.textPrimary)
                Switch(
                    checked = bedtimeReminder.followRecommended,
                    onCheckedChange = { follow -> onUpdateBedtimeReminder { it.copy(followRecommended = follow) } }
                )
            }

            // 2×2 等宽提前量网格（彻底取消横向滑动）
            if (bedtimeReminder.followRecommended) {
                Spacer(Modifier.height(6.dp))
                val leadRows = remember {
                    listOf(
                        listOf(0 to "准点提醒", 10 to "提前 10 分钟"),
                        listOf(15 to "提前 15 分钟", 30 to "提前 30 分钟")
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    leadRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { (mins, lbl) ->
                                GlassSelectTile(
                                    title = lbl,
                                    selected = bedtimeReminder.leadMinutes == mins,
                                    onClick = { onUpdateBedtimeReminder { it.copy(leadMinutes = mins) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Surface(
                onClick = { activeWheel = ProfileWheelDialog.BED_REMINDER },
                shape = RoundedCornerShape(12.dp),
                color = glass.chipSurface.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (bedtimeReminder.followRecommended) "兜底提醒时间（点此拨码）" else "固定提醒时间（点此拨码）",
                        fontSize = 13.sp,
                        color = glass.textSecondary
                    )
                    Text(
                        text = TimeUtils.formatClock(bedtimeReminder.customHour, bedtimeReminder.customMinute),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = glass.glassBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("早晨通知栏一键补填起床状态", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
                    Text(
                        text = if (morningReminder.enabled) "下次：${nextMorningLabel ?: "已开启"}" else "下拉通知栏点一下即完成打卡",
                        fontSize = 12.sp,
                        color = if (morningReminder.enabled) StatusRefreshed else glass.textSecondary
                    )
                }
                Switch(
                    checked = morningReminder.enabled,
                    onCheckedChange = { checked ->
                        if (checked && !hasNotifPerm) onRequestNotificationPermission()
                        onUpdateMorningReminder { it.copy(enabled = checked) }
                    }
                )
            }

            Spacer(Modifier.height(6.dp))
            Surface(
                onClick = { activeWheel = ProfileWheelDialog.MORNING_REMINDER },
                shape = RoundedCornerShape(12.dp),
                color = glass.chipSurface.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("早晨提醒时间（点此拨码）", fontSize = 13.sp, color = glass.textSecondary)
                    Text(
                        text = TimeUtils.formatClock(morningReminder.hour, morningReminder.minute),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = {
                        if (!hasNotifPerm) onRequestNotificationPermission() else onTestBedtimeNotif()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) { Text("测试睡前通知", fontSize = 12.sp, maxLines = 1) }

                FilledTonalButton(
                    onClick = {
                        if (!hasNotifPerm) onRequestNotificationPermission() else onTestMorningNotif()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) { Text("测试早晨通知", fontSize = 12.sp, maxLines = 1) }
            }
        }

        // ==================== 5. 桌面小组件中心（华为鸿蒙兼容） ====================
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("桌面快捷打卡小组件（鸿蒙兼容）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("采用透明中转唤醒写入，桌面一键记录不掉线", fontSize = 12.sp, color = glass.textSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val mgr = AppWidgetManager.getInstance(context)
                        val provider = ComponentName(context, SleepWidgetProvider::class.java)
                        if (mgr.isRequestPinAppWidgetSupported && mgr.requestPinAppWidget(provider, null, null)) {
                            onMessage("已请求添加 4×2 完整看板小组件")
                        } else {
                            onMessage("请按下方鸿蒙/安卓手动路径添加「小星眠 · 睡眠看板」")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) { Text("添加 4×2 看板", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }

                FilledTonalButton(
                    onClick = {
                        val mgr = AppWidgetManager.getInstance(context)
                        val provider = ComponentName(context, MiniSleepWidgetProvider::class.java)
                        if (mgr.isRequestPinAppWidgetSupported && mgr.requestPinAppWidget(provider, null, null)) {
                            onMessage("已请求添加 2×2 迷你打卡小组件")
                        } else {
                            onMessage("请按下方鸿蒙/安卓手动路径添加「小星眠 · 迷你打卡」")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) { Text("添加 2×2 迷你卡", fontSize = 12.sp, maxLines = 1) }
            }
            Spacer(Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = glass.chipSurface, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "华为鸿蒙（HarmonyOS）添加路径：\n" +
                        "1. 桌面双指捏合 → 点底部「服务卡片」\n" +
                        "2. 滑到最底部点「窗口小工具」\n" +
                        "3. 找到「小星眠」，选择 4×2 或 2×2 拖到桌面\n" +
                        "4. 建议在系统「应用启动管理」设为手动管理并允许后台活动。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = glass.textPrimary,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // ==================== 6. 自定义睡前仪式 & 关于软件/法律声明 ====================
        GlassCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showRitualDialog = true }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("自定义睡前仪式打卡项", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = glass.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(ritualSteps.joinToString(" → "), fontSize = 12.sp, color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Text("编辑 ›", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = glass.glassBorder)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAboutDialog = true }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("关于「小星眠」与法律声明", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = glass.textPrimary)
                        Text("当前版本 v2.1.0 · 隐私承诺与健康免责声明", fontSize = 12.sp, color = glass.textSecondary)
                    }
                }
                Text("查看 ›", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    // ==================== 拨码提醒时间选择弹窗 ====================
    when (activeWheel) {
        ProfileWheelDialog.BED_REMINDER -> {
            WheelTimePickerDialog(
                title = "拨码选择 · 睡前提醒时间",
                initialHour = bedtimeReminder.customHour,
                initialMinute = bedtimeReminder.customMinute,
                onDismiss = { activeWheel = ProfileWheelDialog.NONE },
                onConfirm = { h, m ->
                    onUpdateBedtimeReminder { it.copy(customHour = h, customMinute = m) }
                    activeWheel = ProfileWheelDialog.NONE
                }
            )
        }
        ProfileWheelDialog.MORNING_REMINDER -> {
            WheelTimePickerDialog(
                title = "拨码选择 · 早晨打卡提醒时间",
                initialHour = morningReminder.hour,
                initialMinute = morningReminder.minute,
                onDismiss = { activeWheel = ProfileWheelDialog.NONE },
                onConfirm = { h, m ->
                    onUpdateMorningReminder { it.copy(hour = h, minute = m) }
                    activeWheel = ProfileWheelDialog.NONE
                }
            )
        }
        ProfileWheelDialog.NONE -> Unit
    }

    // ==================== 重设计后的精装毛玻璃「添加 / 编辑宝宝」弹窗 ====================
    if (showAddBabyDialog || editingBaby != null) {
        BabyEditorDialog(
            initial = editingBaby,
            onDismiss = {
                showAddBabyDialog = false
                editingBaby = null
            },
            onConfirm = { name, gender, birthDate, avatar ->
                val target = editingBaby
                if (target != null) {
                    onUpdateBaby(target.copy(name = name, gender = gender, birthDate = birthDate, avatarKey = avatar.key))
                } else {
                    onAddBaby(name, gender, birthDate, avatar)
                }
                showAddBabyDialog = false
                editingBaby = null
            }
        )
    }

    babyToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { babyToDelete = null },
            title = { Text("确认删除「${target.name}」的档案？") },
            text = { Text("删除后该宝宝的全部睡眠记录与 AI 分析报告也将一并清除，且无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteBaby(target)
                    babyToDelete = null
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { babyToDelete = null }) { Text("取消") }
            }
        )
    }

    if (showRitualDialog) {
        var rawText by remember(ritualSteps) { mutableStateOf(ritualSteps.joinToString("\n")) }
        AlertDialog(
            onDismissRequest = { showRitualDialog = false },
            title = { Text("编辑睡前仪式步骤") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("每行输入一个步骤（建议 3~6 步）：", fontSize = 12.sp)
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        minLines = 5,
                        maxLines = 7,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val steps = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    if (steps.isNotEmpty()) onUpdateRitualSteps(steps)
                    showRitualDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showRitualDialog = false }) { Text("取消") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("关于「小星眠」v2.1.0") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "软件名称：小星眠 (LittleStarSleep)\n版本号：v2.1.0 (Build 5)\n定位：多宝宝家庭离线睡眠追踪、白天小睡联合分析与智能作息助手",
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    HorizontalDivider()
                    Text("一、隐私与本地数据声明", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        text = "1. 本软件默认完全离线运行，所有宝宝档案、每日睡眠记录、AI 分析报告及 API Key 均仅保存在您本机设备的本地数据库中，软件开发者不架设任何云端服务器，不收集、不上传、不共享您的任何个人及儿童数据。\n" +
                            "2. 当且仅当您自行配置 AI 接口并主动点击「测试连通性」或「生成 AI 报告」时，本软件才会将当前分析周期内的脱敏作息摘要发送至您指定的第三方模型接口，其数据处理遵循对应服务商的隐私政策。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Text("二、健康与育儿免责声明", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        text = "1. 本软件提供的最佳上床/入睡时间推算、AASM 年龄段睡眠时长参考、清醒窗口提示、白噪音辅助及第三方 AI 生成的育儿建议，均仅供家庭日常作息观察与科普参考，不构成任何形式的医疗诊断、临床建议或治疗方案。\n" +
                            "2. 如儿童存在持续打鼾、呼吸暂停、频繁剧烈夜惊、发育迟缓或其他异常睡眠问题，请及时前往正规医院儿科或儿童保健科就诊。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Text("三、软件许可与责任限制", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        text = "本软件按「现状」提供供家庭个人非商业使用。请定期使用「历史档案 → 导出 CSV」功能备份重要记录，以防手机损坏、误卸载或系统重置导致数据丢失。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("我已了解") }
            }
        )
    }
}

/**
 * 精装版毛玻璃「添加 / 编辑宝宝」全宽弹窗：
 * - 顶部居中实时头像与昵称/年龄预览卡片
 * - 3×2 严格对齐卡通头像网格（零左右滑动）
 * - 等宽 3 栏性别分段选择
 * - 系统锁定「-」纯数字出生日期输入框（直接输入 8 位数字自动呈现 YYYY-MM-DD）
 */
@Composable
private fun BabyEditorDialog(
    initial: BabyProfile?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, BabyAvatar) -> Unit
) {
    val glass = LocalGlassColors.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var gender by remember { mutableStateOf(initial?.gender ?: "男宝") }
    var birthDigits by remember { mutableStateOf(BirthDateHelper.extractDigits(initial?.birthDate ?: "")) }
    var avatar by remember { mutableStateOf(initial?.avatar ?: BabyAvatar.BEAR) }

    val dateValidation = remember(birthDigits) { BirthDateHelper.validate(birthDigits) }
    val canSave = name.isNotBlank() &&
        (dateValidation is BirthDateValidation.Empty || dateValidation is BirthDateValidation.Valid)

    val dateVisual = remember(glass.textPrimary, glass.textSecondary) {
        LockedDashDateVisualTransformation(
            digitColor = glass.textPrimary,
            dashColor = Color(0xFF6366F1),
            placeholderColor = glass.textSecondary.copy(alpha = 0.42f)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = RoundedCornerShape(28.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .heightIn(max = 680.dp)
                .clip(shape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(glass.glassFillTop, glass.glassFillBottom)
                    )
                )
                .border(1.2.dp, glass.glassBorder, shape)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 标题栏 + 右上关闭按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initial == null) "添加宝宝档案" else "编辑宝宝档案",
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.textPrimary
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = glass.textSecondary)
                    }
                }

                // 顶部实时身份预览卡
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = glass.chipSurface.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            BabyAvatarBadge(avatar = avatar, size = 58.dp, selected = true)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name.ifBlank { "给宝宝起个可爱昵称" },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (name.isBlank()) glass.textSecondary else glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            val agePreview = when (dateValidation) {
                                is BirthDateValidation.Valid -> "${dateValidation.ageText} · ${dateValidation.formattedDate}"
                                else -> "未设置出生日期"
                            }
                            Text(
                                text = "$gender · $agePreview",
                                fontSize = 12.sp,
                                color = glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 1. 宝宝昵称
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("宝宝昵称", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 16) name = it },
                        placeholder = { Text("例如：旺仔 / 朵朵 / 小宝") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                // 2. 性别（等宽 3 栏分段选择）
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("宝宝性别", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                    val genderSpecs = listOf(
                        "男宝" to Color(0xFF3B82F6),
                        "女宝" to Color(0xFFEC4899),
                        "宝宝" to Color(0xFF8B5CF6)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        genderSpecs.forEach { (g, accent) ->
                            GlassSelectTile(
                                title = g,
                                selected = gender == g,
                                accentColor = accent,
                                onClick = { gender = g },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. 出生日期（系统锁定「-」，纯数字键盘连续输入 8 位数字即可）
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("出生日期（选填）", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                        Text("横杠「-」已锁定，仅输数字", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    OutlinedTextField(
                        value = birthDigits,
                        onValueChange = { incoming ->
                            birthDigits = BirthDateHelper.extractDigits(incoming)
                        },
                        singleLine = true,
                        visualTransformation = dateVisual,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = {
                            if (birthDigits.isNotEmpty()) {
                                IconButton(onClick = { birthDigits = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "清空日期", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        isError = dateValidation is BirthDateValidation.Invalid,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    when (dateValidation) {
                        is BirthDateValidation.Empty -> {
                            Text(
                                text = "连续输入 8 位数字（如 20230601），系统自动匹配科学睡眠基准",
                                fontSize = 11.sp,
                                color = glass.textSecondary
                            )
                        }
                        is BirthDateValidation.Incomplete -> {
                            Text(
                                text = "请继续输入完整 8 位数字（还差 ${dateValidation.remainingDigits} 位）",
                                fontSize = 11.sp,
                                color = StatusMild
                            )
                        }
                        is BirthDateValidation.Valid -> {
                            Text(
                                text = "已识别：${dateValidation.formattedDate}（约 ${dateValidation.ageText}）",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusRefreshed
                            )
                        }
                        is BirthDateValidation.Invalid -> {
                            Text(
                                text = dateValidation.reason,
                                fontSize = 11.sp,
                                color = StatusHeavy
                            )
                        }
                    }
                }

                // 4. 卡通头像（严格 3×2 居中对称网格）
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("选择卡通头像", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                    val avatarRows = remember { BabyAvatar.entries.chunked(3) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        avatarRows.forEach { rowAvatars ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowAvatars.forEach { av ->
                                    val isSel = avatar == av
                                    Surface(
                                        onClick = { avatar = av },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSel) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.28f else 0.14f)
                                        } else {
                                            glass.chipSurface.copy(alpha = 0.45f)
                                        },
                                        border = BorderStroke(
                                            width = if (isSel) 1.5.dp else 1.dp,
                                            color = if (isSel) MaterialTheme.colorScheme.primary else glass.glassBorder
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            BabyAvatarBadge(avatar = av, size = 44.dp, selected = isSel)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = av.label,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSel) MaterialTheme.colorScheme.primary else glass.textPrimary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. 底部等宽双按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("取消", fontSize = 14.sp)
                    }
                    Button(
                        onClick = {
                            val isoDate = if (dateValidation is BirthDateValidation.Valid) {
                                dateValidation.formattedDate
                            } else {
                                ""
                            }
                            onConfirm(name.trim(), gender, isoDate, avatar)
                        },
                        enabled = canSave,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("保存档案", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
