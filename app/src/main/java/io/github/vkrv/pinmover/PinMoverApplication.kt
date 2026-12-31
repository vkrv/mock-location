package io.github.vkrv.pinmover

import android.app.Application
import android.util.Log
import io.github.vkrv.pinmover.data.PlacesDatabase
import io.github.vkrv.pinmover.data.PlacesRepository
import io.github.vkrv.pinmover.data.RoutesDatabase
import io.github.vkrv.pinmover.data.RoutesRepository
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.engine.MockEngineStore
import io.github.vkrv.pinmover.engine.MockLocationEngine
import io.github.vkrv.pinmover.engine.MockSessionStore
import io.github.vkrv.pinmover.map.MapHttp
import io.github.vkrv.pinmover.overlay.OverlayDump

/**
 * On a cold start that is not already running a session, clear leftover test
 * providers and fused mock mode so the real location returns. The user must
 * start mocking again; step 8 owns restore-after-death UX.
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
        val session = MockSessionStore(this)
        if (MockEngineStore.current() is MockEngineStatus.Running ||
            MockEngineStore.current() is MockEngineStatus.Starting
        ) {
            return
        }
        try {
            MockLocationEngine(this).stop()
            if (session.wasActive()) {
                Log.i(TAG, "Cleared leftover mock providers after process death")
            }
        } catch (error: Exception) {
            Log.w(TAG, "Could not clear leftover mock providers", error)
        } finally {
            session.clear()
        }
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
