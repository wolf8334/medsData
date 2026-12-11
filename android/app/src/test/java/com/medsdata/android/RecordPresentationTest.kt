package com.medsdata.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RecordPresentationTest {
    @Test fun displaysAndSubmitsSecondsWithoutShowingIsoSeparator() {
        val display = RecordPresentation.displayTime("2026-12-11T08:30:05")
        assertEquals("20261211 083005", display)
        assertEquals("2026-12-11T08:30:05", RecordPresentation.wireTime(display))
    }

    @Test fun rejectsInvalidCalendarTime() {
        assertThrows(IllegalArgumentException::class.java) {
            RecordPresentation.wireTime("20260230 083005")
        }
    }

    @Test fun historyUsesNewestActualTimeThenNewestId() {
        fun record(id: Long, time: String) = Record(id, 1, 1, "2026-12-11", "EARLY", time, "TAKEN", "")
        val list = listOf(record(2, "2026-12-11T08:00:00"), record(3, "2026-12-11T09:00:00"), record(4, "2026-12-11T09:00:00"))
        assertEquals(listOf(4L, 3L, 2L), RecordPresentation.newestFirst(list).map { it.id })
    }
}
