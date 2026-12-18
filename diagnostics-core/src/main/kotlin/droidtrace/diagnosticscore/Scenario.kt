package droidtrace.diagnosticscore

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

data class Scenario(
    val targetPackage: String,
    val duration: Duration = 60.seconds,
    val sampleInterval: Duration = 1.seconds,
) {
    init {
        require(targetPackage.isNotBlank()) { "A target package is required" }
        require(duration.isFinite() && duration.isPositive()) { "Duration must be finite and positive" }
        require(sampleInterval.isPositive() && sampleInterval <= duration) {
            "Sample interval must be positive and no longer than the scenario"
        }
    }
}
