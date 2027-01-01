package com.littlestar.sleep.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.R
import com.littlestar.sleep.data.*
import com.littlestar.sleep.domain.*
import com.littlestar.sleep.ui.SleepViewModel
import com.littlestar.sleep.ui.components.*
import com.littlestar.sleep.ui.theme.LocalGlassColors
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
internal fun FamilyScreen(baby: BabyProfile, family: FamilySync, switchBaby: (Long) -> Unit) {
    val context = LocalContext.current
    val revision by family.revision.collectAsState()
    val status by family.status.collectAsState()
    val running by family.running.collectAsState()
    val busy by family.busy.collectAsState()
    val pendingInvite by family.invitation.collectAsState()
    val invitation = pendingInvite?.takeIf { it.first == baby.id }?.second.orEmpty()
    val addresses by family.addresses.collectAsState()
    val members = remember(revision, baby) { family.members(baby) }
    val peer = remember(revision, baby) { family.peer(baby) }
    val guest = peer.has("token")
    var host by remember(baby, addresses) { mutableStateOf(peer.optString("host", addresses.firstOrNull().orEmpty())) }
    var name by remember(baby.id) { mutableStateOf("") }
    var code by remember(baby.id) { mutableStateOf("") }
    var writable by remember(baby.id) { mutableStateOf(false) }
    var member by remember(baby.id) { mutableStateOf<String?>(null) }
    var page by remember(baby.id) { mutableStateOf("") }
    androidx.activity.compose.BackHandler(page.isNotEmpty()) { page = "" }
    GlassCard {
        Heading("${baby.name} · " + if (guest) "家庭成员" else "家庭管理")
        Hint("同步宝宝昵称、睡眠记录、备注和作息标签。头像、AI 密钥和报告不会共享。")
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary)
    }
    if (guest) {
        GlassCard {
            Heading(if (peer.optBoolean("write")) "可记录" else "仅查看")
            val time = peer.optLong("last")
            if (time > 0) Hint("上次同步  " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(time)))
            OutlinedTextField(host, { host = it.trim() }, label = { Text("家长手机 IP 或私网域名") }, singleLine = true)
            Hint("同一 Wi-Fi 使用家长的局域网地址。异地请先让两台手机加入同一家庭 VPN，填入家长的 VPN 地址。双方保持小星眠在前台。")
            Action("立即同步", !busy && host.isNotBlank()) { family.sync(baby, host) }
            val clashes = peer.optJSONObject("conflicts")
            clashes?.keys()?.forEach { date ->
                Text("$date · 两端记录不一致")
                Row {
                    TextButton({ family.sync(baby, host, date to false) }, enabled = !busy) { Text("采用家长端") }
                    if (peer.optBoolean("write")) TextButton({ family.sync(baby, host, date to true) }, enabled = !busy) { Text("保留本机") }
                }
            }
            TextButton({ page = "leave" }) { Text("断开共享") }
        }
        if (page == "leave") Confirm("断开共享？", "本机已有记录将保留，今后不会再自动同步。", { page = "" }) {
            family.clear(baby)
            page = ""
        }
        return
    }
    if (page == "join") {
        GlassCard {
            Heading("加入家庭")
            Hint("仅粘贴家人私下发给你的邀请。首次连接会建立独立档案，不覆盖手机上的宝宝。")
            OutlinedTextField(code, { code = it.take(8192) }, label = { Text("粘贴 LSS3 邀请") }, maxLines = 4)
            Action("连接并接收记录", code.isNotBlank() && !busy) { family.join(code, switchBaby) }
            TextButton({ page = "" }) { Text("返回成员列表") }
        }
        return
    }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("允许家人连接", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Switch(running, { if (it) family.start() else family.stop() })
        }
        Hint("家长手机开启后，获邀设备可在前台同步。离开应用时暂停监听，回到前台恢复。")
        if (running) Hint("本机地址  " + addresses.joinToString("  "))
    }
    if (page == "invite") {
        GlassCard {
            Heading("邀请家人")
            OutlinedTextField(name, { name = it.take(24) }, label = { Text("家人称呼") }, singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(writable, { writable = it })
                Text(if (writable) "可添加、修改和删除睡眠记录" else "仅查看")
            }
            Hint("家庭 Wi-Fi 选局域网地址。异地同步先连接家庭 VPN，选择 VPN 地址。")
            addresses.forEach { address ->
                TextButton({ host = address }) { Text((if (address == host) "✓  " else "") + address) }
            }
            OutlinedTextField(host, { host = it.trim() }, label = { Text("连接地址") }, singleLine = true)
            Action("生成一次性邀请", running && host.isNotBlank() && name.isNotBlank()) {
                family.invite(baby, name, writable, host)
            }
            if (invitation.isNotBlank()) {
                Hint("仅限一台设备，10 分钟有效。请私下发送，重新生成会使上一个邀请失效。")
                Action("发送邀请") {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, invitation)
                    }
                    context.startActivity(android.content.Intent.createChooser(send, "邀请家人"))
                }
            }
            TextButton({ page = "" }) { Text("返回成员列表") }
        }
    } else {
        GlassCard {
            Heading("成员权限")
            Text("我  ·  管理员")
            members.keys().forEach { key ->
                val item = members.getJSONObject(key)
                Entry(item.getString("name"), if (item.getBoolean("write")) "可记录" else "仅查看", R.drawable.q_bear) { member = key }
            }
            Action("邀请家人") { family.start(); page = "invite" }
            TextButton({ page = "join" }) { Text("已有邀请，加入家庭") }
        }
    }
    member?.let { key ->
        members.optJSONObject(key)?.let { item ->
            AlertDialog(onDismissRequest = { member = null }, title = { Text(item.getString("name") + " · 权限") },
                text = {
                    Column {
                        Hint("移除成员将阻止后续同步。对方已收到的记录仍保留在其设备上。")
                        listOf(false, true).forEach { write ->
                            TextButton({ family.setPermission(baby, key, write); member = null }) {
                                Text(if (write) "可记录" else "仅查看")
                            }
                        }
                    }
                }, confirmButton = { TextButton({ family.setPermission(baby, key, null); member = null }) { Text("移除成员") } },
                dismissButton = { TextButton({ member = null }) { Text("取消") } })
        }
    }
}
