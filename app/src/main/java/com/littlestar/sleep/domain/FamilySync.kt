package com.littlestar.sleep.domain

import android.content.Context
import com.littlestar.sleep.data.*
import com.littlestar.sleep.widget.SleepWidgetProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.net.ServerSocket
import java.util.Base64
import javax.net.ssl.SSLSocket

class FamilySync(private val context: Context, private val scope: CoroutineScope) {
    private val dao = SleepDatabase.getInstance(context).sleepDao()
    private val prefs = context.getSharedPreferences("family_links", Context.MODE_PRIVATE)
    private val lock = Mutex()
    private val clientLock = Mutex()
    @Volatile private var listener: ServerSocket? = null
    private var serving: Job? = null
    private var cert = ""
    val status = MutableStateFlow("")
    val running = MutableStateFlow(false)
    val revision = MutableStateFlow(0)
    val busy = MutableStateFlow(false)
    val invitation = MutableStateFlow<Pair<Long, String>?>(null)
    val addresses = MutableStateFlow(emptyList<String>())
    private var resumeHost = false
    @Volatile private var pendingKey = ""
    @Volatile private var pendingUntil = 0L
    private fun id(baby: BabyProfile) = "${baby.id}_${baby.createdAt}"
    private fun read(key: String) = JSONObject(prefs.getString(key, "{}") ?: "{}")
    private fun store(key: String, value: JSONObject) {
        prefs.edit().putString(key, value.toString()).apply()
        revision.value++
    }

    fun members(baby: BabyProfile) = read("members_" + id(baby))
    fun peer(baby: BabyProfile) = read("peer_" + id(baby))
    fun isGuest(baby: BabyProfile) = peer(baby).has("token")
    fun readOnly(baby: BabyProfile) = isGuest(baby) && !peer(baby).optBoolean("write")

    fun setPermission(baby: BabyProfile, key: String, write: Boolean?) {
        scope.launch(Dispatchers.IO) {
            lock.withLock {
                val list = members(baby)
                if (write == null) list.remove(key) else list.optJSONObject(key)?.put("write", write)
                store("members_" + id(baby), list)
            }
        }
    }

    fun clear(baby: BabyProfile) {
        prefs.edit().remove("members_" + id(baby)).remove("peer_" + id(baby)).apply()
        revision.value++
        stop()
    }

    fun foreground() {
        if (resumeHost) start()
    }

    fun background() {
        resumeHost = running.value || serving?.isActive == true
        serving?.cancel()
        listener?.close()
        running.value = false
    }

    fun start() {
        if (serving?.isActive == true) return
        val previous = serving
        serving = scope.launch(Dispatchers.IO) {
            previous?.join()
            try {
                val (server, certificate) = FamilyTransport.listen()
                server.use {
                    ensureActive()
                    listener = server
                    cert = certificate
                    addresses.value = FamilyTransport.addresses()
                    running.value = true
                    status.value = "已开启家庭共享，保持应用在前台"
                    while (isActive) {
                        val socket = server.accept() as SSLSocket
                        socket.use {
                            try {
                                socket.soTimeout = 8000
                                socket.startHandshake()
                                val request = FamilyProtocol.read(socket.inputStream)
                                val result = lock.withLock { respond(request) }
                                FamilyProtocol.write(socket.outputStream, result)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                runCatching { FamilyProtocol.write(socket.outputStream, JSONObject().put("error", true)) }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                if (isActive) status.value = "无法开启共享，请检查网络或稍后重试"
            } finally {
                running.value = false
                listener = null
            }
        }
    }

    fun stop() {
        resumeHost = false
        serving?.cancel()
        listener?.close()
        invitation.value = null
        pendingKey = ""
        running.value = false
    }

    fun invite(baby: BabyProfile, name: String, writable: Boolean, host: String) {
        if (!running.value || host.isBlank() || name.isBlank() || isGuest(baby)) return
        val token = FamilyProtocol.token()
        pendingUntil = System.currentTimeMillis() + 600000L
        val code = JSONObject().put("host", host.trim()).put("cert", cert).put("invite", token)
            .put("baby", baby.id).put("identity", id(baby)).put("name", name.trim().take(24)).put("write", writable)
        pendingKey = FamilyProtocol.digest(token + id(baby) + code.getString("name") + writable)
        invitation.value = baby.id to ("LSS3." + FamilyProtocol.encode(code.toString().toByteArray()))
    }

    private suspend fun respond(request: JSONObject): JSONObject {
        val baby = requireNotNull(dao.getBabyById(request.getLong("baby")))
        require(request.getString("identity") == id(baby) && !isGuest(baby))
        val list = members(baby)
        val hash = FamilyProtocol.digest(request.getString("token"))
        if (request.has("invite")) {
            val name = request.getString("name")
            val writable = request.getBoolean("write")
            require(System.currentTimeMillis() < pendingUntil &&
                FamilyProtocol.digest(request.getString("invite") + id(baby) + name + writable) == pendingKey)
            pendingKey = ""
            invitation.value = null
            list.put(hash, JSONObject().put("name", name).put("write", writable))
            store("members_" + id(baby), list)
        }
        val member = list.getJSONObject(hash)
        val writable = member.getBoolean("write")
        val updates = request.getJSONArray("changes")
        val rejected = FamilyProtocol.merge(writable, baby.id, updates, { dao.getRecord(baby.id, it) },
            { date, old, new -> dao.replaceIfUnchanged(baby.id, date, old, new) })
        val records = JSONArray()
        dao.getRecordsForBabyOnce(baby.id).forEach { records.put(FullBackupCodec.encodeRecord(it)) }
        if (updates.length() > rejected.size) SleepWidgetProvider.updateAllWidgetsAsync(context)
        member.put("last", System.currentTimeMillis())
        store("members_" + id(baby), list)
        return JSONObject().put("name", baby.name).put("write", writable).put("records", records)
            .put("conflicts", JSONArray(rejected.toList()))
    }

    fun join(code: String, onAdded: (Long) -> Unit) = runClient {
        require(code.trim().startsWith("LSS3.") && code.length < 8192)
        val info = JSONObject(String(Base64.getUrlDecoder().decode(code.trim().substringAfter(".")), Charsets.UTF_8))
        val token = FamilyProtocol.token()
        val reply = FamilyTransport.exchange(info, JSONObject(info.toString()).put("token", token).put("changes", JSONArray()))
        val baby = BabyProfile(name = reply.getString("name").take(16))
        val local = baby.copy(id = dao.insertBaby(baby))
        val link = JSONObject().put("host", info.getString("host")).put("cert", info.getString("cert"))
            .put("baby", info.getLong("baby")).put("identity", info.getString("identity")).put("token", token)
        store("peer_" + id(local), link)
        applyReply(local, emptyMap(), link, reply)
        withContext(Dispatchers.Main) { onAdded(local.id) }
    }

    fun sync(baby: BabyProfile, host: String? = null, resolve: Pair<String, Boolean>? = null) = runClient {
        val link = peer(baby)
        if (host != null) link.put("host", host)
        val base = link.optJSONObject("base") ?: JSONObject()
        val before = dao.getRecordsForBabyOnce(baby.id).associateBy { it.date }
        val pending = link.optJSONObject("conflicts") ?: JSONObject()
        resolve?.let { (date, keepLocal) ->
            if (keepLocal) {
                require(link.getBoolean("write"))
                base.put(date, pending.getString(date))
            } else {
                base.put(date, FamilyProtocol.revision(before[date]))
            }
        }
        val request = JSONObject().put("baby", link.getLong("baby")).put("identity", link.getString("identity"))
            .put("token", link.getString("token")).put("changes", FamilyProtocol.changes(before, base))
        val reply = FamilyTransport.exchange(link, request)
        if (peer(baby).optString("token") == link.getString("token")) applyReply(baby, before, link, reply)
    }

    private suspend fun applyReply(baby: BabyProfile, before: Map<String, SleepRecord>, link: JSONObject, reply: JSONObject) {
        val rows = reply.getJSONArray("records")
        val remote = (0 until rows.length()).map {
            FullBackupCodec.decodeRecord(rows.getJSONObject(it)).copy(babyId = baby.id)
        }.associateBy { it.date }
        val rejected = reply.getJSONArray("conflicts")
        val blocked = (0 until rejected.length()).map { rejected.getString(it) }.toSet()
        val base = link.optJSONObject("base") ?: JSONObject()
        val pending = JSONObject()
        for (date in before.keys + remote.keys + base.keys().asSequence().toSet()) {
            val next = remote[date]
            val old = before[date]
            val rev = FamilyProtocol.revision(next)
            if (date in blocked || (old != next && !dao.replaceIfUnchanged(baby.id, date, old, next))) {
                pending.put(date, rev)
                continue
            }
            if (next == null) base.remove(date) else base.put(date, rev)
        }
        link.put("base", base).put("conflicts", pending).put("write", reply.getBoolean("write"))
            .put("last", System.currentTimeMillis())
        store("peer_" + id(baby), link)
        status.value = if (pending.length() == 0) "同步完成 · ${remote.size} 天记录" else "有 ${pending.length()} 天修改冲突，请在家庭成员页选择保留版本"
        SleepWidgetProvider.updateAllWidgetsAsync(context)
    }

    private fun runClient(block: suspend () -> Unit) {
        if (!clientLock.tryLock()) return
        busy.value = true
        status.value = "正在连接家长设备…"
        scope.launch(Dispatchers.IO) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                status.value = "连接未完成。请检查邀请、地址、家庭网络及家长端的共享状态"
            } finally {
                busy.value = false
                clientLock.unlock()
            }
        }
    }
}
