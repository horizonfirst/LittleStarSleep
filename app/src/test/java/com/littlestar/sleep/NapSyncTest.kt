package com.littlestar.sleep

import com.littlestar.sleep.data.NapEntry
import com.littlestar.sleep.data.SleepRecord
import com.littlestar.sleep.domain.CareLogic
import com.littlestar.sleep.ui.toEditorState
import com.littlestar.sleep.ui.toRecord
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class NapSyncTest {
    private val date = LocalDate.of(2026, 12, 31)
    private val start = date.atTime(12, 30)
    private val draft = SleepRecord(3, date.toString(), 525, 545, stage = "draft", napsSerialized = "09:00-09:30")

    @Test fun todayStartsAndCalendarSavesNotesThenFinishes() {
        val active = CareLogic.startNap(draft, listOf(draft), start)
        val edited = active.toEditorState().copy(note = "午后").toRecord(3)
        assertEquals(750, edited.bedtimeMinutes)
        assertEquals(edited, CareLogic.liveRecord(listOf(edited), 3))
        val done = CareLogic.finishNap(edited, start.plusMinutes(90)).toEditorState().toRecord(3)
        assertNull(CareLogic.liveRecord(listOf(done), 3))
        assertEquals("draft", done.stage)
        assertEquals("午后", done.note)
        assertEquals(listOf(NapEntry(540, 570), NapEntry(750, 840)), done.naps)
        assertEquals(120, done.totalDaytimeNapMinutes)
        assertThrows(IllegalArgumentException::class.java) { CareLogic.finishNap(done, start.plusHours(2)) }
    }

    @Test fun calendarStartsAndTodayCanCancelOrFinishForTheSameBaby() {
        val initial = draft.toEditorState().toRecord(3)
        val active = CareLogic.startNap(initial, emptyList(), start).toEditorState().toRecord(3)
        val other = active.copy(babyId = 5, stage = "sleep")
        val live = CareLogic.liveRecord(listOf(other, active), 3)!!
        assertEquals("nap", live.stage)
        assertEquals(draft.copy(updatedAt = live.updatedAt), CareLogic.cancelNap(live))
        assertEquals(75, CareLogic.finishNap(live, start.plusMinutes(45)).totalDaytimeNapMinutes)
        assertEquals(other, CareLogic.liveRecord(listOf(other, active), 5))
    }

    @Test fun invalidTimesAndConflictingSessionsDoNotReplaceRecords() {
        val yesterday = draft.copy(date = date.minusDays(1).toString())
        val night = yesterday.copy(stage = "sleep")
        assertThrows(IllegalArgumentException::class.java) { CareLogic.startNap(yesterday, emptyList(), start) }
        assertThrows(IllegalArgumentException::class.java) { CareLogic.startNap(draft, listOf(night), start) }
        assertThrows(IllegalArgumentException::class.java) { CareLogic.startNap(draft.copy(stage = "record"), emptyList(), start) }
        val active = CareLogic.startNap(draft, listOf(night.copy(babyId = 4)), start)
        assertThrows(IllegalArgumentException::class.java) { CareLogic.finishNap(active, start) }
        assertThrows(IllegalArgumentException::class.java) { CareLogic.finishNap(active, start.plusDays(1)) }
        assertThrows(IllegalArgumentException::class.java) { CareLogic.addNap(active, 700, 725) }
        assertThrows(IllegalArgumentException::class.java) { CareLogic.finishNap(CareLogic.startNap(draft, emptyList(), date.atTime(8, 50)), date.atTime(9, 10)) }
        assertEquals(30, active.totalDaytimeNapMinutes)
    }
}
