package com.splsrecorder.zb.spls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderFixMeasurementTest {
    @Test fun nmeaMslIsAcceptedOnlyForMatchingGpsFix() {
        val nmea = NmeaMslFix(123.4, 1_700_000_000_000L)
        val result = ProviderFixMeasurement.selectMsl("gps", 1_700_000_000_500L, null, nmea)
        assertEquals("nmea", result?.source)
        assertEquals(123.4, result?.altitudeMeters ?: Double.NaN, 0.0)
        assertEquals(500L, result?.ageMs)
    }

    @Test fun networkAndFusedNeverBorrowGpsNmeaMsl() {
        val nmea = NmeaMslFix(123.4, 1_700_000_000_000L)
        assertNull(ProviderFixMeasurement.selectMsl("network", 1_700_000_000_000L, null, nmea))
        assertNull(ProviderFixMeasurement.selectMsl("fused", 1_700_000_000_000L, null, nmea))
    }

    @Test fun staleOrInvalidNmeaIsRejected() {
        val timestamp = 1_700_000_000_000L
        assertNull(ProviderFixMeasurement.selectMsl("gps", timestamp + 30_001L, null, NmeaMslFix(10.0, timestamp)))
        assertNull(ProviderFixMeasurement.selectMsl("gps", timestamp, null, NmeaMslFix(Double.NaN, timestamp)))
        assertNull(ProviderFixMeasurement.selectMsl("gps", timestamp, null, NmeaMslFix(10.0, 0L)))
    }

    @Test fun nativeMslTakesPriorityOverNmea() {
        val timestamp = 1_700_000_000_000L
        val result = ProviderFixMeasurement.selectMsl("gps", timestamp, 88.8, NmeaMslFix(10.0, timestamp))
        assertEquals("native", result?.source)
        assertEquals(88.8, result?.altitudeMeters ?: Double.NaN, 0.0)
        assertNull(result?.nmeaFixTimestampMs)
    }

    @Test fun nmeaMatchingWindowIncludesExactlyThirtySeconds() {
        val timestamp = 1_700_000_000_000L
        val result = ProviderFixMeasurement.selectMsl("gps", timestamp + 30_000L, null, NmeaMslFix(10.0, timestamp))
        assertEquals("nmea", result?.source)
        assertEquals(30_000L, result?.ageMs)
    }
}
