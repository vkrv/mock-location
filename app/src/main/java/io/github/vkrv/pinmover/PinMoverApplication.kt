package io.github.vkrv.pinmover

import android.app.Application
import android.util.Log
import io.github.vkrv.pinmover.data.PlacesDatabase
import io.github.vkrv.pinmover.data.PlacesRepository
import io.github.vkrv.pinmover.data.RoutesDatabase
import io.github.vkrv.pinmover.data.RoutesRepository
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.engine.MockEngineStore
import io.github.vkrv.pinmover.engine.SessionRestorer
import io.github.vkrv.pinmover.map.MapHttp
import io.github.vkrv.pinmover.overlay.OverlayDump
import io.github.vkrv.pinmover.settings.AppearanceStore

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
        OverlayDump.clear(this)
        MapHttp.install(this)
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
