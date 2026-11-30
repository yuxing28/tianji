package com.tianji.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryStoreTest {
    @Test
    fun legacyEntriesMigrateToStableUniqueIds() {
        val raw = """[
            {"time":100,"module":"八字","input":"生日","result":"正文"},
            {"time":100,"module":"八字","input":"生日","result":"正文"}
        ]"""

        val state = HistoryStore.decodeState(raw) as HistoryState.Ready

        assertEquals(2, state.entries.size)
        assertEquals(2, state.entries.map { it.id }.toSet().size)
        assertTrue(state.entries.all { it.id.startsWith("legacy-100-八字-") })
    }

    @Test
    fun versionedHistoryPreservesIds() {
        val raw = """{"version":1,"entries":[
            {"id":"stable-id","time":100,"module":"塔罗","input":"问题","result":"正文"}
        ]}"""

        val state = HistoryStore.decodeState(raw) as HistoryState.Ready

        assertEquals("stable-id", state.entries.single().id)
    }

    @Test
    fun corruptionIsNotAnEmptyHistory() {
        assertEquals(HistoryState.Ready(emptyList()), HistoryStore.decodeState(null))
        assertEquals(HistoryState.Corrupt, HistoryStore.decodeState("{broken"))
        assertEquals(HistoryState.Corrupt, HistoryStore.decodeState("""{"version":99,"entries":[]}"""))
    }
}
