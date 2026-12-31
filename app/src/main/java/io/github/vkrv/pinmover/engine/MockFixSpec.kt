package io.github.vkrv.pinmover.engine

/**
 * Fixed-location defaults used while PinMover is mocking a stationary pin.
 *
 * Accuracy is GPS-like so client apps treat the fix as usable. Speed and
 * bearing stay at zero because step 2 only holds a fixed coordinate.
 */
object MockFixSpec {
    const val UPDATE_INTERVAL_MS = 1_000L
    const val ACCURACY_METERS = 5f
    const val ALTITUDE_METERS = 15.0
    const val BEARING_DEGREES = 0f
    const val SPEED_MPS = 0f
    const val VERTICAL_ACCURACY_METERS = 5f
    const val SPEED_ACCURACY_MPS = 0.1f
    const val BEARING_ACCURACY_DEGREES = 1f
}
