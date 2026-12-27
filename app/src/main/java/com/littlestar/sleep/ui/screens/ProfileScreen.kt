package com.littlestar.sleep.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.littlestar.sleep.ui.components.GlassCard
import com.littlestar.sleep.ui.components.WheelTimePickerDialog
import com.littlestar.sleep.ui.theme.LocalGlassColors
import com.littlestar.sleep.ui.theme.StatusMild
import com.littlestar.sleep.ui.theme.StatusRefreshed
import com.littlestar.sleep.widget.MiniSleepWidgetProvider
import com.littlestar.sleep.widget.SleepWidgetProvider

private enum class ProfileWheelDialog {
    NONE, BED_REMINDER, MORNING_REMINDER
}

@OptIn(ExperimentalLayoutApi::class)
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

    // 宝宝编辑/新增弹窗状态
    var editingBaby by remember { mutableStateOf<BabyProfile?>(null) }
    var showAddBabyDialog by remember { mutableStateOf(false) }
    var babyToDelete by remember { mutableStateOf<BabyProfile?>(null) }

    // AI 配置表单本地态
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
                Column {
                    Text("宝宝档案管理（多宝家庭）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("点击头像一键切换宝宝，数据与提醒完全独立", fontSize = 12.sp, color = glass.textSecondary)
                }
                FilledTonalButton(
                    onClick = { showAddBabyDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("添加宝宝", fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                babies.forEach { baby ->
                    val isSelected = baby.id == activeBaby?.id
                    Surface(
                        onClick = { if (!isSelected) onSwitchBaby(baby.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else glass.chipSurface.copy(alpha = 0.55f),
                        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                BabyAvatarBadge(avatar = baby.avatar, size = 44.dp, selected = isSelected)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(baby.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = glass.textPrimary)
                                        if (isSelected) {
                                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primary) {
                                                Text(
                                                    "当前",
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${baby.gender} · ${baby.formatAgeLabel()}" +
                                            if (baby.birthDate.isNotBlank()) "（${baby.birthDate}）" else "",
                                        fontSize = 12.sp,
                                        color = glass.textSecondary
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { editingBaby = baby }) {
                                    Icon(Icons.Default.Edit, contentDescription = "编辑宝宝", tint = glass.textSecondary)
                                }
                                if (babies.size > 1) {
                                    IconButton(onClick = { babyToDelete = baby }) {
                                        Icon(Icons.Default.Delete, contentDescription = "删除宝宝", tint = glass.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==================== 2. 主题外观切换（白天 / 夜晚 / 跟随系统） ====================
        GlassCard {
            Text("外观与护眼主题", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Text("卡通毛玻璃界面支持手动切换日夜模式或跟随系统自动切换", fontSize = 12.sp, color = glass.textSecondary)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { onChangeThemeMode(mode) },
                        label = { Text(mode.label, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ==================== 3. AI 模型配置（预置 4 套模板，填好地址和 Key 直接测试） ====================
        GlassCard {
            Text("AI 睡眠分析模型配置", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            Text("兼容标准 OpenAI 协议，Key 仅保存在手机本地，不上传第三方服务器", fontSize = 12.sp, color = glass.textSecondary)
            Spacer(Modifier.height(10.dp))

            // 预置模板快捷选择
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiProviderPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = aiConfig.presetId == preset.id,
                        onClick = {
                            onApplyAiPreset(preset)
                            baseUrlInput = preset.defaultBaseUrl
                            modelInput = preset.defaultModel
                        },
                        label = { Text(preset.label, fontSize = 12.sp) }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = AiProviderPreset.fromId(aiConfig.presetId).hint,
                fontSize = 11.sp,
                color = glass.textSecondary
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = baseUrlInput,
                onValueChange = { baseUrlInput = it },
                label = { Text("接口地址 (Base URL)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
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
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = modelInput,
                onValueChange = { modelInput = it },
                label = { Text("模型名称 (Model)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                label = { Text("自定义分析偏好（可选）") },
                placeholder = { Text("如：重点分析如何戒夜奶、语气更精简等") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    shape = RoundedCornerShape(12.dp)
                ) { Text("保存配置", fontSize = 13.sp) }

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
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (aiLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("测试连通性", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (!aiTestStatus.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = glass.chipSurface, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = aiTestStatus,
                        fontSize = 12.sp,
                        color = glass.textPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // ==================== 4. 系统级定时提醒（晚间睡前 + 早晨通知栏一键打卡 [E]） ====================
        GlassCard {
            Text("系统级定时提醒通知", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            if (!hasNotifPerm) {
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = glass.mildBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("尚未允许通知权限，无法弹出提醒", fontSize = 12.sp, color = StatusMild, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onRequestNotificationPermission, shape = RoundedCornerShape(10.dp)) {
                            Text("去开启", fontSize = 12.sp)
                        }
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
                        Text("建议开启「闹钟与提醒」确保准点推送", fontSize = 12.sp, color = glass.textSecondary, modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                try { context.startActivity(intent) } catch (_: Exception) {
                                    onMessage("请在系统设置 → 应用管理 → 小星眠中允许闹钟权限")
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("去设置", fontSize = 12.sp) }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            // 晚间睡前提醒
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("晚间睡前定时提醒", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
                    Text(
                        text = if (bedtimeReminder.enabled) "下次：${nextBedtimeLabel ?: "已开启"}" else "到点提醒准备洗漱、讲绘本上床",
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

            if (bedtimeReminder.followRecommended) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "准点", 10 to "提前10分", 15 to "提前15分", 30 to "提前30分").forEach { (mins, lbl) ->
                        FilterChip(
                            selected = bedtimeReminder.leadMinutes == mins,
                            onClick = { onUpdateBedtimeReminder { it.copy(leadMinutes = mins) } },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { activeWheel = ProfileWheelDialog.BED_REMINDER }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (bedtimeReminder.followRecommended) "兜底提醒时间（拨码修改）" else "固定提醒时间（拨码修改）", fontSize = 13.sp, color = glass.textSecondary)
                Text(
                    text = TimeUtils.formatClock(bedtimeReminder.customHour, bedtimeReminder.customMinute),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = glass.glassBorder)

            // [E] 早晨通知栏一键打卡提醒
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("早晨通知栏一键补填起床状态", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
                    Text(
                        text = if (morningReminder.enabled) "下次：${nextMorningLabel ?: "已开启"}" else "通知栏自带「精神好/轻度/明显赖床」三按钮",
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { activeWheel = ProfileWheelDialog.MORNING_REMINDER }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("早晨提醒时间（拨码修改）", fontSize = 13.sp, color = glass.textSecondary)
                Text(
                    text = TimeUtils.formatClock(morningReminder.hour, morningReminder.minute),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = {
                        if (!hasNotifPerm) onRequestNotificationPermission() else onTestBedtimeNotif()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("测睡前通知", fontSize = 12.sp) }

                FilledTonalButton(
                    onClick = {
                        if (!hasNotifPerm) onRequestNotificationPermission() else onTestMorningNotif()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("测早晨打卡通知", fontSize = 12.sp) }
            }
        }

        // ==================== 5. 桌面小组件中心（华为鸿蒙专项兼容修复） ====================
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("桌面快捷打卡小组件（已修复鸿蒙兼容）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("改用前景透明中转 Activity 响应点击，不再被鸿蒙拦截", fontSize = 12.sp, color = glass.textSecondary)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    shape = RoundedCornerShape(12.dp)
                ) { Text("添加 4×2 看板", fontSize = 12.sp, fontWeight = FontWeight.Bold) }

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
                    shape = RoundedCornerShape(12.dp)
                ) { Text("添加 2×2 迷你卡", fontSize = 12.sp) }
            }
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = glass.chipSurface, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "华为鸿蒙（HarmonyOS）手动添加路径：\n" +
                        "1. 在桌面双指捏合 → 点击底部「服务卡片」\n" +
                        "2. 一直滑到页面最底部，点击蓝色小字「窗口小工具」\n" +
                        "3. 找到「小星眠」，即可选择 4×2 完整版或 2×2 迷你版拖到桌面\n" +
                        "4. 建议在手机「设置 → 应用启动管理 → 小星眠」设为手动管理并允许后台活动，桌面打卡更丝滑。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = glass.textPrimary,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // ==================== 6. 自定义睡前仪式清单 & 关于软件/法律声明 ====================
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
                    Text(ritualSteps.joinToString(" → "), fontSize = 12.sp, color = glass.textSecondary)
                }
                Text("编辑 ›", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = glass.glassBorder)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAboutDialog = true }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("关于「小星眠」与法律声明", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = glass.textPrimary)
                        Text("当前版本 v2.0.0 · 隐私承诺与育儿健康免责声明", fontSize = 12.sp, color = glass.textSecondary)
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

    // ==================== 新增 / 编辑宝宝弹窗 ====================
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

    // 删除宝宝确认框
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

    // 自定义睡前仪式弹窗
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

    // ==================== 关于软件与法律声明弹窗 ====================
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("关于「小星眠」v2.0.0") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "软件名称：小星眠 (LittleStarSleep)\n版本号：v2.0.0 (Build 4)\n定位：多宝宝家庭离线睡眠追踪、白天小睡联合分析与智能作息助手",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BabyEditorDialog(
    initial: BabyProfile?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, BabyAvatar) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var gender by remember { mutableStateOf(initial?.gender ?: "男宝") }
    var birthDate by remember { mutableStateOf(initial?.birthDate ?: "") }
    var avatar by remember { mutableStateOf(initial?.avatar ?: BabyAvatar.BEAR) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "添加新宝宝档案" else "编辑宝宝档案") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("宝宝昵称（如：旺仔 / 妹妹）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("男宝", "女宝", "宝宝").forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            label = { Text(g, fontSize = 12.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = birthDate,
                    onValueChange = { birthDate = it },
                    label = { Text("出生日期（可选，格式 2023-06-01）") },
                    placeholder = { Text("用于自动匹配 AASM 睡眠基准与清醒窗口") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("选择卡通头像：", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BabyAvatar.entries.forEach { av ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { avatar = av }
                        ) {
                            BabyAvatarBadge(avatar = av, size = 44.dp, selected = avatar == av)
                            Spacer(Modifier.height(2.dp))
                            Text(av.label, fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    onConfirm(name.trim(), gender, birthDate.trim(), avatar)
                }
            }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
