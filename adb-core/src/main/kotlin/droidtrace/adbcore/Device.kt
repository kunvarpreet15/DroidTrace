package droidtrace.adbcore

/** A single entry in an ADB device listing. Metadata may be absent even for online devices. */
data class Device(
    val serial: String,
    val state: DeviceState,
    val model: String? = null,
    val product: String? = null,
    val codename: String? = null,
) {
    init {
        require(serial.isNotBlank()) { "Device serial must not be blank" }
    }
}
