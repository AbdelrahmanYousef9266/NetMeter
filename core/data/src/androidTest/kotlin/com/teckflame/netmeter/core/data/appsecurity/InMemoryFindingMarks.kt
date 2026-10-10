package com.teckflame.netmeter.core.data.appsecurity

import com.teckflame.netmeter.core.domain.model.appsecurity.FindingMark
import com.teckflame.netmeter.core.domain.repository.FindingMarkRepository

/** Test-only marks store: the Room repository comes in V0.5 build step 9 (RISK-049). Nothing is stored on disk. */
internal class InMemoryFindingMarks : FindingMarkRepository {
    private val marks = mutableMapOf<String, FindingMark>()

    override suspend fun marks(): List<FindingMark> = marks.values.toList()

    override suspend fun save(mark: FindingMark) {
        marks[mark.findingId] = mark
    }

    override suspend fun remove(findingIds: Collection<String>) {
        findingIds.forEach { marks.remove(it) }
    }

    override suspend fun removeAll() {
        marks.clear()
    }
}
