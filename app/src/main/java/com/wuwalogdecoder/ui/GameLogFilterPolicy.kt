package com.wuwalogdecoder.ui

import com.wuwalogdecoder.privilege.GameLogFile

enum class LogDateFilter { ALL, TODAY, YESTERDAY, THREE_DAYS, WEEK }

enum class LogSortField { TIME, SIZE }

enum class SortDirection { ASCENDING, DESCENDING }

object GameLogFilterPolicy {
    fun filterAndSort(
        logs: List<GameLogFile>,
        query: String,
        dateFilter: LogDateFilter,
        startOfToday: Long,
        sortField: LogSortField,
        sortDirection: SortDirection,
    ): List<GameLogFile> {
        val keyword = query.trim()
        val filtered = logs.filter { file ->
            val matchesName = keyword.isEmpty() || file.name.contains(keyword, ignoreCase = true)
            val matchesDate = when (dateFilter) {
                LogDateFilter.ALL -> true
                LogDateFilter.TODAY -> file.lastModified >= startOfToday
                LogDateFilter.YESTERDAY -> file.lastModified in
                    (startOfToday - DAY_MILLIS) until startOfToday
                LogDateFilter.THREE_DAYS -> file.lastModified >= startOfToday - 2 * DAY_MILLIS
                LogDateFilter.WEEK -> file.lastModified >= startOfToday - 6 * DAY_MILLIS
            }
            matchesName && matchesDate
        }
        val comparator = when (sortField) {
            LogSortField.TIME -> compareBy<GameLogFile> { it.lastModified }
            LogSortField.SIZE -> compareBy<GameLogFile> { it.size }
        }.thenBy { it.name.lowercase() }
        return filtered.sortedWith(
            if (sortDirection == SortDirection.ASCENDING) comparator else comparator.reversed(),
        )
    }

    private const val DAY_MILLIS = 24L * 60L * 60L * 1_000L
}
