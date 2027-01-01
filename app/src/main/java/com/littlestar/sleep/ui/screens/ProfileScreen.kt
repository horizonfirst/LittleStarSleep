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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.rememberCoroutineScope
import android.graphics.Bitmap
import com.littlestar.sleep.BuildConfig
import com.littlestar.sleep.data.AvatarPhotos
import com.littlestar.sleep.ui.components.ModelBadge
import com.littlestar.sleep.R
import com.littlestar.sleep.ui.components.Sticker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import com.littlestar.sleep.data.AiModelProfile
import com.littlestar.sleep.data.AiProtocolType
import com.littlestar.sleep.data.AiProviderPreset
import com.littlestar.sleep.data.BabyAvatar
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.BedtimeReminderSettings
import com.littlestar.sleep.data.MorningReminderSettings
import com.littlestar.sleep.data.ThemeMode
import com.littlestar.sleep.domain.AiSleepClient
import com.littlestar.sleep.domain.TimeUtils
import com.littlestar.sleep.reminder.NotificationHelper
import com.littlestar.sleep.reminder.ReminderScheduler
import com.littlestar.sleep.ui.AiDraftTestState
import com.littlestar.sleep.ui.components.BabyAvatarBadge
import com.littlestar.sleep.ui.components.BirthDateHelper
import com.littlestar.sleep.ui.components.BirthDateValidation
import com.littlestar.sleep.ui.components.CartoonIcon
import com.littlestar.sleep.ui.components.CartoonIconKind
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

enum class ProfileSubPage(val topBarTitle: String) {
    MAIN("我的"),
    BABIES("宝宝档案"),
    APPEARANCE("外观与显示"),
    FAMILY("家庭成员"),
    AI_CONFIG("AI 模型配置"),
    AI_EDITOR("编辑 AI 模型配置"),
    REMINDERS("系统级定时提醒"),
    WIDGETS("桌面小组件（鸿蒙兼容）"),
    BACKUP("数据备份与恢复"),
    RITUALS("睡前仪式清单"),
    ABOUT("关于小星眠与法律声明")
}

private enum class ProfileWheelDialog {
    NONE, BED_REMINDER, MORNING_REMINDER
}

@Composable
fun ProfileScreen(
    family: com.littlestar.sleep.domain.FamilySync,
    subPage: ProfileSubPage,
    onNavigateSubPage: (ProfileSubPage) -> Unit,
    babies: List<BabyProfile>,
    activeBaby: BabyProfile?,
    themeMode: ThemeMode,
    ultraDarkNight: Boolean,
    aiProfiles: List<AiModelProfile>,
    activeAiProfile: AiModelProfile?,
    testingProfileIds: Set<String>,
    aiBatchTesting: Boolean,
    aiDraftTestState: AiDraftTestState,
    availableAiModels: List<String>,
    aiModelsLoading: Boolean,
    bedtimeReminder: BedtimeReminderSettings,
    morningReminder: MorningReminderSettings,
    nextBedtimeLabel: String?,
    nextMorningLabel: String?,
    ritualSteps: List<String>,
    onSwitchBaby: (Long) -> Unit,
    onAddBaby: (String, String, String, String) -> Unit,
    onUpdateBaby: (BabyProfile) -> Unit,
    onDeleteBaby: (BabyProfile) -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onToggleUltraDark: (Boolean) -> Unit,
    onSwitchAiProfile: (String) -> Unit,
    onSaveAiProfile: (AiModelProfile, Boolean) -> Unit,
    onDeleteAiProfile: (String) -> Unit,
    onResetAiEditorState: (AiModelProfile?) -> Unit,
    onFetchAiModels: (AiModelProfile) -> Unit,
    onTestDraftAiProfile: (AiModelProfile) -> Unit,
    onTestSingleAiProfile: (String) -> Unit,
    onTestAllAiProfiles: () -> Unit,
    onUpdateBedtimeReminder: ((BedtimeReminderSettings) -> BedtimeReminderSettings) -> Unit,
    onUpdateMorningReminder: ((MorningReminderSettings) -> MorningReminderSettings) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onTestBedtimeNotif: () -> Unit,
    onTestMorningNotif: () -> Unit,
    onUpdateRitualSteps: (List<String>) -> Unit,
    onExportFullJson: () -> Unit,
    onImportFullJson: () -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onMessage: (String) -> Unit
) {
    var editingBaby by remember { mutableStateOf<BabyProfile?>(null) }
    var showAddBabyDialog by remember { mutableStateOf(false) }
    var babyToDelete by remember { mutableStateOf<BabyProfile?>(null) }
    var activeWheel by remember { mutableStateOf(ProfileWheelDialog.NONE) }

    // 正在新建或编辑的 AI 配置草稿
    var editingAiProfile by remember { mutableStateOf<AiModelProfile?>(null) }
    var isEditingExistingAi by remember { mutableStateOf(false) }

    fun openCreateAiEditor(preset: AiProviderPreset) {
        val fresh = AiModelProfile.fromPreset(preset)
        editingAiProfile = fresh
        isEditingExistingAi = false
        onResetAiEditorState(null)
        onNavigateSubPage(ProfileSubPage.AI_EDITOR)
    }

    fun openExistingAiEditor(profile: AiModelProfile) {
        editingAiProfile = profile
        isEditingExistingAi = true
        onResetAiEditorState(profile)
        onNavigateSubPage(ProfileSubPage.AI_EDITOR)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (subPage != ProfileSubPage.MAIN && subPage != ProfileSubPage.AI_EDITOR) {
            SubPageBackBar(
                backLabel = "返回「我的」",
                title = subPage.topBarTitle,
                onBack = { onNavigateSubPage(ProfileSubPage.MAIN) }
            )
        }

        when (subPage) {
            ProfileSubPage.FAMILY -> activeBaby?.let { FamilyScreen(it, family, onSwitchBaby) }
            ProfileSubPage.MAIN, ProfileSubPage.APPEARANCE, ProfileSubPage.BABIES -> ProfileMainContent(
                section = subPage,
                babies = babies,
                activeBaby = activeBaby,
                themeMode = themeMode,
                ultraDarkNight = ultraDarkNight,
                aiProfiles = aiProfiles,
                activeAiProfile = activeAiProfile,
                bedtimeReminder = bedtimeReminder,
                morningReminder = morningReminder,
                nextBedtimeLabel = nextBedtimeLabel,
                ritualStepsCount = ritualSteps.size,
                onSwitchBaby = onSwitchBaby,
                onOpenAddBaby = { showAddBabyDialog = true },
                onEditBaby = { editingBaby = it },
                onDeleteBabyRequest = { babyToDelete = it },
                onChangeThemeMode = onChangeThemeMode,
                onToggleUltraDark = onToggleUltraDark,
                onNavigateSubPage = onNavigateSubPage
            )
            ProfileSubPage.AI_CONFIG -> AiConfigHubSubPage(
                profiles = aiProfiles,
                activeProfile = activeAiProfile,
                testingProfileIds = testingProfileIds,
                batchTesting = aiBatchTesting,
                onSwitchProfile = onSwitchAiProfile,
                onEditProfile = { openExistingAiEditor(it) },
                onCreateFromPreset = { openCreateAiEditor(it) },
                onTestSingleProfile = onTestSingleAiProfile,
                onTestAllProfiles = onTestAllAiProfiles
            )
            ProfileSubPage.AI_EDITOR -> {
                val target = editingAiProfile ?: AiModelProfile.fromPreset(AiProviderPreset.DEEPSEEK)
                AiEditorSubPage(
                    initialProfile = target,
                    isExisting = isEditingExistingAi,
                    draftTestState = aiDraftTestState,
                    availableModels = availableAiModels,
                    modelsLoading = aiModelsLoading,
                    onBack = { onNavigateSubPage(ProfileSubPage.AI_CONFIG) },
                    onSave = { saved ->
                        onSaveAiProfile(saved, !isEditingExistingAi)
                        onNavigateSubPage(ProfileSubPage.AI_CONFIG)
                    },
                    onDelete = {
                        onDeleteAiProfile(target.id)
                        onNavigateSubPage(ProfileSubPage.AI_CONFIG)
                    },
                    onFetchModels = onFetchAiModels,
                    onTestDraft = onTestDraftAiProfile
                )
            }
            ProfileSubPage.REMINDERS -> RemindersSubPage(
                bedtimeReminder = bedtimeReminder,
                morningReminder = morningReminder,
                nextBedtimeLabel = nextBedtimeLabel,
                nextMorningLabel = nextMorningLabel,
                onUpdateBedtimeReminder = onUpdateBedtimeReminder,
                onUpdateMorningReminder = onUpdateMorningReminder,
                onPickBedTime = { activeWheel = ProfileWheelDialog.BED_REMINDER },
                onPickMorningTime = { activeWheel = ProfileWheelDialog.MORNING_REMINDER },
                onRequestNotificationPermission = onRequestNotificationPermission,
                onTestBedtimeNotif = onTestBedtimeNotif,
                onTestMorningNotif = onTestMorningNotif,
                onMessage = onMessage
            )
            ProfileSubPage.WIDGETS -> WidgetsSubPage(onMessage = onMessage)
            ProfileSubPage.BACKUP -> BackupSubPage(
                onExportFullJson = onExportFullJson,
                onImportFullJson = onImportFullJson,
                onExportCsv = onExportCsv,
                onImportCsv = onImportCsv
            )
            ProfileSubPage.RITUALS -> RitualsSubPage(
                ritualSteps = ritualSteps,
                onSaveRituals = onUpdateRitualSteps
            )
            ProfileSubPage.ABOUT -> AboutLegalSubPage()
        }

        Spacer(Modifier.height(16.dp))
    }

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
                    onUpdateBaby(target.copy(name = name, gender = gender, birthDate = birthDate, avatarKey = avatar))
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
}

@Composable
private fun SubPageBackBar(
    backLabel: String,
    title: String,
    onBack: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val glass = LocalGlassColors.current
    GlassCard(contentPadding = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onBack)
                    .padding(vertical = 4.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "返回", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(4.dp))
                Text(backLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("· $title", fontSize = 12.sp, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (trailingAction != null) {
                Spacer(Modifier.width(6.dp))
                trailingAction()
            }
        }
    }
}

// ==============================================================================
// 主菜单页
// ==============================================================================

@Composable
private fun ProfileMainContent(
    section: ProfileSubPage,
    babies: List<BabyProfile>,
    activeBaby: BabyProfile?,
    themeMode: ThemeMode,
    ultraDarkNight: Boolean,
    aiProfiles: List<AiModelProfile>,
    activeAiProfile: AiModelProfile?,
    bedtimeReminder: BedtimeReminderSettings,
    morningReminder: MorningReminderSettings,
    nextBedtimeLabel: String?,
    ritualStepsCount: Int,
    onSwitchBaby: (Long) -> Unit,
    onOpenAddBaby: () -> Unit,
    onEditBaby: (BabyProfile) -> Unit,
    onDeleteBabyRequest: (BabyProfile) -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onToggleUltraDark: (Boolean) -> Unit,
    onNavigateSubPage: (ProfileSubPage) -> Unit
) {
    val glass = LocalGlassColors.current

    if (section == ProfileSubPage.BABIES) {
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("宝宝档案管理", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(2.dp))
                Text("多宝家庭一键切换，分别记录睡眠情况", fontSize = 12.sp, color = glass.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onOpenAddBaby,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Sticker(R.drawable.q_new_baby, 22.dp)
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
                        MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.24f else 0.13f)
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
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            BabyAvatarBadge(avatarKey = baby.avatarKey, size = 46.dp, selected = isSelected)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = baby.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isSelected) {
                                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primary) {
                                            Text(
                                                "当前",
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
                        Row {
                            IconButton(onClick = { onEditBaby(baby) }, modifier = Modifier.size(36.dp)) {
                                Sticker(R.drawable.q_edit, 22.dp, "编辑")
                            }
                            if (babies.size > 1) {
                                IconButton(onClick = { onDeleteBabyRequest(baby) }, modifier = Modifier.size(36.dp)) {
                                    Sticker(R.drawable.q_remove, 22.dp, "删除")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

        return
    }
    if (section == ProfileSubPage.APPEARANCE) {
    GlassCard {
        Text("外观与卧室护眼", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                GlassSelectTile(
                    title = mode.label,
                    selected = themeMode == mode,
                    onClick = { onChangeThemeMode(mode) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("夜间极暗护眼模式（OLED 友好）", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                Text("全黑卧室半夜打卡压低亮度与高光，不晃眼", fontSize = 11.sp, color = glass.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = ultraDarkNight, onCheckedChange = onToggleUltraDark)
        }
    }
        return
    }
    GlassCard(onClick = { onNavigateSubPage(ProfileSubPage.BABIES) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            activeBaby?.let { BabyAvatarBadge(it.avatarKey, 64.dp) }
            Column(Modifier.weight(1f)) {
                Heading(activeBaby?.name ?: "宝宝档案")
                Hint("${activeBaby?.formatAgeLabel().orEmpty()} · ${babies.size} 个宝宝档案")
            }
            Text("›", fontSize = 22.sp)
        }
    }
    GlassCard {
        Entry("家庭成员", "邀请家人、设置权限与同步", R.drawable.q_new_baby) { onNavigateSubPage(ProfileSubPage.FAMILY) }
        Entry("外观与显示", if (ultraDarkNight) "极暗护眼" else themeMode.label, R.drawable.q_sun) { onNavigateSubPage(ProfileSubPage.APPEARANCE) }
    }

    // 3. 规整二级功能菜单列表
    GlassCard(contentPadding = 6.dp) {
        val aiBadge = when {
            activeAiProfile != null && activeAiProfile.isConfigured ->
                if (aiProfiles.size > 1) "${activeAiProfile.name} · ${aiProfiles.size}个" else activeAiProfile.name
            aiProfiles.isNotEmpty() -> "${aiProfiles.size} 个待完善"
            else -> "未配置"
        }
        val remBadge = when {
            bedtimeReminder.enabled && morningReminder.enabled -> "晚间+早晨已开"
            bedtimeReminder.enabled -> nextBedtimeLabel ?: "睡前已开"
            morningReminder.enabled -> "早晨打卡已开"
            else -> "未开启"
        }

        ProfileMenuRow(
            icon = R.drawable.q_robot,
            title = "AI 模型配置",
            subtitle = "多模型卡片管理 · 一键切换主力/备用 · 批量测速",
            statusText = aiBadge,
            statusHighlight = activeAiProfile?.isConfigured == true,
            onClick = { onNavigateSubPage(ProfileSubPage.AI_CONFIG) }
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), color = glass.glassBorder)
        ProfileMenuRow(
            icon = R.drawable.q_bell,
            title = "系统级定时提醒",
            subtitle = "晚间睡前闹钟 · 早晨通知栏三键打卡",
            statusText = remBadge,
            statusHighlight = bedtimeReminder.enabled || morningReminder.enabled,
            onClick = { onNavigateSubPage(ProfileSubPage.REMINDERS) }
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), color = glass.glassBorder)
        ProfileMenuRow(
            icon = R.drawable.q_widgets,
            title = "桌面快捷小组件",
            subtitle = "4×2 看板 / 2×2 迷你卡 · 已适配华为鸿蒙",
            statusText = "查看引导",
            onClick = { onNavigateSubPage(ProfileSubPage.WIDGETS) }
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), color = glass.glassBorder)
        ProfileMenuRow(
            icon = R.drawable.q_database,
            title = "数据备份与恢复",
            subtitle = "JSON 备份与导入 · Excel CSV 表格",
            statusText = "JSON / CSV",
            onClick = { onNavigateSubPage(ProfileSubPage.BACKUP) }
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), color = glass.glassBorder)
        ProfileMenuRow(
            icon = R.drawable.q_book,
            title = "睡前仪式清单",
            subtitle = "自定义每晚睡前流程步骤",
            statusText = "${ritualStepsCount} 步",
            onClick = { onNavigateSubPage(ProfileSubPage.RITUALS) }
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), color = glass.glassBorder)
        ProfileMenuRow(
            icon = R.drawable.q_info,
            title = "关于小星眠与法律声明",
            subtitle = "版本介绍 · 本地隐私承诺 · 健康免责声明",
            statusText = "v${BuildConfig.VERSION_NAME}",
            onClick = { onNavigateSubPage(ProfileSubPage.ABOUT) }
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: Int,
    title: String,
    subtitle: String,
    statusText: String,
    statusHighlight: Boolean = false,
    onClick: () -> Unit
) {
    val glass = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(glass.chipSurface),
                contentAlignment = Alignment.Center
            ) {
                Sticker(icon, 26.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
                Text(subtitle, fontSize = 11.sp, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (statusHighlight) glass.refreshedBg else glass.chipSurface
            ) {
                Text(
                    text = statusText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (statusHighlight) StatusRefreshed else glass.textSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = glass.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

// ==============================================================================
// 二级页 1：CC-Switch 风格 AI 模型配置总览页（多模型卡片列表 + 4 套快捷新建模板 + 批量测速）
// ==============================================================================

@Composable
private fun AiConfigHubSubPage(
    profiles: List<AiModelProfile>,
    activeProfile: AiModelProfile?,
    testingProfileIds: Set<String>,
    batchTesting: Boolean,
    onSwitchProfile: (String) -> Unit,
    onEditProfile: (AiModelProfile) -> Unit,
    onCreateFromPreset: (AiProviderPreset) -> Unit,
    onTestSingleProfile: (String) -> Unit,
    onTestAllProfiles: () -> Unit
) {
    val glass = LocalGlassColors.current
    var choosingModel by remember { mutableStateOf(false) }

    // 1. 当前使用模型卡片（主力展示）
    Text(
        text = "当前使用模型",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = glass.textSecondary,
        modifier = Modifier.padding(start = 4.dp)
    )

    if (activeProfile != null) {
        val statusColor = when (activeProfile.lastTestSuccess) {
            true -> StatusRefreshed
            false -> StatusHeavy
            null -> StatusMild
        }
        val statusBg = when (activeProfile.lastTestSuccess) {
            true -> glass.refreshedBg
            false -> glass.heavyBg
            null -> glass.mildBg
        }
        val statusBadgeText = when (activeProfile.lastTestSuccess) {
            true -> activeProfile.lastLatencyMs?.let { "连通正常 · 延迟 ${it}ms" } ?: "连通正常"
            false -> "连接异常 · 点击测试"
            null -> if (activeProfile.isConfigured) "待测试" else "密钥未填"
        }

        val heroShape = RoundedCornerShape(22.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(heroShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            statusColor.copy(alpha = if (glass.isDark) 0.18f else 0.12f),
                            glass.glassFillBottom
                        )
                    )
                )
                .border(1.4.dp, statusColor.copy(alpha = 0.72f), heroShape)
                .clickable { onEditProfile(activeProfile) }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    ModelBadge(activeProfile.presetId)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "主力模型：${activeProfile.name}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = statusBg) {
                    Text(
                        text = "● $statusBadgeText",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(start = 2.dp)) {
                Text(
                    text = "• 模型名称：${activeProfile.modelName.ifBlank { "未填写" }}",
                    fontSize = 12.sp,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "• 接口地址：${activeProfile.baseUrl.ifBlank { "未填写" }}",
                    fontSize = 12.sp,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "• 密钥安全：${activeProfile.maskedApiKey()}",
                    fontSize = 12.sp,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = glass.chipSurface) {
                    Text(
                        text = activeProfile.protocol.label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = glass.chipSurface) {
                    Text(
                        text = "智能睡眠分析就绪",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = glass.textSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    } else {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CartoonIcon(CartoonIconKind.AI_SPARKLE, size = 32.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("尚未添加任何 AI 模型", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("点击下方「添加模型」，选择服务商即可开始配置。", fontSize = 12.sp, color = glass.textSecondary)
                }
            }
        }
    }

    // 2. 已保存的模型列表（点击卡片一键切换）
    Text(
        text = "已保存的模型列表（点击卡片一键切换）",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = glass.textSecondary,
        modifier = Modifier.padding(start = 4.dp)
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        profiles.forEach { profile ->
            val isActive = profile.id == activeProfile?.id
            val isTesting = profile.id in testingProfileIds
            val cardShape = RoundedCornerShape(18.dp)
            val borderColor = if (isActive) MaterialTheme.colorScheme.primary else glass.glassBorder
            val cardBg = if (isActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.22f else 0.12f)
            } else {
                glass.glassFillTop
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(cardBg)
                    .border(if (isActive) 1.5.dp else 1.dp, borderColor, cardShape)
                    .clickable { if (!isActive) onSwitchProfile(profile.id) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    ModelBadge(profile.presetId)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (isActive) "${profile.name} (主力)" else profile.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val dotColor = when (profile.lastTestSuccess) {
                                true -> StatusRefreshed
                                false -> StatusHeavy
                                null -> StatusMild
                            }
                            val statusShort = when {
                                isTesting -> "测速中..."
                                profile.lastTestSuccess == true -> profile.lastLatencyMs?.let { "${it}ms" } ?: "正常"
                                profile.lastTestSuccess == false -> "失败"
                                else -> "待测试"
                            }
                            Text(
                                text = "● $statusShort",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = dotColor,
                                maxLines = 1
                            )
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
                }

                Spacer(Modifier.width(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isActive) {
                        Surface(
                            onClick = { onTestSingleProfile(profile.id) },
                            shape = RoundedCornerShape(10.dp),
                            color = glass.chipSurface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp)
                                } else {
                                    Text("测试", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                                }
                            }
                        }
                    } else {
                        Surface(
                            onClick = { onSwitchProfile(profile.id) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "切换",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onEditProfile(profile) },
                        modifier = Modifier.size(32.dp)
                    ) {
                    Sticker(R.drawable.q_edit, 22.dp, "编辑模型")
                    }
                }
            }
        }

        Surface(
            onClick = { choosingModel = true },
            shape = RoundedCornerShape(20.dp),
            color = glass.glassFillTop,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Sticker(R.drawable.q_robot, 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("添加模型", fontWeight = FontWeight.Bold, color = glass.textPrimary)
                    Text("选择服务商或配置自定义接口", fontSize = 12.sp, color = glass.textSecondary)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = glass.textSecondary)
            }
        }
    }

    if (choosingModel) {
        Dialog(onDismissRequest = { choosingModel = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = glass.dialogFillTop) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("添加模型", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                        IconButton(onClick = { choosingModel = false }) {
                            Icon(Icons.Default.Close, "关闭", tint = glass.textSecondary)
                        }
                    }
                    AiProviderPreset.entries.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { preset ->
                                Surface(
                                    onClick = {
                                        choosingModel = false
                                        onCreateFromPreset(preset)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(18.dp),
                                    color = glass.glassFillTop,
                                    border = BorderStroke(1.dp, glass.glassBorder)
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ModelBadge(preset.id)
                                        Text(preset.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                                        Text(preset.protocol.label, fontSize = 11.sp, color = glass.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 4. 底部提示条 + 测试全部模型连通性按钮
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = glass.chipSurface.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "提示：支持保存多个配置。在「AI分析」页生成报告时可直接切换备用模型，无惧单接口限流。",
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = glass.textSecondary,
            modifier = Modifier.padding(12.dp)
        )
    }

    Button(
        onClick = onTestAllProfiles,
        enabled = profiles.isNotEmpty() && !batchTesting,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(24.dp)
    ) {
        if (batchTesting) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.width(8.dp))
            Text("正在批量测试连通性...", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        } else {
            Text("测试全部模型连通性", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ==============================================================================
// 二级页 1B：独立的「新增 / 编辑 AI 模型配置」页面（编辑互不覆盖，完整回显已存参数）
// ==============================================================================

@Composable
private fun AiEditorSubPage(
    initialProfile: AiModelProfile,
    isExisting: Boolean,
    draftTestState: AiDraftTestState,
    availableModels: List<String>,
    modelsLoading: Boolean,
    onBack: () -> Unit,
    onSave: (AiModelProfile) -> Unit,
    onDelete: () -> Unit,
    onFetchModels: (AiModelProfile) -> Unit,
    onTestDraft: (AiModelProfile) -> Unit
) {
    val glass = LocalGlassColors.current

    var nameInput by remember(initialProfile.id) { mutableStateOf(initialProfile.name) }
    var protocol by remember(initialProfile.id) { mutableStateOf(initialProfile.protocol) }
    var baseUrlInput by remember(initialProfile.id) { mutableStateOf(initialProfile.baseUrl) }
    var apiKeyInput by remember(initialProfile.id) { mutableStateOf(initialProfile.apiKey) }
    var modelInput by remember(initialProfile.id) { mutableStateOf(initialProfile.modelName) }
    var promptInput by remember(initialProfile.id) { mutableStateOf(initialProfile.customPrompt) }
    var showApiKey by remember { mutableStateOf(false) }
    var showModelPickerDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showUnsavedConfirm by remember { mutableStateOf(false) }

    val hasUnsavedChanges = nameInput.trim() != initialProfile.name ||
        protocol != initialProfile.protocol ||
        baseUrlInput.trim() != initialProfile.baseUrl ||
        apiKeyInput.trim() != initialProfile.apiKey ||
        modelInput.trim() != initialProfile.modelName ||
        promptInput.trim() != initialProfile.customPrompt

    val resolvedUrlPreview = remember(baseUrlInput, protocol, modelInput) {
        AiSleepClient.buildChatEndpointUrl(baseUrlInput, protocol, modelInput)
    }

    fun buildDraft(): AiModelProfile {
        val keepTestStatus = draftTestState.success != null &&
            baseUrlInput.trim() == baseUrlInput.trim()
        return initialProfile.copy(
            name = nameInput.trim().ifBlank { modelInput.trim().ifBlank { "未命名模型" } },
            protocolId = protocol.id,
            baseUrl = baseUrlInput.trim(),
            apiKey = apiKeyInput.trim(),
            modelName = modelInput.trim(),
            customPrompt = promptInput.trim(),
            lastTestSuccess = if (keepTestStatus) draftTestState.success else initialProfile.lastTestSuccess,
            lastLatencyMs = if (keepTestStatus) draftTestState.latencyMs else initialProfile.lastLatencyMs,
            lastTestMessage = if (keepTestStatus) draftTestState.message else initialProfile.lastTestMessage
        )
    }

    SubPageBackBar(
        backLabel = "返回模型列表",
        title = if (isExisting) "编辑配置" else "新增配置",
        onBack = {
            if (hasUnsavedChanges) showUnsavedConfirm = true else onBack()
        },
        trailingAction = if (isExisting) {
            {
                Surface(
                    onClick = { showDeleteConfirm = true },
                    shape = RoundedCornerShape(10.dp),
                    color = glass.heavyBg
                ) {
                    Sticker(R.drawable.q_remove, 28.dp, "删除此模型")
                }
            }
        } else null
    )

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModelBadge(initialProfile.presetId)
            Text(
                text = if (isExisting) "编辑 AI 模型配置" else "新增 AI 模型配置",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
        }
        Spacer(Modifier.height(2.dp))
        Text("配置独立参数与密钥，切换协议或保存均互不覆盖", fontSize = 11.sp, color = glass.textSecondary)

        Spacer(Modifier.height(12.dp))
        Text("配置名称", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(
            value = nameInput,
            onValueChange = { if (it.length <= 30) nameInput = it },
            placeholder = { Text("例如：DeepSeek 官方 R1 / Gemini 备用") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        Spacer(Modifier.height(12.dp))
        Text("协议类型", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AiProtocolType.entries.forEach { proto ->
                GlassSelectTile(
                    title = proto.label,
                    selected = protocol == proto,
                    onClick = { protocol = proto },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(protocol.desc, fontSize = 11.sp, color = glass.textSecondary)

        Spacer(Modifier.height(12.dp))
        Text("接口地址 (Base URL)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(
            value = baseUrlInput,
            onValueChange = { baseUrlInput = it },
            placeholder = { Text("https://api.deepseek.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        if (resolvedUrlPreview.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Surface(shape = RoundedCornerShape(10.dp), color = glass.chipSurface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                    Text("最终自动拼接请求地址预览：", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(resolvedUrlPreview, fontSize = 11.sp, color = glass.textSecondary)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("API Key（仅存本机，备份默认排除）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(
            value = apiKeyInput,
            onValueChange = { apiKeyInput = it },
            placeholder = { Text("填入 sk-... 或对应服务商密钥") },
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

        Spacer(Modifier.height(12.dp))
        Text("模型名称 (Model)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(
            value = modelInput,
            onValueChange = { modelInput = it },
            placeholder = { Text("如 deepseek-chat / gemini-2.5-flash / gpt-4o-mini") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { onFetchModels(buildDraft()) },
                enabled = !modelsLoading,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                if (modelsLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                } else {
                    Sticker(R.drawable.q_history, 20.dp)
                    Spacer(Modifier.width(4.dp))
                }
                Text("拉取可用模型", fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = { showModelPickerDialog = true },
                enabled = availableModels.isNotEmpty(),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Text(
                    text = if (availableModels.isNotEmpty()) "选择模型 (${availableModels.size})" else "选择模型",
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("自定义分析偏好（可选）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(
            value = promptInput,
            onValueChange = { promptInput = it },
            placeholder = { Text("如：重点分析如何减少赖床、给出简洁 3 条建议") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        if (draftTestState.message.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            val pillBg = when (draftTestState.success) {
                true -> glass.refreshedBg
                false -> glass.heavyBg
                null -> glass.chipSurface
            }
            val pillFg = when (draftTestState.success) {
                true -> StatusRefreshed
                false -> StatusHeavy
                null -> glass.textPrimary
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = pillBg,
                border = BorderStroke(1.dp, pillFg.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "● ${draftTestState.message}",
                    fontSize = 12.sp,
                    color = pillFg,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { onTestDraft(buildDraft()) },
                enabled = !draftTestState.isTesting,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                if (draftTestState.isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("测试连通性", fontSize = 13.sp, maxLines = 1)
            }
            Button(
                onClick = { onSave(buildDraft()) },
                enabled = baseUrlInput.isNotBlank() && modelInput.isNotBlank(),
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Text("保存配置", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }

    // 高不透明度磨砂「选择模型」弹窗（防止与底层文字重叠）
    if (showModelPickerDialog && availableModels.isNotEmpty()) {
        Dialog(
            onDismissRequest = { showModelPickerDialog = false },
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
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("选择当前 Key 可用模型", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        IconButton(onClick = { showModelPickerDialog = false }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "关闭", tint = glass.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableModels.forEach { m ->
                            val isSel = m == modelInput.trim()
                            Surface(
                                onClick = {
                                    modelInput = m
                                    showModelPickerDialog = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else glass.chipSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = m,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSel) MaterialTheme.colorScheme.primary else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除「${initialProfile.name}」？") },
            text = { Text("删除后该配置的接口地址与本地密钥将被移除，已生成的历史 AI 睡眠报告不受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            }
        )
    }

    if (showUnsavedConfirm) {
        AlertDialog(
            onDismissRequest = { showUnsavedConfirm = false },
            title = { Text("放弃未保存的修改？") },
            text = { Text("您刚才修改了模型参数但尚未点击「保存配置」，确定返回吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showUnsavedConfirm = false
                    onSave(buildDraft())
                }) { Text("保存并返回", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showUnsavedConfirm = false
                    onBack()
                }) { Text("直接放弃") }
            }
        )
    }
}

// ==============================================================================
// 二级页 2：系统级定时提醒
// ==============================================================================

@Composable
private fun RemindersSubPage(
    bedtimeReminder: BedtimeReminderSettings,
    morningReminder: MorningReminderSettings,
    nextBedtimeLabel: String?,
    nextMorningLabel: String?,
    onUpdateBedtimeReminder: ((BedtimeReminderSettings) -> BedtimeReminderSettings) -> Unit,
    onUpdateMorningReminder: ((MorningReminderSettings) -> MorningReminderSettings) -> Unit,
    onPickBedTime: () -> Unit,
    onPickMorningTime: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onTestBedtimeNotif: () -> Unit,
    onTestMorningNotif: () -> Unit,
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

    GlassCard {
        if (!hasNotifPerm) {
            Surface(shape = RoundedCornerShape(12.dp), color = glass.mildBg, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("尚未允许通知权限，无法弹出提醒", fontSize = 12.sp, color = StatusMild, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = onRequestNotificationPermission, shape = RoundedCornerShape(10.dp)) {
                        Text("去开启", fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if ((bedtimeReminder.enabled || morningReminder.enabled) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasExactAlarm
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = glass.chipSurface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("建议开启「闹钟与提醒」确保准点推送", fontSize = 12.sp, color = glass.textSecondary, modifier = Modifier.weight(1f))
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
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("去设置", fontSize = 12.sp) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("晚间睡前定时提醒", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = glass.textPrimary)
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
            Spacer(Modifier.height(6.dp))
            val leadRows = remember {
                listOf(
                    listOf(0 to "准点提醒", 10 to "提前 10 分钟"),
                    listOf(15 to "提前 15 分钟", 30 to "提前 30 分钟")
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                leadRows.forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            onClick = onPickBedTime,
            shape = RoundedCornerShape(12.dp),
            color = glass.chipSurface.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (bedtimeReminder.followRecommended) "兜底提醒时间（拨码）" else "固定提醒时间（拨码）", fontSize = 13.sp, color = glass.textSecondary)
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
                Text("早晨通知栏一键补填起床状态", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = glass.textPrimary)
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
            onClick = onPickMorningTime,
            shape = RoundedCornerShape(12.dp),
            color = glass.chipSurface.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("早晨提醒时间（拨码）", fontSize = 13.sp, color = glass.textSecondary)
                Text(
                    text = TimeUtils.formatClock(morningReminder.hour, morningReminder.minute),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(
                onClick = { if (!hasNotifPerm) onRequestNotificationPermission() else onTestBedtimeNotif() },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text("测试睡前通知", fontSize = 12.sp, maxLines = 1) }

            FilledTonalButton(
                onClick = { if (!hasNotifPerm) onRequestNotificationPermission() else onTestMorningNotif() },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text("测试早晨通知", fontSize = 12.sp, maxLines = 1) }
        }
    }
}

// ==============================================================================
// 二级页 3：桌面小组件（鸿蒙兼容）
// ==============================================================================

@Composable
private fun WidgetsSubPage(onMessage: (String) -> Unit) {
    val context = LocalContext.current
    val glass = LocalGlassColors.current
    GlassCard {
        var mini by remember { mutableStateOf(false) }
        ChoicePair("睡眠看板 4×2", "迷你打卡 2×2", mini) { mini = it }
        Spacer(Modifier.height(12.dp))
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(if (mini) R.drawable.widget_preview_mini else R.drawable.widget_preview_large),
            "桌面小组件预览", Modifier.fillMaxWidth().height(146.dp))
        Hint("在桌面依次记录上床、熄灯和入睡时间。")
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
                shape = RoundedCornerShape(12.dp)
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
                shape = RoundedCornerShape(12.dp)
            ) { Text("添加 2×2 迷你卡", fontSize = 12.sp, maxLines = 1) }
        }
        Spacer(Modifier.height(12.dp))
        Surface(shape = RoundedCornerShape(12.dp), color = glass.chipSurface, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "华为鸿蒙（HarmonyOS）手动添加路径：\n" +
                    "1. 桌面双指捏合 → 点底部「服务卡片」\n" +
                    "2. 一直滑到页面最底部，点击蓝色小字「窗口小工具」\n" +
                    "3. 找到「小星眠」，选择 4×2 或 2×2 拖到桌面\n" +
                    "4. 建议在手机「设置 → 应用启动管理 → 小星眠」改为手动管理并允许后台活动。",
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = glass.textPrimary,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

// ==============================================================================
// 二级页 4：数据备份与恢复
// ==============================================================================

@Composable
private fun BackupSubPage(
    onExportFullJson: () -> Unit,
    onImportFullJson: () -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit
) {
    val glass = LocalGlassColors.current

    GlassCard {
        Text("完整备份与换机迁移（JSON 格式）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "备份宝宝档案、睡眠记录、AI 报告、改善计划、睡前仪式与提醒设置。请妥善保管文件，导入前核对同编号档案。\n不包含头像照片、AI API Key 和家庭连接凭据。",
            fontSize = 12.sp,
            color = glass.textSecondary,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onExportFullJson,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text("导出完整备份", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }

            FilledTonalButton(
                onClick = onImportFullJson,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text("恢复完整备份", fontSize = 13.sp, maxLines = 1) }
        }
    }

    GlassCard {
        Text("Excel 表格备份（CSV 格式）", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text("导出当前宝宝的睡眠记录表（带 UTF-8 BOM），方便用 Excel / WPS 查阅或交给儿保医生。", fontSize = 12.sp, color = glass.textSecondary)
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(
                onClick = onExportCsv,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text("导出 CSV", fontSize = 13.sp, maxLines = 1) }

            OutlinedButton(
                onClick = onImportCsv,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) { Text("导入 CSV", fontSize = 13.sp, maxLines = 1) }
        }
    }
}

// ==============================================================================
// 二级页 5：自定义睡前仪式清单
// ==============================================================================

@Composable
private fun RitualsSubPage(
    ritualSteps: List<String>,
    onSaveRituals: (List<String>) -> Unit
) {
    val glass = LocalGlassColors.current
    var rawText by remember(ritualSteps) { mutableStateOf(ritualSteps.joinToString("\n")) }
    GlassCard {
        Text("编辑睡前仪式步骤", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text("每行输入一个固定步骤（建议 3~6 步），帮助宝宝建立稳定的睡眠条件反射。", fontSize = 12.sp, color = glass.textSecondary)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = rawText,
            onValueChange = { rawText = it },
            minLines = 5,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val steps = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                if (steps.isNotEmpty()) onSaveRituals(steps)
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) { Text("保存睡前仪式清单", fontWeight = FontWeight.Bold) }
    }
}

// ==============================================================================
// 二级页 6：关于软件与法律声明
// ==============================================================================

@Composable
private fun AboutLegalSubPage() {
    val glass = LocalGlassColors.current
    GlassCard {
        Text("小星眠 · LittleStarSleep v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text("版本代号：Build 8 · 多宝宝家庭离线睡眠追踪与多模型 AI 作息助手", fontSize = 12.sp, color = glass.textSecondary)
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = glass.glassBorder)

        Text("一、隐私与本地数据声明", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "1. 日常记录保存在本机。启用家庭共享后，获邀设备可以接收宝宝昵称、睡眠记录、作息标签与备注。允许记录的成员还可以修改或删除记录。移除成员不会清除已收到的副本。\n" +
                "2. 家庭同步通过 Wi-Fi 或已连接的私有网络直连家长手机。共享档案在前台自动同步，可在家庭成员页关闭共享或断开连接。\n" +
                "3. 拉取模型、测试连接及确认发送报告时，应用访问您配置的第三方模型服务。发送前请核对预览内容和服务商隐私条款。\n" +
                "4. 导出备份不包含头像照片、模型密钥和家庭连接凭据。备份包含家庭记录与报告，请勿公开分享。",
            fontSize = 12.sp,
            lineHeight = 19.sp,
            color = glass.textSecondary
        )

        Spacer(Modifier.height(12.dp))
        Text("二、健康与育儿免责声明", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "1. 本软件提供的最佳上床/入睡时间推算、AASM 年龄段睡眠参考区间、清醒窗口提醒、白噪音安抚及第三方 AI 生成的分析报告，均仅供家庭日常作息记录与科普参考，不构成任何医疗诊断或临床治疗方案。\n" +
                "2. 如儿童出现持续打鼾、呼吸暂停、频繁剧烈夜惊、生长发育异常或其他睡眠障碍，请及时前往正规医院儿科或儿童保健科就诊。",
            fontSize = 12.sp,
            lineHeight = 19.sp,
            color = glass.textSecondary
        )

        Spacer(Modifier.height(12.dp))
        Text("三、软件许可与数据备份提示", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = glass.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "本软件按「现状」提供供家庭个人非商业使用。请定期使用「我的 → 数据备份与恢复」导出完整 JSON 备份，防止设备损坏、误卸载或重置造成记录丢失。",
            fontSize = 12.sp,
            lineHeight = 19.sp,
            color = glass.textSecondary
        )
    }
}

// ==============================================================================
// 精装高不透明度毛玻璃「添加 / 编辑宝宝」弹窗
// ==============================================================================

@Composable
private fun BabyEditorDialog(
    initial: BabyProfile?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String) -> Unit
) {
    val glass = LocalGlassColors.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var gender by remember { mutableStateOf(initial?.gender ?: "男宝") }
    var birthDigits by remember { mutableStateOf(BirthDateHelper.extractDigits(initial?.birthDate ?: "")) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var avatarKey by remember { mutableStateOf(initial?.avatarKey ?: BabyAvatar.BEAR.key) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    val pickPhoto = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = true
            photoError = null
            scope.launch {
                try {
                    preview = withContext(Dispatchers.IO) { AvatarPhotos.thumbnail(context, uri) }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    photoError = "无法读取这张照片，请换一张重试"
                } finally {
                    busy = false
                }
            }
        }
    }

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
                        colors = listOf(glass.dialogFillTop, glass.dialogFillBottom)
                    )
                )
                .border(1.2.dp, glass.dialogBorder, shape)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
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

                Surface(shape = RoundedCornerShape(20.dp), color = glass.chipSurface.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            BabyAvatarBadge(avatarKey = avatarKey, preview = preview, size = 58.dp, selected = true)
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
                            Text("$gender · $agePreview", fontSize = 12.sp, color = glass.textSecondary, maxLines = 1)
                        }
                    }
                }

                OutlinedButton(
                    onClick = { pickPhoto.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Sticker(R.drawable.q_camera, 24.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(if (busy) "处理中…" else if (preview != null || AvatarPhotos.isPhoto(avatarKey)) "更换本地照片" else "从本地选择照片")
                }
                Text(photoError ?: "头像仅保存在本机，不随备份导出。选择下方卡通头像可替换照片。",
                    fontSize = 12.sp, color = if (photoError == null) glass.textSecondary else StatusHeavy)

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

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("宝宝性别", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                    val genderSpecs = listOf(
                        "男宝" to Color(0xFF3B82F6),
                        "女宝" to Color(0xFFEC4899),
                        "宝宝" to Color(0xFF8B5CF6)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        genderSpecs.forEach { (g, accent) ->
                            GlassSelectTile(title = g, selected = gender == g, accentColor = accent, onClick = { gender = g }, modifier = Modifier.weight(1f))
                        }
                    }
                }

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
                        onValueChange = { incoming -> birthDigits = BirthDateHelper.extractDigits(incoming) },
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
                        is BirthDateValidation.Empty -> Text("连续输入 8 位数字（如 20230601），系统自动匹配科学睡眠基准", fontSize = 11.sp, color = glass.textSecondary)
                        is BirthDateValidation.Incomplete -> Text("请继续输入完整 8 位数字（还差 ${dateValidation.remainingDigits} 位）", fontSize = 11.sp, color = StatusMild)
                        is BirthDateValidation.Valid -> Text("已识别：${dateValidation.formattedDate}（约 ${dateValidation.ageText}）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = StatusRefreshed)
                        is BirthDateValidation.Invalid -> Text(dateValidation.reason, fontSize = 11.sp, color = StatusHeavy)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("选择卡通头像", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = glass.textPrimary)
                    val avatarRows = remember { BabyAvatar.entries.chunked(3) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        avatarRows.forEach { rowAvatars ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowAvatars.forEach { av ->
                                    val isSel = preview == null && avatarKey == av.key
                                    Surface(
                                        onClick = { if (!busy) { preview = null; avatarKey = av.key; photoError = null } },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.28f else 0.14f) else glass.chipSurface.copy(alpha = 0.45f),
                                        border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else glass.glassBorder),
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("取消", fontSize = 14.sp) }
                    Button(
                        onClick = {
                            val isoDate = if (dateValidation is BirthDateValidation.Valid) dateValidation.formattedDate else ""
                            val photo = preview
                            if (photo == null) {
                                onConfirm(name.trim(), gender, isoDate, avatarKey)
                            } else {
                                busy = true
                                scope.launch {
                                    val key = try {
                                        withContext(Dispatchers.IO) { AvatarPhotos.save(context, photo) }
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        busy = false
                                        photoError = "头像保存失败，请检查手机剩余空间"
                                        return@launch
                                    }
                                    onConfirm(name.trim(), gender, isoDate, key)
                                }
                            }
                        },
                        enabled = canSave && !busy,
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("保存档案", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
