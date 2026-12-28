package com.littlestar.sleep.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.littlestar.sleep.ui.theme.LocalGlassColors

/**
 * 轻量原生 Markdown 排版视图：
 * 优雅解析 AI 输出的 ### 标题、**加粗**、无序/有序列表与分割线，告别杂乱纯文本
 */
@Composable
fun MarkdownReportView(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val lines = markdown.replace("\r\n", "\n").lines()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        lines.forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.isEmpty() -> Spacer(Modifier.height(3.dp))
                line == "---" || line == "***" || line == "___" -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = glass.glassBorder
                    )
                }
                line.startsWith("### ") -> {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = parseInlineBold(line.removePrefix("### ").trim(), primaryColor),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryColor,
                        lineHeight = 22.sp
                    )
                }
                line.startsWith("## ") -> {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = parseInlineBold(line.removePrefix("## ").trim(), primaryColor),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryColor,
                        lineHeight = 23.sp
                    )
                }
                line.startsWith("# ") -> {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = parseInlineBold(line.removePrefix("# ").trim(), primaryColor),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = glass.textPrimary,
                        lineHeight = 24.sp
                    )
                }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ") -> {
                    val body = line.drop(2).trim()
                    Row(modifier = Modifier.fillMaxWidth().padding(start = 4.dp)) {
                        Text(
                            text = "•",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryColor
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = parseInlineBold(body, glass.textPrimary),
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineBold(line, glass.textPrimary),
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = glass.textPrimary
                    )
                }
            }
        }
    }
}

private fun parseInlineBold(text: String, boldColor: Color): AnnotatedString {
    val clean = text.replace("`", "")
    return buildAnnotatedString {
        var idx = 0
        while (idx < clean.length) {
            val start = clean.indexOf("**", idx)
            if (start == -1) {
                append(clean.substring(idx))
                break
            }
            if (start > idx) {
                append(clean.substring(idx, start))
            }
            val end = clean.indexOf("**", start + 2)
            if (end == -1) {
                append(clean.substring(start + 2))
                break
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor)) {
                append(clean.substring(start + 2, end))
            }
            idx = end + 2
        }
    }
}
