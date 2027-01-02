package com.rzr2.pinmover.ui.map

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeMapUnavailableTest {
    @Test
    fun treatsUnsatisfiedLinkAndInitializerFailuresAsMissingNativeMap() {
        assertTrue(isNativeMapUnavailable(UnsatisfiedLinkError("maplibre")))
        assertTrue(isNativeMapUnavailable(ExceptionInInitializerError(UnsatisfiedLinkError("maplibre"))))
        assertTrue(isNativeMapUnavailable(RuntimeException(UnsatisfiedLinkError("maplibre"))))
        assertFalse(isNativeMapUnavailable(IllegalStateException("style")))
    }
}
