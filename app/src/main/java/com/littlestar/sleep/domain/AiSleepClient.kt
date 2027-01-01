package com.littlestar.sleep.domain

import com.littlestar.sleep.data.AiModelProfile
import com.littlestar.sleep.data.AiProtocolType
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
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

data class AiCallResult(
    val success: Boolean,
    val content: String,
    val latencyMs: Long = 0L
)

data class AiModelsResult(
    val success: Boolean,
    val models: List<String>,
    val message: String
)

/**
 * 双协议 AI 客户端（OpenAI 兼容 + Gemini 原生），零第三方网络依赖：
 * - 安全 URL 路径拼接与实时预览
 * - 支持一键拉取当前 Key 可用模型列表
 * - 精准记录响应延迟（ms），放宽思考型/推理型模型输出 token 上限
 */
object AiSleepClient {

    fun buildChatEndpointUrl(
        baseUrl: String,
        protocol: AiProtocolType,
        modelName: String
    ): String {
        val clean = baseUrl.trim().trimEnd('/')
        if (clean.isEmpty()) return ""
        val cleanModel = modelName.trim().removePrefix("models/")

        return when (protocol) {
            AiProtocolType.OPENAI_COMPAT -> {
                when {
                    clean.endsWith("/chat/completions") -> clean
                    clean.endsWith("/v1") ||
                        clean.endsWith("/openai") ||
                        clean.endsWith("/compatible-mode/v1") ||
                        clean.endsWith("/v1beta/openai") ||
                        clean.matches(Regex(".*/v\\d+$")) -> "$clean/chat/completions"
                    else -> "$clean/v1/chat/completions"
                }
            }
            AiProtocolType.GEMINI_NATIVE -> {
                val baseNoOpenAi = clean
                    .removeSuffix("/chat/completions")
                    .removeSuffix("/openai")
                    .trimEnd('/')
                val versioned = when {
                    baseNoOpenAi.endsWith("/v1beta") || baseNoOpenAi.endsWith("/v1") -> baseNoOpenAi
                    else -> "$baseNoOpenAi/v1beta"
                }
                "$versioned/models/${cleanModel.ifBlank { "{model}" }}:generateContent"
            }
        }
    }

    fun buildModelsEndpointUrl(baseUrl: String, protocol: AiProtocolType): String {
        val clean = baseUrl.trim().trimEnd('/')
        if (clean.isEmpty()) return ""

        return when (protocol) {
            AiProtocolType.OPENAI_COMPAT -> {
                val base = clean.removeSuffix("/chat/completions").trimEnd('/')
                when {
                    base.endsWith("/models") -> base
                    base.endsWith("/v1") ||
                        base.endsWith("/openai") ||
                        base.endsWith("/compatible-mode/v1") ||
                        base.endsWith("/v1beta/openai") ||
                        base.matches(Regex(".*/v\\d+$")) -> "$base/models"
                    else -> "$base/v1/models"
                }
            }
            AiProtocolType.GEMINI_NATIVE -> {
                val baseNoOpenAi = clean
                    .removeSuffix("/chat/completions")
                    .removeSuffix("/openai")
                    .trimEnd('/')
                val versioned = when {
                    baseNoOpenAi.endsWith("/v1beta") || baseNoOpenAi.endsWith("/v1") -> baseNoOpenAi
                    else -> "$baseNoOpenAi/v1beta"
                }
                "$versioned/models"
            }
        }
    }

    suspend fun fetchAvailableModels(profile: AiModelProfile): AiModelsResult = withContext(Dispatchers.IO) {
        if (profile.baseUrl.isBlank() || profile.apiKey.isBlank()) {
            return@withContext AiModelsResult(false, emptyList(), "请先填写接口地址 (Base URL) 和 API Key，再拉取可用模型。")
        }

        var conn: HttpURLConnection? = null
        return@withContext try {
            val baseEndpoint = buildModelsEndpointUrl(profile.baseUrl, profile.protocol)
            val fullUrl = if (profile.protocol == AiProtocolType.GEMINI_NATIVE) {
                val sep = if (baseEndpoint.contains("?")) "&" else "?"
                "$baseEndpoint${sep}key=${URLEncoder.encode(profile.apiKey.trim(), "UTF-8")}"
            } else {
                baseEndpoint
            }

            conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("Accept", "application/json")
                if (profile.protocol == AiProtocolType.OPENAI_COMPAT) {
                    setRequestProperty("Authorization", "Bearer ${profile.apiKey.trim()}")
                }
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } } ?: ""

            if (code !in 200..299) {
                return@withContext AiModelsResult(false, emptyList(), diagnoseHttpError(code, body))
            }

            val root = JSONObject(body)
            val list = mutableListOf<String>()

            if (profile.protocol == AiProtocolType.GEMINI_NATIVE) {
                val arr = root.optJSONArray("models")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val methods = obj.optJSONArray("supportedGenerationMethods")
                        var supportsGenerate = methods == null
                        if (methods != null) {
                            for (m in 0 until methods.length()) {
                                if (methods.optString(m) == "generateContent") {
                                    supportsGenerate = true
                                    break
                                }
                            }
                        }
                        if (supportsGenerate) {
                            val id = obj.optString("name").removePrefix("models/").trim()
                            if (id.isNotEmpty()) list.add(id)
                        }
                    }
                }
            } else {
                val arr = root.optJSONArray("data") ?: root.optJSONArray("models")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.opt(i)
                        val id = when (item) {
                            is JSONObject -> item.optString("id").ifBlank { item.optString("name") }
                            is String -> item
                            else -> ""
                        }.removePrefix("models/").trim()
                        if (id.isNotEmpty()) list.add(id)
                    }
                }
            }

            val sorted = list.distinct().sorted()
            if (sorted.isEmpty()) {
                AiModelsResult(false, emptyList(), "接口连通但未返回可选模型列表，您仍可直接在下方手动输入模型名称。")
            } else {
                AiModelsResult(true, sorted, "已拉取 ${sorted.size} 个可用模型")
            }
        } catch (e: Exception) {
            AiModelsResult(false, emptyList(), diagnoseNetworkException(e))
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun testConnection(profile: AiModelProfile): AiCallResult = withContext(Dispatchers.IO) {
        if (!profile.isConfigured) {
            return@withContext AiCallResult(false, "请先完整填写接口地址 (Base URL)、API Key 和模型名称。")
        }
        val started = System.currentTimeMillis()
        val res = requestCompletion(
            profile = profile,
            systemPrompt = "你是一个简洁的连通性测试助手。",
            userPrompt = "请只回复四个字：连接成功",
            maxOutputTokens = 256
        )
        val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        res.copy(latencyMs = elapsed)
    }

    data class Preview(
        val babyId: Long, val profile: AiModelProfile, val days: Int, val question: String,
        val system: String, val details: String
    )

    fun preview(profile: AiModelProfile, baby: BabyProfile, recentRecords: List<SleepRecord>,
                rangeDays: Int, question: String, includeTags: Boolean = false, includeNotes: Boolean = false): Preview {
        val analysis = SleepAnalyzer.analyze(recentRecords, baby.ageInMonths())
        val ageText = baby.formatAgeLabel()
        val benchmark = SleepBenchmark.forAgeMonths(baby.ageInMonths())

        val defaultSystem = """
            请用简明中文帮家长回顾记录，优先回答家长的问题。只描述观察结果和可以尝试的作息调整，数据不足时说明局限。不要诊断疾病或建议用药。
请包含以下 5 个部分：
### 1. 核心亮点与总体评价
### 2. 最佳上床与入睡节奏建议
### 3. 白天小睡与清醒窗口评估
            ### 4. 夜醒与晨起规律
            ### 5. 未来 7 天可以尝试的三个行动，每行以「行动：」开头，一行一个
末尾附一句提醒：以上分析仅供参考，如存在持续打鼾、呼吸暂停或严重睡眠异常请咨询儿科医生。
        """.trimIndent()

        val systemPrompt = if (profile.customPrompt.isNotBlank()) {
            "$defaultSystem\n\n用户补充偏好：${profile.customPrompt}"
        } else {
            defaultSystem
        }

        val dataSummary = buildString {
            appendLine("宝宝档案：匿名宝宝（${baby.gender}，年龄：$ageText，AASM参考总睡：${benchmark.minTotalMinutes / 60}~${benchmark.maxTotalMinutes / 60}小时/天，建议小睡：${benchmark.recommendedNapText}）")
            appendLine("分析周期：近 $rangeDays 天（共 ${recentRecords.size} 条记录，其中 ${recentRecords.count { it.excludeFromAnalysis }} 天标记为特殊日）")
            analysis.recommendedBedtimeMinutes?.let {
                appendLine("本地推算最佳上床：${TimeUtils.formatOffsetMinutes(it)}，最佳入睡：${TimeUtils.formatOffsetMinutes(analysis.recommendedSleepTimeMinutes ?: it)}")
            }
            analysis.avgLatencyMinutes?.let { appendLine("平均熄灯后入睡耗时：${it}分钟") }
            analysis.refreshedRatePercent?.let { appendLine("自然醒比例：${it}%") }
            analysis.weekdayWeekend.socialJetlagMinutes?.let {
                appendLine("周末相对工作日入睡偏移：${it}分钟")
            }
            appendLine()
            appendLine("哄睡耗时从熄灯算到入睡。上床后读绘本等活动不计入哄睡，未记录熄灯时不推算耗时。")
            appendLine("每日明细（日期 | 上床 | 熄灯 | 入睡 | 哄睡耗时 | 白天小睡 | 次日起床及状态 | 夜醒 | 睡前标签 | 特殊日 | 备注）：")
            recentRecords.forEach { r ->
                val napsStr = if (r.naps.isEmpty()) "无小睡" else "${r.napsSerialized}(共${r.totalDaytimeNapMinutes}分)"
                val wakeStr = r.wakeUpTimeMinutes?.let { TimeUtils.formatOffsetMinutes(it) } ?: "未填"
                val wakingStr = if (r.nightWakings.isEmpty()) "无" else "${r.nightWakings.size}次(${r.nightWakingsSerialized})"
                val tagsStr = if (includeTags) r.bedtimeTags.ifBlank { "无" } else "未共享"
                val specialStr = if (r.excludeFromAnalysis) "是" else "否"
                val noteStr = if (includeNotes) r.note.ifBlank { "无" } else "未共享"
                appendLine(
                    "${r.date} | ${TimeUtils.formatOffsetMinutes(r.bedtimeMinutes)} | " +
                        "${r.lightsOutMinutes?.let(TimeUtils::formatOffsetMinutes) ?: "未记录"} | " +
                        "${TimeUtils.formatOffsetMinutes(r.sleepTimeMinutes)} | ${r.sleepLatencyMinutes?.let { "${it}分" } ?: "未知"} | " +
                        "$napsStr | $wakeStr(${r.wakeUpStatus.label}) | 夜醒:$wakingStr | 标签:$tagsStr | 特殊日:$specialStr | 备注:$noteStr"
                )
            }
        }
        val details = dataSummary + "\n夜醒格式为时间、原因和已知清醒分钟数（未填时长不扣减）。\n家长的问题：$question"
        return Preview(baby.id, profile, rangeDays, question, systemPrompt, details)
    }

    suspend fun generateSleepReport(preview: Preview): AiCallResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val res = requestCompletion(
            profile = preview.profile,
            systemPrompt = preview.system,
            userPrompt = preview.details,
            maxOutputTokens = 4096
        )
        res.copy(latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L))
    }

    private fun requestCompletion(
        profile: AiModelProfile,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int
    ): AiCallResult {
        return when (profile.protocol) {
            AiProtocolType.OPENAI_COMPAT -> requestOpenAiCompat(profile, systemPrompt, userPrompt, maxOutputTokens)
            AiProtocolType.GEMINI_NATIVE -> requestGeminiNative(profile, systemPrompt, userPrompt, maxOutputTokens)
        }
    }

    private fun requestOpenAiCompat(
        profile: AiModelProfile,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int
    ): AiCallResult {
        var conn: HttpURLConnection? = null
        return try {
            val endpoint = buildChatEndpointUrl(profile.baseUrl, AiProtocolType.OPENAI_COMPAT, profile.modelName)
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 90000
                doOutput = true
                doInput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Authorization", "Bearer ${profile.apiKey.trim()}")
            }

            val messages = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(JSONObject().put("role", "user").put("content", userPrompt))
            }
            val payload = JSONObject().apply {
                put("model", profile.modelName.trim())
                put("messages", messages)
                put("temperature", 0.6)
                put("max_tokens", maxOutputTokens)
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } } ?: ""

            if (code !in 200..299) {
                return AiCallResult(false, diagnoseHttpError(code, body))
            }

            val root = JSONObject(body)
            val firstChoice = root.optJSONArray("choices")?.optJSONObject(0)
            val finishReason = firstChoice?.optString("finish_reason").orEmpty()
            val message = firstChoice?.optJSONObject("message")
            val contentText = extractOpenAiText(message)
            val reasoningText = message?.optString("reasoning_content").orEmpty().trim()

            when {
                contentText.isNotBlank() -> AiCallResult(true, contentText)
                reasoningText.isNotBlank() && finishReason == "length" ->
                    AiCallResult(false, "思考模型在推理阶段耗尽输出额度（finish_reason=length），建议更换常规 chat / flash 系列模型。")
                reasoningText.isNotBlank() -> AiCallResult(true, reasoningText)
                else -> AiCallResult(false, "接口返回 HTTP $code 但正文为空（finish_reason=$finishReason），请确认协议类型和模型名称是否匹配。")
            }
        } catch (e: Exception) {
            AiCallResult(false, diagnoseNetworkException(e))
        } finally {
            conn?.disconnect()
        }
    }

    private fun requestGeminiNative(
        profile: AiModelProfile,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int
    ): AiCallResult {
        var conn: HttpURLConnection? = null
        return try {
            val endpoint = buildChatEndpointUrl(profile.baseUrl, AiProtocolType.GEMINI_NATIVE, profile.modelName)
            val sep = if (endpoint.contains("?")) "&" else "?"
            val urlWithKey = "$endpoint${sep}key=${URLEncoder.encode(profile.apiKey.trim(), "UTF-8")}"

            conn = (URL(urlWithKey).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 90000
                doOutput = true
                doInput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            val payload = JSONObject().apply {
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    )
                )
                put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.6)
                        .put("maxOutputTokens", maxOutputTokens)
                )
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } } ?: ""

            if (code !in 200..299) {
                return AiCallResult(false, diagnoseHttpError(code, body))
            }

            val root = JSONObject(body)
            val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
            val finishReason = candidate?.optString("finishReason").orEmpty()
            val parts = candidate?.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val p = parts.optJSONObject(i) ?: continue
                    if (p.optBoolean("thought", false)) continue
                    val t = p.optString("text")
                    if (t.isNotBlank()) sb.append(t)
                }
            }
            val finalContent = sb.toString().trim()
            when {
                finalContent.isNotBlank() -> AiCallResult(true, finalContent)
                finishReason == "MAX_TOKENS" ->
                    AiCallResult(false, "模型思考消耗了全部输出额度（MAX_TOKENS），建议切换为 flash 系列模型。")
                else -> AiCallResult(false, "Gemini 返回内容为空（finishReason=$finishReason），请点击「拉取可用模型」核对当前 Key 支持的模型名。")
            }
        } catch (e: Exception) {
            AiCallResult(false, diagnoseNetworkException(e))
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractOpenAiText(message: JSONObject?): String {
        if (message == null) return ""
        val raw = message.opt("content")
        return when (raw) {
            is String -> raw.trim()
            is JSONArray -> buildString {
                for (i in 0 until raw.length()) {
                    val part = raw.optJSONObject(i)
                    val t = part?.optString("text").orEmpty()
                    if (t.isNotBlank()) append(t)
                }
            }.trim()
            else -> ""
        }
    }

    private fun diagnoseHttpError(code: Int, body: String): String {
        val rawMsg = try {
            val obj = JSONObject(body)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: body.take(220)
        } catch (_: Exception) {
            body.take(220)
        }

        val hint = when (code) {
            401 -> "API Key 无效或已过期（HTTP 401），请核对 Key 是否有多余空格。"
            403 -> "无权访问该模型或地区受限（HTTP 403）。"
            404 -> "接口地址或模型名称不存在（HTTP 404），请核对下方完整请求路径，或先点「拉取可用模型」。"
            429 -> "请求过于频繁或账号额度已用尽（HTTP 429），可在列表切换备用模型重试。"
            in 500..599 -> "模型服务端暂时异常（HTTP $code），请稍后重试。"
            else -> "请求失败（HTTP $code）。"
        }
        return if (rawMsg.isNotBlank()) "$hint\n详情：$rawMsg" else hint
    }

    private fun diagnoseNetworkException(e: Exception): String {
        return when (e) {
            is SocketTimeoutException -> "连接超时：请检查手机网络；如使用 OpenAI / Gemini 官方接口，国内环境需开启代理或切换 DeepSeek / 自定义中转。"
            is UnknownHostException -> "无法解析域名：请检查接口地址 (Base URL) 是否拼写正确，以及当前网络是否通畅。"
            else -> "网络请求异常：${e.localizedMessage ?: e.javaClass.simpleName}"
        }
    }
}
