package com.wuwalogdecoder.ui

import com.wuwalogdecoder.privilege.AccessMode
import com.wuwalogdecoder.privilege.GameLogFile
import com.wuwalogdecoder.privilege.GameServer
import org.junit.Assert.assertEquals
import org.junit.Test

class GameLogFilterPolicyTest {
    @Test
    fun `filters today yesterday three days and seven days`() {
        val today = 10 * DAY
        val logs = listOf(
            log("today", 1, today + 1),
            log("yesterday", 1, today - 1),
            log("three-days", 1, today - 2 * DAY),
            log("week", 1, today - 6 * DAY),
            log("old", 1, today - 7 * DAY),
        )

        assertEquals(listOf("today"), filter(logs, LogDateFilter.TODAY, today, direction = SortDirection.DESCENDING).map(GameLogFile::name))
        assertEquals(listOf("yesterday"), filter(logs, LogDateFilter.YESTERDAY, today, direction = SortDirection.DESCENDING).map(GameLogFile::name))
        assertEquals(
            listOf("today", "yesterday", "three-days"),
            filter(logs, LogDateFilter.THREE_DAYS, today, direction = SortDirection.DESCENDING).map(GameLogFile::name),
        )
        assertEquals(
            listOf("today", "yesterday", "three-days", "week"),
            filter(logs, LogDateFilter.WEEK, today, direction = SortDirection.DESCENDING).map(GameLogFile::name),
        )
    }

    @Test
    fun `sorts by time and size in both directions`() {
        val logs = listOf(
            log("a", 30, 100),
            log("b", 10, 300),
            log("c", 20, 200),
        )

        assertEquals(listOf("a", "c", "b"), filter(logs, sortField = LogSortField.TIME).map(GameLogFile::name))
        assertEquals(
            listOf("b", "c", "a"),
            filter(logs, sortField = LogSortField.TIME, direction = SortDirection.DESCENDING).map(GameLogFile::name),
        )
        assertEquals(listOf("b", "c", "a"), filter(logs, sortField = LogSortField.SIZE).map(GameLogFile::name))
        assertEquals(
            listOf("a", "c", "b"),
            filter(logs, sortField = LogSortField.SIZE, direction = SortDirection.DESCENDING).map(GameLogFile::name),
        )
    }

    @Test
    fun `search is case insensitive and trimmed`() {
        val logs = listOf(log("Client-ABC.log", 1, 1))
        val result = GameLogFilterPolicy.filterAndSort(
            logs = logs,
            query = "  abc ",
            dateFilter = LogDateFilter.ALL,
            startOfToday = 0,
            sortField = LogSortField.TIME,
            sortDirection = SortDirection.ASCENDING,
        )

        assertEquals(logs, result)
    }

    private fun filter(
        logs: List<GameLogFile>,
        dateFilter: LogDateFilter = LogDateFilter.ALL,
        today: Long = 0,
        sortField: LogSortField = LogSortField.TIME,
        direction: SortDirection = SortDirection.ASCENDING,
    ) = GameLogFilterPolicy.filterAndSort(
        logs = logs,
        query = "",
        dateFilter = dateFilter,
        startOfToday = today,
        sortField = sortField,
        sortDirection = direction,
    )

    private fun log(name: String, size: Long, modified: Long) = GameLogFile(
        server = GameServer.CN,
        path = "${GameServer.CN.logDirectory}/$name",
        name = name,
        size = size,
        lastModified = modified,
        accessMode = AccessMode.SHIZUKU,
    )

    private companion object {
        const val DAY = 24L * 60L * 60L * 1_000L
    }
}
