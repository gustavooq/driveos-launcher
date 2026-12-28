package com.driveos.feature.gps.domain.routing

object Polyline6Decoder {

    fun decode(encoded: String, precision: Double = 1e6): List<GeoPoint> {
        if (encoded.isEmpty()) return emptyList()
        val points = ArrayList<GeoPoint>(encoded.length / 4)
        var index = 0
        var lat = 0L
        var lng = 0L
        val len = encoded.length

        while (index < len) {
            var shift = 0
            var result = 0L
            var b: Int
            do {
                if (index >= len) return points
                b = encoded[index++].code - 63
                result = result or ((b and 0x1F).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLat = if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
            lat += dLat

            shift = 0
            result = 0L
            do {
                if (index >= len) return points
                b = encoded[index++].code - 63
                result = result or ((b and 0x1F).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLng = if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
            lng += dLng

            points.add(GeoPoint(lat = lat / precision, lng = lng / precision))
        }
        return points
    }
}
