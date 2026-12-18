package droidtrace.adbcore

enum class DeviceState {
    DEVICE,
    OFFLINE,
    UNAUTHORIZED,
    UNKNOWN,
    ;

    companion object {
        /** Unrecognized states must never be treated as connected devices. */
        fun fromAdb(value: String): DeviceState =
            when (value.trim()) {
                "device" -> DEVICE
                "offline" -> OFFLINE
                "unauthorized" -> UNAUTHORIZED
                else -> UNKNOWN
            }
    }
}
