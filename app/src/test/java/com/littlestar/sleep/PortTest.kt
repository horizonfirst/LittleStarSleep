package com.littlestar.sleep

import com.littlestar.sleep.data.*
import com.littlestar.sleep.domain.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.time.LocalDate

class PortTest {
    private val day = LocalDate.of(2026, 2, 28)
    private val row = SleepRecord(babyId = 3, date = day.toString(), bedtimeMinutes = 480,
        sleepTimeMinutes = 510, wakeUpTimeMinutes = 1140, updatedAt = 1234L)

    @Test fun wakingCrossesMidnightAndOverlaps() {
        val start = CareLogic.offset(row.date, day.atTime(23, 55))
        val end = CareLogic.offset(row.date, day.plusDays(1).atTime(0, 15))
        val active = row.copy(stage = "awake", nightWakingsSerialized = "23:55|安抚")
        assertEquals(0, active.awakeMinutes)
        val finished = CareLogic.endWaking(active, end, "安抚")
        assertEquals(20, end - start)
        assertEquals(20, finished.awakeMinutes)
        val overlap = finished.copy(nightWakingsSerialized = SleepExtrasCodec.encodeNightWakings(
            finished.nightWakings + NightWakingEntry(end - 10, "喝水", 20)))
        assertEquals(600, overlap.totalNightSleepMinutes)
        assertEquals(overlap, FullBackupCodec.decodeRecord(FullBackupCodec.encodeRecord(overlap)))
    }

    @Test fun onlyCompletedNightsInsideWindow() {
        val rows = listOf(row, row.copy(date = day.minusDays(7).toString()),
            row.copy(date = day.minusDays(1).toString(), stage = "awake"),
            row.copy(date = day.plusDays(1).toString()))
        assertEquals(listOf(row), CareLogic.window(rows, day, 7))
        val nap = CareLogic.addNap(row, 600, 635)
        assertTrue(runCatching { CareLogic.addNap(nap, 620, 650) }.isFailure)
    }

    @Test fun planKeepsChecksAndAllowsUndo() {
        val initial = SleepPlan(day, SleepPlan.suggested("行动：一起读绘本\n行动：记录入睡时间"))
        assertEquals(2, initial.actions.size)
        val done = initial.toggle(6, 1)
        assertEquals(done, SleepPlan.decode(done.encode()))
        assertEquals(initial, done.toggle(6, 1))
    }

    @Test fun previewOmitsPersonalFields() {
        val preview = AiSleepClient.preview(AiModelProfile.fromPreset(AiProviderPreset.DEEPSEEK),
            BabyProfile(name = "隐私昵称"), listOf(row.copy(note = "敏感备注")), 7, "最近作息如何")
        val text = preview.details + preview.system
        assertFalse(text.contains("隐私昵称"))
        assertFalse(text.contains("敏感备注"))
        assertTrue(text.contains("最近作息如何"))
    }

    @get:org.junit.Rule val temporary = org.junit.rules.TemporaryFolder()

    @Test fun encryptedFamilyExchange() {
        val file = java.io.File(temporary.root, "host.p12")
        val password = FamilyProtocol.token()
        val tool = java.io.File(System.getProperty("java.home"), "bin/keytool")
        val generate = ProcessBuilder(tool.path, "-genkeypair", "-alias", "host", "-keyalg", "EC",
            "-groupname", "secp256r1", "-dname", "CN=LittleStarSleep", "-storetype", "PKCS12",
            "-keystore", file.path, "-storepass", password, "-validity", "1").start()
        assertEquals(0, generate.waitFor())
        val keys = java.security.KeyStore.getInstance("PKCS12")
        file.inputStream().use { keys.load(it, password.toCharArray()) }
        val entry = keys.getEntry("host", java.security.KeyStore.PasswordProtection(password.toCharArray()))
        val address = java.net.InetSocketAddress("127.0.0.1", 0)
        val (server, pin) = FamilyTransport.listen(entry as java.security.KeyStore.PrivateKeyEntry, address)
        server.use {
            server.soTimeout = 5000
            val host = java.util.concurrent.CompletableFuture.runAsync {
                server.accept().use { peer ->
                    peer.soTimeout = 5000
                    val message = FamilyProtocol.read(peer.getInputStream())
                    assertEquals("pull", message.getString("action"))
                    FamilyProtocol.write(peer.getOutputStream(), FullBackupCodec.encodeRecord(row))
                }
            }
            val link = JSONObject().put("host", "127.0.0.1").put("cert", pin)
            val result = FamilyTransport.exchange(link, JSONObject().put("action", "pull"), server.localPort)
            host.get()
            assertEquals(row, FullBackupCodec.decodeRecord(result))
        }
    }

    @Test fun loopbackTransferRespectsPermissionsConflictsAndDeletion() {
        val guest = row.copy(babyId = 8, note = "家人补记")
        val base = JSONObject().put(row.date, FamilyProtocol.revision(row))
        val changes = FamilyProtocol.changes(mapOf(row.date to guest), base)
        val loopback = InetAddress.getLoopbackAddress()
        val received = ServerSocket(0, 1, loopback).use { server ->
            Socket(loopback, server.localPort).use { client ->
                server.accept().use { peer ->
                    peer.soTimeout = 3000
                    FamilyProtocol.write(client.getOutputStream(), JSONObject().put("changes", changes))
                    FamilyProtocol.read(peer.getInputStream()).getJSONArray("changes")
                }
            }
        }
        var host: SleepRecord? = row
        fun apply(writable: Boolean, updates: org.json.JSONArray) = runBlocking {
            FamilyProtocol.merge(writable, row.babyId, updates, { host }) { _, old, next ->
                assertEquals(host, old)
                host = next
                true
            }
        }
        assertEquals(setOf(row.date), apply(false, received))
        assertEquals(row, host)
        host = row.copy(note = "本机已改")
        assertEquals(setOf(row.date), apply(true, received))
        assertEquals("本机已改", host?.note)
        host = row
        assertTrue(apply(true, received).isEmpty())
        assertEquals(guest.copy(babyId = row.babyId), host)
        assertEquals(0, FamilyProtocol.changes(emptyMap(), JSONObject()).length())
        base.put(row.date, FamilyProtocol.revision(guest))
        assertTrue(apply(true, FamilyProtocol.changes(emptyMap(), base)).isEmpty())
        assertNull(host)
    }
}
