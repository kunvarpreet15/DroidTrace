package droidtrace.adbcore

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DeviceTest {
    @Test
    fun mapsAdbStatesIncludingWindowsLineEndings() {
        assertEquals(DeviceState.DEVICE, DeviceState.fromAdb("device\r"))
        assertEquals(DeviceState.OFFLINE, DeviceState.fromAdb("offline"))
        assertEquals(DeviceState.UNAUTHORIZED, DeviceState.fromAdb("unauthorized"))
    }

    @Test
    fun handlesMissingOrUnsupportedStates() {
        assertEquals(DeviceState.UNKNOWN, DeviceState.fromAdb(""))
        assertEquals(DeviceState.UNKNOWN, DeviceState.fromAdb("unexpected"))
    }

    @Test
    fun supportsDevicesWithoutMetadata() {
        val entry = Device("emulator-5554", DeviceState.OFFLINE)
        assertNull(entry.model)
        assertNull(entry.product)
        assertNull(entry.codename)
    }

    @Test
    fun rejectsBlankSerials() {
        assertFailsWith<IllegalArgumentException> { Device("  ", DeviceState.DEVICE) }
    }
}
