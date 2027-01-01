package com.littlestar.sleep.domain

import android.content.Context
import com.littlestar.sleep.data.BabyProfile
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class SleepPlan(val start: LocalDate, val actions: List<String>, val done: Set<String> = emptySet()) {
    fun encode(): String = JSONObject().put("start", start.toString()).put("steps", JSONArray(actions))
        .put("done", JSONArray(done.toList())).toString()

    fun toggle(day: Int, index: Int): SleepPlan {
        require(day in 0..6 && index in actions.indices)
        val key = "$day-$index"
        return copy(done = if (key in done) done - key else done + key)
    }

    companion object {
        fun decode(raw: String?): SleepPlan? = runCatching {
            val obj = JSONObject(requireNotNull(raw))
            val steps = obj.getJSONArray("steps")
            val checks = obj.getJSONArray("done")
            require(steps.length() in 1..3 && checks.length() <= 21)
            SleepPlan(LocalDate.parse(obj.getString("start")),
                (0 until steps.length()).map { steps.getString(it).take(160) },
                (0 until checks.length()).map { checks.getString(it) }.toSet())
        }.getOrNull()

        fun suggested(report: String): List<String> = report.lines().mapNotNull { line ->
            Regex("行动[：:](.+)").find(line)?.groupValues?.get(1)?.trim(' ', '*')?.take(160)
        }.filter { it.isNotBlank() }.take(3).ifEmpty { listOf("睡前一起读一本绘本", "记录上床、熄灯和入睡时间", "晨起后记录夜醒情况") }

        private fun key(baby: BabyProfile) = "plan_${baby.id}_${baby.createdAt}"
        fun read(context: Context, baby: BabyProfile) = decode(context.getSharedPreferences("sleep_plans", 0).getString(key(baby), null))
        fun save(context: Context, baby: BabyProfile, value: SleepPlan?) {
            context.getSharedPreferences("sleep_plans", 0).edit().putString(key(baby), value?.encode()).apply()
        }
    }
}
