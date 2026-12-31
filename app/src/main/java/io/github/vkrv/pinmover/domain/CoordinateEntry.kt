package io.github.vkrv.pinmover.domain

data class CoordinateEntryInput(
    val latitude: String = "",
    val longitude: String = "",
    val pair: String = "",
)

sealed interface CoordinateEntryResult {
    data class Ready(val coordinate: GeoCoordinate) : CoordinateEntryResult
    data class Invalid(val error: CoordinateError, val field: CoordinateEntryField) : CoordinateEntryResult
}

enum class CoordinateEntryField {
    LATITUDE,
    LONGITUDE,
    PAIR,
}

/**
 * Coordinate sheet validation. Pair text wins when it is non-blank; otherwise
 * the latitude and longitude fields use the step 1 parser.
 */
object CoordinateEntry {
    fun validate(input: CoordinateEntryInput): CoordinateEntryResult {
        val pair = input.pair.trim()
        if (pair.isNotEmpty()) {
            return when (val parsed = CoordinateParser.parsePair(pair)) {
                is CoordinateParseResult.Success -> CoordinateEntryResult.Ready(parsed.coordinate)
                is CoordinateParseResult.Failure -> CoordinateEntryResult.Invalid(
                    parsed.error,
                    CoordinateEntryField.PAIR,
                )
            }
        }
        return when (val parsed = CoordinateParser.parse(input.latitude, input.longitude)) {
            is CoordinateParseResult.Success -> CoordinateEntryResult.Ready(parsed.coordinate)
            is CoordinateParseResult.Failure -> CoordinateEntryResult.Invalid(
                parsed.error,
                fieldFor(parsed.error, input),
            )
        }
    }

    private fun fieldFor(error: CoordinateError, input: CoordinateEntryInput): CoordinateEntryField =
        when (error) {
            CoordinateError.LONGITUDE_OUT_OF_RANGE -> CoordinateEntryField.LONGITUDE
            CoordinateError.LATITUDE_OUT_OF_RANGE -> CoordinateEntryField.LATITUDE
            CoordinateError.EMPTY -> if (input.latitude.trim().isEmpty()) {
                CoordinateEntryField.LATITUDE
            } else {
                CoordinateEntryField.LONGITUDE
            }
            CoordinateError.NOT_A_NUMBER -> if (CoordinateParser.parse(input.latitude, "0")
                    is CoordinateParseResult.Failure
            ) {
                CoordinateEntryField.LATITUDE
            } else {
                CoordinateEntryField.LONGITUDE
            }
        }
}
