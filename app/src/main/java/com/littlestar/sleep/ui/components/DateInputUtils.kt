package com.littlestar.sleep.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import java.time.LocalDate
import java.time.Period

sealed class BirthDateValidation {
    data object Empty : BirthDateValidation()
    data class Incomplete(val remainingDigits: Int) : BirthDateValidation()
    data class Valid(val formattedDate: String, val ageText: String) : BirthDateValidation()
    data class Invalid(val reason: String) : BirthDateValidation()
}

/**
 * 出生日期纯数字输入与系统锁定横杠「-」工具：
 * 用户只需连续输入 8 位数字（如 20230601），系统自动锁定 YYYY-MM-DD 中的两个「-」分隔符。
 */
object BirthDateHelper {

    fun extractDigits(input: String): String = input.filter { it.isDigit() }.take(8)

    fun digitsToIsoOrEmpty(digits: String): String {
        val clean = extractDigits(digits)
        if (clean.length != 8) return ""
        return "${clean.substring(0, 4)}-${clean.substring(4, 6)}-${clean.substring(6, 8)}"
    }

    fun validate(digits: String, today: LocalDate = LocalDate.now()): BirthDateValidation {
        val clean = extractDigits(digits)
        if (clean.isEmpty()) return BirthDateValidation.Empty
        if (clean.length < 8) return BirthDateValidation.Incomplete(8 - clean.length)

        val year = clean.substring(0, 4).toIntOrNull() ?: return BirthDateValidation.Invalid("年份格式无效")
        val month = clean.substring(4, 6).toIntOrNull() ?: return BirthDateValidation.Invalid("月份格式无效")
        val day = clean.substring(6, 8).toIntOrNull() ?: return BirthDateValidation.Invalid("日期格式无效")

        if (year < 2005 || year > today.year) {
            return BirthDateValidation.Invalid("年份需在 2005~${today.year} 之间")
        }
        if (month !in 1..12) {
            return BirthDateValidation.Invalid("月份需在 01~12 之间")
        }

        val parsed = try {
            LocalDate.of(year, month, day)
        } catch (_: Exception) {
            return BirthDateValidation.Invalid("${year}年${month}月没有${day}日，请检查日期")
        }

        if (parsed.isAfter(today)) {
            return BirthDateValidation.Invalid("出生日期不能晚于今天")
        }

        val period = Period.between(parsed, today)
        val ageText = when {
            period.years == 0 && period.months == 0 -> "${period.days.coerceAtLeast(1)}天"
            period.years == 0 -> "${period.months}个月"
            period.months == 0 -> "${period.years}岁"
            else -> "${period.years}岁${period.months}个月"
        }

        val iso = String.format("%04d-%02d-%02d", year, month, day)
        return BirthDateValidation.Valid(formattedDate = iso, ageText = ageText)
    }

    fun mapOriginalToTransformed(originalOffset: Int): Int {
        val clamped = originalOffset.coerceIn(0, 8)
        return when {
            clamped <= 3 -> clamped
            clamped <= 5 -> clamped + 1
            else -> clamped + 2
        }
    }

    fun mapTransformedToOriginal(transformedOffset: Int, originalLength: Int): Int {
        val raw = when {
            transformedOffset <= 4 -> transformedOffset
            transformedOffset <= 7 -> transformedOffset - 1
            else -> transformedOffset - 2
        }
        return raw.coerceIn(0, originalLength.coerceIn(0, 8))
    }
}

/**
 * 系统锁定横杠「-」的日期 VisualTransformation：
 * 始终以固定 10 字符骨架 `YYYY-MM-DD` 渲染，横杠位置（索引 4 与 7）永久锁定不可删改。
 * 已输入的数字高亮加粗显示，未输入的位显示柔和占位符。
 */
class LockedDashDateVisualTransformation(
    private val digitColor: Color,
    private val dashColor: Color,
    private val placeholderColor: Color
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text.filter { it.isDigit() }.take(8)
        val template = "YYYYMMDD"

        val out = buildAnnotatedString {
            for (i in 0 until 8) {
                if (i == 4 || i == 6) {
                    withStyle(SpanStyle(color = dashColor, fontWeight = FontWeight.Bold)) {
                        append('-')
                    }
                }
                if (i < digits.length) {
                    withStyle(SpanStyle(color = digitColor, fontWeight = FontWeight.Bold)) {
                        append(digits[i])
                    }
                } else {
                    withStyle(SpanStyle(color = placeholderColor, fontWeight = FontWeight.Normal)) {
                        append(template[i])
                    }
                }
            }
        }

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return BirthDateHelper.mapOriginalToTransformed(offset)
            }

            override fun transformedToOriginal(offset: Int): Int {
                return BirthDateHelper.mapTransformedToOriginal(offset, digits.length)
            }
        }

        return TransformedText(out, offsetMapping)
    }
}
