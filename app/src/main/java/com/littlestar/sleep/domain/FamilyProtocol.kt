package com.littlestar.sleep.domain

import com.littlestar.sleep.data.SleepRecord
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

internal object FamilyProtocol {
    private val random = SecureRandom()
    fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    fun token(): String = encode(ByteArray(32).also(random::nextBytes))
    fun digest(value: String): String = encode(MessageDigest.getInstance("SHA-256").digest(value.toByteArray()))
    fun revision(record: SleepRecord?): String = record?.let { digest(it.copy(babyId = 0).toString()) } ?: "-"

    fun write(stream: OutputStream, message: JSONObject) {
        val bytes = message.toString().toByteArray()
        require(bytes.size in 1..8_388_608)
        DataOutputStream(stream).apply { writeInt(bytes.size); write(bytes); flush() }
    }

    fun read(stream: InputStream): JSONObject {
        val input = DataInputStream(stream)
        val size = input.readInt()
        require(size in 1..8_388_608)
        return JSONObject(String(ByteArray(size).also { input.readFully(it) }, Charsets.UTF_8))
    }

    // An absent date is not a deletion unless the member previously saw that date.
    fun changes(local: Map<String, SleepRecord>, base: JSONObject): JSONArray {
        val result = JSONArray()
        (local.keys + base.keys().asSequence().toSet()).forEach { date ->
            val expected = base.optString(date, "-")
            val row = local[date]
            if (revision(row) != expected) {
                result.put(JSONObject().put("date", date).put("base", expected)
                    .put("record", row?.let(FullBackupCodec::encodeRecord) ?: JSONObject.NULL))
            }
        }
        return result
    }

    suspend fun merge(
        writable: Boolean,
        babyId: Long,
        changes: JSONArray,
        lookup: suspend (String) -> SleepRecord?,
        replace: suspend (String, SleepRecord?, SleepRecord?) -> Boolean
    ): Set<String> {
        val conflicts = mutableSetOf<String>()
        for (i in 0 until changes.length()) {
            val change = changes.getJSONObject(i)
            val date = java.time.LocalDate.parse(change.getString("date")).toString()
            val previous = lookup(date)
            val next = if (change.isNull("record")) null else
                FullBackupCodec.decodeRecord(change.getJSONObject("record")).copy(babyId = babyId)
            require(next == null || next.date == date)
            if (previous == next) continue
            if (!writable || revision(previous) != change.getString("base") || !replace(date, previous, next)) {
                conflicts.add(date)
            }
        }
        return conflicts
    }
}
