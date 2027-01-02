package com.rzr2.pinmover

import android.app.Application
import android.os.StrictMode
import android.util.Log
import com.rzr2.pinmover.data.PlacesDatabase
import com.rzr2.pinmover.data.PlacesRepository
import com.rzr2.pinmover.data.RoutesDatabase
import com.rzr2.pinmover.data.RoutesRepository
import com.rzr2.pinmover.engine.MockEngineStatus
import com.rzr2.pinmover.engine.MockEngineStore
import com.rzr2.pinmover.engine.SessionRestorer
import com.rzr2.pinmover.overlay.OverlayDump
import com.rzr2.pinmover.settings.AppearanceStore

/**
 * On process start, read the persisted session. Idle launches still clear
 * leftover test providers. A live session waits for a visible activity or a
 * sticky service restart so mocking can resume, or so cleanup can restore
 * the real location if resume is not legal.
 */
class PinMoverApplication : Application() {
    lateinit var placesRepository: PlacesRepository
        private set

    lateinit var routesRepository: RoutesRepository
        private set

    @Volatile
    private var boundPlacesDatabase: PlacesDatabase? = null

    @Volatile
    private var boundRoutesDatabase: RoutesDatabase? = null

    fun bindPlacesDatabase() {
        val database = PlacesDatabase.get(this)
        if (!::placesRepository.isInitialized || boundPlacesDatabase !== database) {
            placesRepository = PlacesRepository(database.placesDao())
            boundPlacesDatabase = database
        }
    }

    fun bindRoutesDatabase() {
        val database = RoutesDatabase.get(this)
        if (!::routesRepository.isInitialized || boundRoutesDatabase !== database) {
            routesRepository = RoutesRepository(database.routesDao())
            boundRoutesDatabase = database
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            enableDebugStrictMode()
        }
        OverlayDump.clear(this)
        bindPlacesDatabase()
        bindRoutesDatabase()
        AppearanceStore.bind(this)
        if (MockEngineStore.current() is MockEngineStatus.Running ||
            MockEngineStore.current() is MockEngineStatus.Starting
        ) {
            return
        }
        SessionRestorer.onProcessStart(this)
        Log.i(TAG, "Session restore policy applied on process start")
    }

    private fun enableDebugStrictMode() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .detectCustomSlowCalls()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectLeakedSqlLiteObjects()
                .detectLeakedClosableObjects()
                .detectLeakedRegistrationObjects()
                .detectActivityLeaks()
                .penaltyLog()
                .build(),
        )
    }

    companion object {
        private const val TAG = "PinMoverApp"

        fun repository(context: android.content.Context): PlacesRepository {
            val app = context.applicationContext
            if (app is PinMoverApplication) {
                app.bindPlacesDatabase()
                return app.placesRepository
            }
            return PlacesRepository(PlacesDatabase.get(app).placesDao())
        }

        fun routes(context: android.content.Context): RoutesRepository {
            val app = context.applicationContext
            if (app is PinMoverApplication) {
                app.bindRoutesDatabase()
                return app.routesRepository
            }
            return RoutesRepository(RoutesDatabase.get(app).routesDao())
        }
    }
}
