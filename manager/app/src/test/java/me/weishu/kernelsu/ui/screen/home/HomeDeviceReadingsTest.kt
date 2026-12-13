package me.weishu.kernelsu.ui.screen.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeDeviceReadingsTest {
    @Test
    fun invalidBatteryReadingIsNotDisplayedAsEmptyBattery() {
        assertNull(batteryFraction(-1, 100))
        assertNull(batteryFraction(1, 0))
        assertNull(batteryFraction(101, 100))
        assertEquals(0f, batteryFraction(0, 100)!!, 0f)
        assertEquals(0.5f, batteryFraction(1, 2)!!, 0f)
    }

    @Test
    fun usageIsBoundedAndMissingCapacityIsUnknown() {
        assertEquals(75L, DeviceUsage(25, 100).used)
        assertEquals(0.75f, DeviceUsage(25, 100).fraction!!, 0f)
        assertEquals(0L, DeviceUsage(105, 100).used)
        assertEquals(100L, DeviceUsage(-99, 100).used)
        assertNull(DeviceUsage(0, 0).fraction)
    }
}
