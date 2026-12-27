package com.littlestar.sleep.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ai_reports")
data class AiReportRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val babyId: Long,
    val rangeDays: Int, // 7 或 30
    val modelName: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)
