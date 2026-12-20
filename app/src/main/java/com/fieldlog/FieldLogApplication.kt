package com.fieldlog

import android.app.Application
import com.fieldlog.data.local.FieldLogDatabase
import com.fieldlog.data.local.VisitPhotoStorage
import com.fieldlog.data.model.SignalMode
import com.fieldlog.data.repository.VisitRepository
import com.fieldlog.data.sync.AndroidConnectivityMonitor
import com.fieldlog.data.sync.RoomVisitStore
import com.fieldlog.data.sync.SimulatedVisitSyncEndpoint
import com.fieldlog.data.sync.VisitSyncEngine
import kotlinx.coroutines.flow.MutableStateFlow

class AppContainer(application: Application) {
    val database: FieldLogDatabase = FieldLogDatabase.create(application)
    val photoStorage: VisitPhotoStorage = VisitPhotoStorage(application)
    val connectivityMonitor = AndroidConnectivityMonitor(application)

    private val signalModeState = MutableStateFlow(SignalMode.ONLINE)
    private val visitStore = RoomVisitStore(database.visitDao())
    private val syncEndpoint = SimulatedVisitSyncEndpoint(
        signalModeFlow = signalModeState,
        deviceOnlineFlow = connectivityMonitor.isDeviceOnline,
    )
    val syncEngine = VisitSyncEngine(
        store = visitStore,
        endpoint = syncEndpoint,
    )
    val visitRepository = VisitRepository(
        store = visitStore,
        syncEngine = syncEngine,
        connectivityMonitor = connectivityMonitor,
        photoStorage = photoStorage,
        signalModeState = signalModeState,
        context = application,
    )
}

class FieldLogApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
