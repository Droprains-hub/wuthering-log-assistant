package com.wuwalogdecoder.data

import com.wuwalogdecoder.privilege.GameServer
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class OutputNamePolicyTest {
    @Test
    fun `adds server and timestamp to game log name`() {
        val timestamp = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(2026, Calendar.AUGUST, 12, 9, 8, 7)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals(
            "Global_Client_20260812_090807_readable.log",
            OutputNamePolicy.create("Client.log", GameServer.GLOBAL, timestamp),
        )
    }

    @Test
    fun `does not duplicate readable suffix for manual files`() {
        val timestamp = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(2026, Calendar.JANUARY, 2, 3, 4, 5)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(
            "Manual_Client_20260102_030405_readable.log",
            OutputNamePolicy.create("Client_readable.log", null, timestamp),
        )
    }
}
