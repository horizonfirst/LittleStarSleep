package com.littlestar.sleep.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.littlestar.sleep.domain.TimeUtils
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

enum class BabyAvatar(val key: String, val label: String) {
    BEAR("bear", "小暖熊"),
    RABBIT("rabbit", "棉花兔"),
    CAT("cat", "奶糖猫"),
    DUCK("duck", "小黄鸭"),
    DINO("dino", "青苹果龙"),
    STAR("star", "小星星");

    companion object {
        fun fromKey(key: String): BabyAvatar = entries.firstOrNull { it.key == key } ?: BEAR
    }
}

@Entity(tableName = "baby_profiles")
data class BabyProfile(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val gender: String = "宝宝", // 男宝 / 女宝 / 宝宝
    val birthDate: String = "", // yyyy-MM-dd，可选，用于自动匹配 AASM 年龄段睡眠基准
    val avatarKey: String = BabyAvatar.BEAR.key,
    val createdAt: Long = System.currentTimeMillis()
) {
    val avatar: BabyAvatar
        get() = BabyAvatar.fromKey(avatarKey)

    fun ageInMonths(today: LocalDate = LocalDate.now()): Int? {
        if (birthDate.isBlank()) return null
        return try {
            val birth = TimeUtils.parseDate(birthDate)
            if (birth.isAfter(today)) return null
            ChronoUnit.MONTHS.between(birth, today).toInt().coerceAtLeast(0)
        } catch (_: Exception) {
            null
        }
    }

    fun formatAgeLabel(today: LocalDate = LocalDate.now()): String {
        if (birthDate.isBlank()) return "未设生日"
        return try {
            val birth = TimeUtils.parseDate(birthDate)
            if (birth.isAfter(today)) return "未设生日"
            val period = Period.between(birth, today)
            when {
                period.years == 0 && period.months == 0 -> "${period.days.coerceAtLeast(1)}天"
                period.years == 0 -> "${period.months}个月"
                period.months == 0 -> "${period.years}岁"
                else -> "${period.years}岁${period.months}个月"
            }
        } catch (_: Exception) {
            "未设生日"
        }
    }
}
