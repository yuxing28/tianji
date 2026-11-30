package com.tianji.app.data

import com.tianji.app.engine.TarotEngine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultSnapshotStoreTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun tarotSnapshotRoundTripPreservesExactDraw() {
        val tarot = TarotEngine.draw("celtic", "事业发展", seed = 20261130, timeFactorIn = "night")
        val snapshot = ResultSnapshot(
            module = "tarot",
            inputKey = "celtic|事业发展",
            savedAt = 1L,
            payload = ResultPayload.Tarot(tarot),
        )
        val bundle = ResultBundle(1, mapOf("tarot" to snapshot))

        val restored = ResultSnapshotStore.decode(json.encodeToString(bundle))

        assertEquals(bundle, restored)
        assertEquals(tarot, (restored.entries["tarot"]!!.payload as ResultPayload.Tarot).result)
    }

    @Test
    fun corruptedOrFutureSnapshotIsRejected() {
        assertTrue(runCatching { ResultSnapshotStore.decode("{broken") }.isFailure)
        assertTrue(
            runCatching {
                ResultSnapshotStore.decode("""{"version":99,"entries":{}}""")
            }.isFailure,
        )
    }

    @Test
    fun emptyStorageIsAValidEmptyBundle() {
        assertEquals(ResultBundle(1, emptyMap()), ResultSnapshotStore.decode(null))
    }
}
