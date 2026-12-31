package io.github.vkrv.pinmover.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Official fused mock mode. Used only when Google Play services is present.
 */
class FusedMockController(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val client = LocationServices.getFusedLocationProviderClient(appContext)

    fun isPlayServicesAvailable(): Boolean {
        val status = GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(appContext)
        if (status != ConnectionResult.SUCCESS) {
            Log.i(TAG, "Google Play services unavailable: status=$status")
            return false
        }
        return true
    }

    @SuppressLint("MissingPermission")
    fun start(location: Location) {
        ensureLocationPermission()
        awaitTask(client.setMockMode(true))
        awaitTask(client.setMockLocation(location))
    }

    @SuppressLint("MissingPermission")
    fun push(location: Location) {
        ensureLocationPermission()
        awaitTask(client.setMockLocation(location))
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        try {
            ensureLocationPermission()
            awaitTask(client.setMockMode(false))
        } catch (error: Exception) {
            Log.w(TAG, "Failed to disable fused mock mode", error)
        }
    }

    private fun <T> awaitTask(task: Task<T>): T {
        // Play services refuses Tasks.await on the main thread. Launch cleanup
        // and service destroy can land there, so hop to a worker when needed.
        if (Looper.myLooper() != Looper.getMainLooper()) {
            return Tasks.await(task, TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        }
        val executor = Executors.newSingleThreadExecutor()
        return try {
            executor.submit<T> {
                Tasks.await(task, TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            }.get(TASK_TIMEOUT_SECONDS + 1, TimeUnit.SECONDS)
        } finally {
            executor.shutdownNow()
        }
    }

    private fun ensureLocationPermission() {
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
        if (coarse != PackageManager.PERMISSION_GRANTED &&
            fine != PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("A location permission is required for fused mock mode")
        }
    }

    companion object {
        private const val TAG = "PinMoverFusedMock"
        private const val TASK_TIMEOUT_SECONDS = 10L
    }
}
