package com.splsrecorder.zb.spls

import android.annotation.SuppressLint
import android.location.Location
import android.os.Build
import java.util.Locale
import kotlin.math.abs

/** A checksum-validated GNSS GGA MSL observation tied to its UTC fix timestamp. */
data class NmeaMslFix(val altitudeMeters: Double, val fixTimestampMs: Long)

/** MSL value and its provenance for one provider fix. */
data class MslAltitudeMeasurement(
    val altitudeMeters: Double,
    val source: String,
    val nmeaFixTimestampMs: Long? = null,
    val ageMs: Long? = null
)

/** Immutable snapshot of measurements captured from one Location fix. */
data class ProviderFixMeasurement(
    val provider: String?,
    val fixTimeMs: Long,
    val elapsedRealtimeNanos: Long,
    val latitude: Double,
    val longitude: Double,
    val horizontalAccuracy: Double?,
    val verticalAccuracy: Double?,
    val altitude: Double?,
    val msl: MslAltitudeMeasurement?,
    val speed: Double?,
    val speedAccuracy: Double?,
    val bearing: Double?,
    val bearingAccuracy: Double?
) {
    val fixId: String
        get() = "${provider ?: "unknown"}:${if (elapsedRealtimeNanos > 0L) elapsedRealtimeNanos else fixTimeMs}"

    companion object {
        const val NMEA_MATCH_MAX_AGE_MS = 30_000L

        fun selectMsl(
            provider: String?,
            fixTimeMs: Long,
            nativeMslAltitudeMeters: Double?,
            nmea: NmeaMslFix?
        ): MslAltitudeMeasurement? {
            val native = nativeMslAltitudeMeters?.takeIf { it.isFinite() }
            if (native != null) return MslAltitudeMeasurement(native, "native")
            val normalizedProvider = provider?.lowercase(Locale.US)
            val nmeaAltitude = nmea?.altitudeMeters?.takeIf { it.isFinite() }
            val nmeaTime = nmea?.fixTimestampMs ?: 0L
            if (normalizedProvider != "gps" || fixTimeMs <= 0L ||
                nmeaAltitude == null || nmeaTime <= 0L) return null
            val age = abs(fixTimeMs - nmeaTime)
            if (age > NMEA_MATCH_MAX_AGE_MS) return null
            return MslAltitudeMeasurement(nmeaAltitude, "nmea", nmeaTime, age)
        }

        @Suppress("DEPRECATION")
        @SuppressLint("NewApi")
        fun capture(location: Location, nmea: NmeaMslFix? = null): ProviderFixMeasurement {
            val provider = location.provider?.lowercase(Locale.US)
            val nativeMsl = if (Build.VERSION.SDK_INT >= 34 && location.hasMslAltitude())
                location.mslAltitudeMeters.toDouble() else null
            val verticalAccuracy = if (Build.VERSION.SDK_INT >= 26 && location.hasVerticalAccuracy())
                location.verticalAccuracyMeters.toDouble().takeIf { it.isFinite() && it >= 0.0 } else null
            val speedAccuracy = if (Build.VERSION.SDK_INT >= 26 && location.hasSpeedAccuracy())
                location.speedAccuracyMetersPerSecond.toDouble().takeIf { it.isFinite() && it >= 0.0 } else null
            val bearingAccuracy = if (Build.VERSION.SDK_INT >= 26 && location.hasBearingAccuracy())
                location.bearingAccuracyDegrees.toDouble().takeIf { it.isFinite() && it >= 0.0 } else null

            return ProviderFixMeasurement(
                provider = provider,
                fixTimeMs = location.time,
                elapsedRealtimeNanos = location.elapsedRealtimeNanos,
                latitude = location.latitude,
                longitude = location.longitude,
                horizontalAccuracy = if (location.hasAccuracy())
                    location.accuracy.toDouble().takeIf { it.isFinite() && it > 0.0 } else null,
                verticalAccuracy = verticalAccuracy,
                altitude = if (location.hasAltitude()) location.altitude.takeIf { it.isFinite() } else null,
                msl = selectMsl(provider, location.time, nativeMsl, nmea),
                speed = if (location.hasSpeed()) location.speed.toDouble().takeIf { it.isFinite() && it >= 0.0 } else null,
                speedAccuracy = speedAccuracy,
                bearing = if (location.hasBearing()) location.bearing.toDouble().takeIf { it.isFinite() && it >= 0.0 } else null,
                bearingAccuracy = bearingAccuracy
            )
        }
    }
}
