package com.fieldlog

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fieldlog.data.local.FieldLogDatabase
import com.fieldlog.data.local.VisitPhotoStorage
import com.fieldlog.data.model.DayBoundsCalculator
import com.fieldlog.data.model.SignalMode
import com.fieldlog.data.model.SyncStatus
import com.fieldlog.data.model.Visit
import com.fieldlog.data.model.VisitOutcome
import com.fieldlog.data.repository.VisitRepository
import com.fieldlog.data.sync.ConnectivityMonitor
import com.fieldlog.data.sync.RetryPolicy
import com.fieldlog.data.sync.RoomVisitStore
import com.fieldlog.data.sync.SimulatedVisitSyncEndpoint
import com.fieldlog.data.sync.VisitSyncEngine
import com.fieldlog.ui.FieldLogViewModel
import com.fieldlog.ui.theme.FieldLogTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FieldLogPersistenceAndUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: FieldLogDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FieldLogDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `room store persists today visits filters older days and resets stuck syncing rows`() = runBlocking {
        val store = RoomVisitStore(database.visitDao())
        val now = System.currentTimeMillis()
        val bounds = DayBoundsCalculator.forTimestamp(now)

        val yesterdayVisit = Visit(
            id = "yesterday-1",
            shopName = "Old Shop",
            outcome = VisitOutcome.SHOP_CLOSED,
            visitedAtMillis = bounds.startMillis - 60_000L,
            syncStatus = SyncStatus.SYNCED,
        )
        val todayStuckVisit = Visit(
            id = "today-1",
            shopName = "Sunita General Store",
            outcome = VisitOutcome.ORDER_PLACED,
            note = "Ordered 4 cases",
            visitedAtMillis = now,
            syncStatus = SyncStatus.SYNCING,
        )

        store.insert(yesterdayVisit)
        store.insert(todayStuckVisit)

        val todays = store.observeVisitsBetween(bounds.startMillis, bounds.endMillis).first()
        assertEquals(1, todays.size)
        assertEquals("Sunita General Store", todays.first().shopName)

        val resetCount = store.resetStuckSyncingToPending()
        assertEquals(1, resetCount)
        assertEquals(SyncStatus.PENDING, store.getById("today-1")?.syncStatus)
    }

    @Test
    fun `logging a visit offline queues locally and syncs automatically when signal returns`() {
        val store = RoomVisitStore(database.visitDao())
        val signalMode = MutableStateFlow(SignalMode.OFFLINE)
        val deviceOnline = MutableStateFlow(true)
        val fakeMonitor = object : ConnectivityMonitor {
            override val isDeviceOnline: StateFlow<Boolean> = deviceOnline
        }
        val endpoint = SimulatedVisitSyncEndpoint(
            signalModeFlow = signalMode,
            deviceOnlineFlow = deviceOnline,
            latencyMillis = 0L,
        )
        val engine = VisitSyncEngine(
            store = store,
            endpoint = endpoint,
            retryPolicy = RetryPolicy(maxAttemptsPerPass = 2, initialBackoffMillis = 0L),
            delayFn = {},
        )
        val repository = VisitRepository(
            store = store,
            syncEngine = engine,
            connectivityMonitor = fakeMonitor,
            photoStorage = VisitPhotoStorage(context),
            signalModeState = signalMode,
            appScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
        val viewModel = FieldLogViewModel(
            repository = repository,
            photoStorage = VisitPhotoStorage(context),
        )

        composeTestRule.setContent {
            FieldLogTheme {
                FieldLogApp(viewModel = viewModel)
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("empty_visits_state").assertIsDisplayed()

        // Navigate to Log Visit screen
        composeTestRule.onNodeWithTag("log_visit_fab").performClick()
        composeTestRule.waitForIdle()

        // Validation prevents empty shop name
        composeTestRule.onNodeWithTag("save_visit_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shop_name_error_text", useUnmergedTree = true)
            .assertIsDisplayed()

        // Fill form and save while offline
        composeTestRule.onNodeWithTag("shop_name_input").performTextInput("Asha Corner Store")
        composeTestRule.onNodeWithTag("outcome_restock_needed").performClick()
        composeTestRule.onNodeWithTag("visit_note_input").performTextInput("Needs 2 boxes Monday")
        composeTestRule.onNodeWithTag("save_visit_button").performClick()

        // Back on Today's Visits: wait for Room emission showing visit saved locally as Queued locally
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule
                .onAllNodes(androidx.compose.ui.test.hasText("Asha Corner Store"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithText("Asha Corner Store").assertIsDisplayed()
        composeTestRule.onNodeWithText("Queued locally").assertIsDisplayed()

        // Signal returns -> auto-syncs to Synced
        composeTestRule.onNodeWithTag("signal_mode_online").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule
                .onAllNodes(androidx.compose.ui.test.hasText("1/1 synced"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithText("1/1 synced").assertIsDisplayed()
    }

    @Test
    fun `restarting repository while offline preserves queued visits and photo path without failing them`() = runBlocking {
        val store = RoomVisitStore(database.visitDao())
        val deviceOnline = MutableStateFlow(true)
        val fakeMonitor = object : ConnectivityMonitor {
            override val isDeviceOnline: StateFlow<Boolean> = deviceOnline
        }

        // Session 1: switch offline and log a visit with a photo path
        val session1Signal = MutableStateFlow(SignalMode.ONLINE)
        val session1Endpoint = SimulatedVisitSyncEndpoint(
            signalModeFlow = session1Signal,
            deviceOnlineFlow = deviceOnline,
            latencyMillis = 0L,
        )
        val session1Repo = VisitRepository(
            store = store,
            syncEngine = VisitSyncEngine(store, session1Endpoint, delayFn = {}),
            connectivityMonitor = fakeMonitor,
            photoStorage = VisitPhotoStorage(context),
            signalModeState = session1Signal,
            appScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            context = context,
        )
        session1Repo.setSignalMode(SignalMode.OFFLINE)
        val logged = session1Repo.logVisit(
            shopName = "Valley Hardware",
            outcome = VisitOutcome.ORDER_PLACED,
            note = "Left invoice with owner",
            photoPath = "/data/user/0/app/files/visit_photos/shop_front.jpg",
        )

        // Session 2 (simulated cold restart): starts with default ONLINE state before reading prefs
        val session2Signal = MutableStateFlow(SignalMode.ONLINE)
        val session2Endpoint = SimulatedVisitSyncEndpoint(
            signalModeFlow = session2Signal,
            deviceOnlineFlow = deviceOnline,
            latencyMillis = 0L,
        )
        val session2Repo = VisitRepository(
            store = store,
            syncEngine = VisitSyncEngine(store, session2Endpoint, delayFn = {}),
            connectivityMonitor = fakeMonitor,
            photoStorage = VisitPhotoStorage(context),
            signalModeState = session2Signal,
            appScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            context = context,
        )

        val persisted = store.getById(logged.id)
        assertEquals(SignalMode.OFFLINE, session2Repo.signalMode.value)
        assertEquals(SyncStatus.PENDING, persisted?.syncStatus)
        assertEquals(0, persisted?.syncAttempts)
        assertEquals("/data/user/0/app/files/visit_photos/shop_front.jpg", persisted?.photoPath)
    }

    @Test
    fun `switching from flaky mode to online automatically retries failed visits`() = runBlocking {
        val store = RoomVisitStore(database.visitDao())
        val signalMode = MutableStateFlow(SignalMode.FLAKY)
        val deviceOnline = MutableStateFlow(true)
        val fakeMonitor = object : ConnectivityMonitor {
            override val isDeviceOnline: StateFlow<Boolean> = deviceOnline
        }
        val alwaysDropWhenFlaky = SimulatedVisitSyncEndpoint(
            signalModeFlow = signalMode,
            deviceOnlineFlow = deviceOnline,
            latencyMillis = 0L,
            flakyFailureRate = 1.0,
        )
        val engine = VisitSyncEngine(
            store = store,
            endpoint = alwaysDropWhenFlaky,
            retryPolicy = RetryPolicy(maxAttemptsPerPass = 2, initialBackoffMillis = 0L),
            delayFn = {},
        )
        val repo = VisitRepository(
            store = store,
            syncEngine = engine,
            connectivityMonitor = fakeMonitor,
            photoStorage = VisitPhotoStorage(context),
            signalModeState = signalMode,
            appScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )

        val visit = repo.logVisit(
            shopName = "Bazaar Pharmacy",
            outcome = VisitOutcome.FOLLOW_UP,
            note = "Call back Friday",
            photoPath = null,
        )
        val failedVisit = kotlinx.coroutines.withTimeout(5_000L) {
            store.observeAllVisits()
                .first { list -> list.firstOrNull { it.id == visit.id }?.syncStatus == SyncStatus.FAILED }
                .first { it.id == visit.id }
        }
        assertEquals(SyncStatus.FAILED, failedVisit.syncStatus)
        assertEquals(2, failedVisit.syncAttempts)

        repo.setSignalMode(SignalMode.ONLINE)

        val recovered = kotlinx.coroutines.withTimeout(5_000L) {
            store.observeAllVisits()
                .first { list -> list.firstOrNull { it.id == visit.id }?.syncStatus == SyncStatus.SYNCED }
                .first { it.id == visit.id }
        }
        assertEquals(SyncStatus.SYNCED, recovered.syncStatus)
        assertEquals(3, recovered.syncAttempts)
    }
}
