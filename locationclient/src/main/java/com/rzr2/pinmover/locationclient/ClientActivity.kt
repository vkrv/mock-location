package com.rzr2.pinmover.locationclient

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.widget.TextView
import java.util.Locale

/**
 * Tiny separate app used as a location client during instrumented tests and
 * the Play foreground-service demo. It shows the coordinate this package
 * currently receives from GPS.
 */
class ClientActivity : Activity(), LocationListener {
    private lateinit var statusView: TextView
    private lateinit var locationManager: LocationManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        statusView = TextView(this).apply {
            textSize = 20f
            setPadding(48, 96, 48, 48)
            text = getString(R.string.client_waiting)
        }
        setContentView(statusView)
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
    }

    override fun onResume() {
        super.onResume()
        startUpdates()
    }

    override fun onPause() {
        locationManager.removeUpdates(this)
        super.onPause()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_LOCATION) {
            startUpdates()
        }
    }

    override fun onLocationChanged(location: Location) {
        val mock = if (location.isFromMockProvider) {
            getString(R.string.client_mock_yes)
        } else {
            getString(R.string.client_mock_no)
        }
        statusView.text = getString(
            R.string.client_fix,
            String.format(Locale.US, "%.5f", location.latitude),
            String.format(Locale.US, "%.5f", location.longitude),
            String.format(Locale.US, "%.0f", location.accuracy),
            mock,
        )
    }

    override fun onProviderEnabled(provider: String) = Unit

    override fun onProviderDisabled(provider: String) {
        statusView.text = getString(R.string.client_waiting)
    }

    private fun startUpdates() {
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine != PackageManager.PERMISSION_GRANTED && coarse != PackageManager.PERMISSION_GRANTED) {
            statusView.text = getString(R.string.client_need_permission)
            requestPermissions(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
                REQUEST_LOCATION,
            )
            return
        }
        statusView.text = getString(R.string.client_waiting)
        val provider = when {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> LocationManager.GPS_PROVIDER
        }
        locationManager.requestLocationUpdates(provider, 1000L, 0f, this)
        locationManager.getLastKnownLocation(provider)?.let(::onLocationChanged)
    }

    companion object {
        private const val REQUEST_LOCATION = 1
    }
}
