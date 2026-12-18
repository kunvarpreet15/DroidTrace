package droidtrace.diagnosticscore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class ScenarioTest {
    @Test
    fun defaultsToOneMinute() {
        assertEquals(60.seconds, Scenario("com.example.app").duration)
    }

    @Test
    fun rejectsMissingPackage() {
        assertFailsWith<IllegalArgumentException> { Scenario(" ") }
    }

    @Test
    fun rejectsInvalidTiming() {
        val scenario = Scenario("com.example.app")
        assertFailsWith<IllegalArgumentException> { scenario.copy(duration = Duration.INFINITE) }
        assertFailsWith<IllegalArgumentException> { scenario.copy(sampleInterval = Duration.ZERO) }
        assertFailsWith<IllegalArgumentException> { scenario.copy(sampleInterval = 61.seconds) }
    }
}
