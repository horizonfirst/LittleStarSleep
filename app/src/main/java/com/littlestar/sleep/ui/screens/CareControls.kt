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
internal fun Heading(label: String) {
    Text(label, color = LocalGlassColors.current.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 5.dp))
}

@Composable
internal fun Hint(label: String) {
    Text(label, color = LocalGlassColors.current.textSecondary, fontSize = 13.sp, lineHeight = 20.sp,
        modifier = Modifier.padding(vertical = 5.dp))
}

@Composable
internal fun Action(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Entry(title: String, detail: String, drawable: Int, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click).padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Sticker(drawable, 29.dp)
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LocalGlassColors.current.textPrimary)
            if (detail.isNotBlank()) Text(detail, fontSize = 12.sp, color = LocalGlassColors.current.textSecondary)
        }
        Text("›", fontSize = 22.sp, color = LocalGlassColors.current.textSecondary)
    }
}

@Composable
internal fun Confirm(title: String, detail: String, cancel: () -> Unit, accept: () -> Unit) {
    AlertDialog(onDismissRequest = cancel, title = { Text(title) }, text = { Text(detail) },
        confirmButton = { TextButton(accept) { Text("确认") } },
        dismissButton = { TextButton(cancel) { Text("取消") } })
}

@Composable
internal fun CarePage(title: String, back: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    androidx.activity.compose.BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 6.dp, 16.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = back) { Text("‹  返回") }
            Heading(title)
        }
        body()
    }
}

internal fun duration(minutes: Int?) = minutes?.let { TimeUtils.formatDuration(it) } ?: "未记录"
internal fun clock(minutes: Int?) = minutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: "未记录"

@Composable
internal fun ChoicePair(a: String, b: String, second: Boolean, select: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSelectTile(title = a, selected = !second, onClick = { select(false) }, modifier = Modifier.weight(1f))
        GlassSelectTile(title = b, selected = second, onClick = { select(true) }, modifier = Modifier.weight(1f))
    }
}
