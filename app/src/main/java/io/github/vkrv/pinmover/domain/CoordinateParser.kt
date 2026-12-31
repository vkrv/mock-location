package io.github.vkrv.pinmover.domain

enum class CoordinateError {
    EMPTY,
    NOT_A_NUMBER,
    LATITUDE_OUT_OF_RANGE,
    LONGITUDE_OUT_OF_RANGE,
}

sealed interface CoordinateParseResult {
    data class Success(val coordinate: GeoCoordinate) : CoordinateParseResult
    data class Failure(val error: CoordinateError) : CoordinateParseResult
}

/**
 * Parses decimal-degree coordinates used by the location testing UI.
 *
 * Accepts surrounding whitespace and a leading plus sign. Decimal commas are
 * rejected so a pair such as "37,7749, -122,4194" cannot be misread.
 */
object CoordinateParser {
    fun parse(latitudeText: String, longitudeText: String): CoordinateParseResult {
        val latitude = parseComponent(latitudeText) ?: return failureFor(latitudeText)
        val longitude = parseComponent(longitudeText) ?: return failureFor(longitudeText)
        return validate(latitude, longitude)
    }

    fun parsePair(text: String): CoordinateParseResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return CoordinateParseResult.Failure(CoordinateError.EMPTY)
        }
        val parts = trimmed.split(',', limit = 3).map { it.trim() }
        if (parts.size != 2 || parts.any { it.isEmpty() }) {
            return CoordinateParseResult.Failure(CoordinateError.NOT_A_NUMBER)
        }
        return parse(parts[0], parts[1])
    }

    private fun parseComponent(raw: String): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.any { it == ',' }) return null
        return trimmed.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun failureFor(raw: String): CoordinateParseResult.Failure {
        val error = if (raw.trim().isEmpty()) CoordinateError.EMPTY else CoordinateError.NOT_A_NUMBER
        return CoordinateParseResult.Failure(error)
    }

    private fun validate(latitude: Double, longitude: Double): CoordinateParseResult {
        if (latitude !in GeoCoordinate.MIN_LATITUDE..GeoCoordinate.MAX_LATITUDE) {
            return CoordinateParseResult.Failure(CoordinateError.LATITUDE_OUT_OF_RANGE)
        }
        if (longitude !in GeoCoordinate.MIN_LONGITUDE..GeoCoordinate.MAX_LONGITUDE) {
            return CoordinateParseResult.Failure(CoordinateError.LONGITUDE_OUT_OF_RANGE)
        }
        return CoordinateParseResult.Success(GeoCoordinate(latitude, longitude))
    }
}
