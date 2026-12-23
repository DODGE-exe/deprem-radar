package com.deprem.radar

import kotlin.math.pow

data class Quake(
    val id: String,
    val time: Long,          // epoch ms
    val lat: Double,
    val lon: Double,
    val depthKm: Double,
    val mag: Double,
    val place: String,
    val source: String
) {
    /** Tahmini hissedilme yarıçapı (km). Kaba bir ampirik tahmindir, resmi bir hasar alanı değildir. */
    val feltRadiusKm: Double get() = 10.0.pow(0.43 * mag - 0.2)

    val depthClass: String
        get() = when {
            depthKm < 70 -> "Sığ"
            depthKm < 300 -> "Orta derinlik"
            else -> "Derin"
        }
}
