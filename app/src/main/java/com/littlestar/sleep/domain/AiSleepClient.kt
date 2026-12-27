package com.littlestar.sleep.domain

import com.littlestar.sleep.data.AiModelConfig
import com.littlestar.sleep.data.BabyProfile
import com.littlestar.sleep.data.SleepRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class AiCallResult(
    val success: Boolean,
    val content: String
)

/**
 * 通用 OpenAI 兼容协议 AI 客户端（零第三方网络库依赖，直接支持 OpenAI / DeepSeek / Gemini 兼容 / 自定义中转）
 */
object AiSleepClient {

    private fun buildEndpointUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        return when {
            trimmed.endsWith("/chat/completions") -> trimmed
            else -> "$trimmed/chat/completions"
        }
    }

    suspend fun testConnection(config: AiModelConfig): AiCallResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext AiCallResult(false, "请先完整填写接口地址 (Base URL)、API Key 和模型名称。")
        }
        requestChatCompletion(
            config = config,
            systemPrompt = "你是一个连通性测试助手。",
            userPrompt = "请只回复：连接成功",
            maxTokens = 32
        )
    }

    suspend fun generateSleepReport(
        config: AiModelConfig,
        baby: BabyProfile,
        records: List<SleepRecord>,
        analysis: OptimalSleepAnalysis,
        rangeDays: Int
    ): AiCallResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext AiCallResult(false, "尚未配置 AI 模型。请前往「我的 → AI 模型配置」填入接口地址与 API Key。")
        }
        if (records.isEmpty()) {
            return@withContext AiCallResult(false, "当前宝宝还没有睡眠记录，先记录几天数据再来生成 AI 分析吧。")
        }

        val recentRecords = records.sortedByDescending { it.date }.take(rangeDays).reversed()
        val ageText = baby.formatAgeLabel()
        val benchmark = SleepBenchmark.forAgeMonths(baby.ageInMonths())

        val defaultSystem = """
你是一位经验丰富的儿童睡眠顾问与育儿专家。请根据家长记录的宝宝睡眠数据，用温暖、专业、条理清晰的中文输出一份可执行的睡眠分析报告。
输出结构建议：
1. 【核心亮点与总体评价】
2. 【最佳上床与入睡节奏建议】（结合入睡耗时与次日起床状态）
3. 【白天小睡与清醒窗口评估】
4. 【赖床/夜醒/周末偏移的关键诱因诊断】（结合睡前标签与备注）
5. 【未来 5 天具体改善行动清单】（给出 3 条简单好落地的建议）
最后用一句简短声明提醒：以上分析仅供参考，如有持续打鼾、呼吸暂停或严重睡眠障碍请咨询儿科医生。
        """.trimIndent()

        val systemPrompt = if (config.customPrompt.isNotBlank()) {
            "$defaultSystem\n\n用户补充偏好：${config.customPrompt}"
        } else {
            defaultSystem
        }

        val dataSummary = buildString {
            appendLine("宝宝档案：${baby.name}（${baby.gender}，年龄：$ageText，科学睡眠参考区间：${benchmark.minTotalMinutes / 60}~${benchmark.maxTotalMinutes / 60}小时/天，建议小睡：${benchmark.recommendedNapText}）")
            appendLine("分析周期：近 $rangeDays 天（共 ${recentRecords.size} 条有效记录）")
            analysis.recommendedBedtimeMinutes?.let {
                appendLine("本地算法推算最佳上床：${TimeUtils.formatOffsetMinutes(it)}，最佳入睡：${TimeUtils.formatOffsetMinutes(analysis.recommendedSleepTimeMinutes ?: it)}")
            }
            analysis.avgLatencyMinutes?.let { appendLine("平均入睡耗时：${it}分钟") }
            analysis.refreshedRatePercent?.let { appendLine("自然醒比例：${it}%") }
            analysis.weekdayWeekend.socialJetlagMinutes?.let {
                appendLine("周末相对工作日入睡偏移：${it}分钟")
            }
            appendLine()
            appendLine("每日明细（日期 | 上床 | 入睡 | 耗时 | 白天小睡 | 次日起床及状态 | 夜醒 | 睡前标签 | 备注）：")
            recentRecords.forEach { r ->
                val napsStr = if (r.naps.isEmpty()) "无小睡" else "${r.napsSerialized}(共${r.totalDaytimeNapMinutes}分)"
                val wakeStr = r.wakeUpTimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: "未填"
                val wakingStr = if (r.nightWakings.isEmpty()) "无" else "${r.nightWakings.size}次(${r.nightWakingsSerialized})"
                val tagsStr = r.bedtimeTags.ifBlank { "无" }
                val noteStr = r.note.ifBlank { "无" }
                appendLine(
                    "${r.date} | ${TimeUtils.formatOffsetMinutes(r.bedtimeMinutes)} | " +
                        "${TimeUtils.formatOffsetMinutes(r.sleepTimeMinutes)} | ${r.sleepLatencyMinutes}分 | " +
                        "$napsStr | $wakeStr(${r.wakeUpStatus.label}) | 夜醒:$wakingStr | 标签:$tagsStr | 备注:$noteStr"
                )
            }
        }

        requestChatCompletion(
            config = config,
            systemPrompt = systemPrompt,
            userPrompt = dataSummary,
            maxTokens = 1400
        )
    }

    private fun requestChatCompletion(
        config: AiModelConfig,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int
    ): AiCallResult {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(buildEndpointUrl(config.baseUrl))
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 60000
                doOutput = true
                doInput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer ${config.apiKey.trim()}")
            }

            val messages = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(JSONObject().put("role", "user").put("content", userPrompt))
            }
            val payload = JSONObject().apply {
                put("model", config.modelName.trim())
                put("messages", messages)
                put("temperature", 0.6)
                put("max_tokens", maxTokens)
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseBody = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }

            if (code !in 200..299) {
                val errDetail = try {
                    JSONObject(responseBody).optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() } ?: responseBody.take(260)
                } catch (_: Exception) {
                    responseBody.take(260)
                }
                return AiCallResult(false, "接口返回错误 (HTTP $code)：$errDetail")
            }

            val root = JSONObject(responseBody)
            val choices = root.optJSONArray("choices")
            val text = choices?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.trim()
            if (text.isNullOrBlank()) {
                AiCallResult(false, "模型返回内容为空，请检查模型名称是否正确。")
            } else {
                AiCallResult(true, text)
            }
        } catch (e: Exception) {
            AiCallResult(false, "网络请求失败：${e.localizedMessage ?: e.javaClass.simpleName}")
        } finally {
            conn?.disconnect()
        }
    }
}
