package com.emtiaj.dndscheduler.engine

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** 4.2 Qibla: the great-circle direction from a place to the Kaaba. */
object Qibla {
    const val KAABA_LAT = 21.422487
    const val KAABA_LNG = 39.826206

    /** Degrees clockwise from true north, 0 until 360. */
    fun bearing(lat: Double, lng: Double): Double {
        val p1 = Math.toRadians(lat)
        val p2 = Math.toRadians(KAABA_LAT)
        val dl = Math.toRadians(KAABA_LNG - lng)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun distanceKm(lat: Double, lng: Double): Double = WorldCities.distanceKm(lat, lng, KAABA_LAT, KAABA_LNG)

    /** Smallest signed turn from [from] to [to], -180 until 180. */
    fun delta(from: Double, to: Double): Double = ((to - from + 540.0) % 360.0) - 180.0

    /** Eight compass words, for people who don't read degrees. */
    fun point(deg: Double): Int = (((deg + 22.5) % 360.0) / 45.0).toInt()
}
