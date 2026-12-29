package io.github.tobipeterg.brushcompanion.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.tobipeterg.brushcompanion.BrushCompanionApp
import io.github.tobipeterg.brushcompanion.ble.BleBond
import io.github.tobipeterg.brushcompanion.ble.BleWakeup
import io.github.tobipeterg.brushcompanion.ble.BrushBus
import io.github.tobipeterg.brushcompanion.ble.BrushService
import io.github.tobipeterg.brushcompanion.ble.BrushState
import io.github.tobipeterg.brushcompanion.data.BrushHead
import io.github.tobipeterg.brushcompanion.data.HabitEntry
import io.github.tobipeterg.brushcompanion.data.Habits
import io.github.tobipeterg.brushcompanion.data.Session
import io.github.tobipeterg.brushcompanion.data.SessionWeek
import io.github.tobipeterg.brushcompanion.data.sessionWeek
import io.github.tobipeterg.brushcompanion.data.weekStart
import io.github.tobipeterg.brushcompanion.data.Analytics
import io.github.tobipeterg.brushcompanion.data.BatteryForecast
import io.github.tobipeterg.brushcompanion.data.computeBatteryForecast
import io.github.tobipeterg.brushcompanion.data.Stats
import io.github.tobipeterg.brushcompanion.data.computeAnalytics
import io.github.tobipeterg.brushcompanion.data.computeStats
import io.github.tobipeterg.brushcompanion.data.logicalDate
import io.github.tobipeterg.brushcompanion.ha.HaSync
import io.github.tobipeterg.brushcompanion.ha.HomeAssistantApi
import io.github.tobipeterg.brushcompanion.ha.PairLink
import io.github.tobipeterg.brushcompanion.ha.runCatchingCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

data class HomeData(
    val sessions: List<Session>,
    val stats: Stats,
    val todayDone: Set<String>,
    val heads: List<BrushHead> = emptyList(),
    /** The user's goals and tracked habits (one source, shared with the goals screen). */
    val goals: Goals = Goals(),
)

/** User-configurable goals and tracked habits. */
data class Goals(
    val enabledHabits: Set<String> = Habits.all.toSet(),
    val dailyBrushGoal: Int = 2,
    val minSessionSeconds: Int = 120,
    val dayStartHour: Int = io.github.tobipeterg.brushcompanion.data.Prefs.DEFAULT_DAY_START_HOUR,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val sonicareApp = app as BrushCompanionApp
    private val prefs get() = sonicareApp.prefs
    private val store get() = sonicareApp.store
    private val haSync = HaSync(prefs, store)

    val brushState: StateFlow<BrushState> = BrushBus.state

    /** User-configurable goals and tracked habits. Declared before the flows that use it. */
    private val goals = MutableStateFlow(
        Goals(
            enabledHabits = prefs.enabledHabits,
            dailyBrushGoal = prefs.dailyBrushGoal,
            minSessionSeconds = prefs.minSessionSeconds,
            dayStartHour = prefs.dayStartHour,
        )
    )
    val goalsState: StateFlow<Goals> = goals.asStateFlow()

    /**
     * The current logical day. It does not necessarily start at midnight: the
     * configured day-start hour shifts it (e.g. 4 => 00:30 still counts for
     * the previous day). Re-checked every half minute, which also picks up a
     * changed setting without restarting the loop, and survives DST changes
     * because the comparison is on the resulting date, not on a fixed delay.
     */
    private val today = MutableStateFlow(logicalDate(java.time.ZonedDateTime.now(), prefs.dayStartHour))

    init {
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                val now = logicalDate(java.time.ZonedDateTime.now(), prefs.dayStartHour)
                if (now != today.value) today.value = now
            }
        }
    }

    /** Exposed for the tip of the day so the UI never reads the clock itself. */
    val currentDay: StateFlow<LocalDate> = today.asStateFlow()

    val batteryForecast: StateFlow<BatteryForecast> = combine(
        store.battery, brushState,
    ) { samples, state ->
        val forecast = computeBatteryForecast(samples)
        if (state.battery != null) {
            forecast.copy(level = state.battery, fromHistory = false)
        } else {
            forecast.copy(fromHistory = true)
        }
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000),
        BatteryForecast(null, null, null, null, 0),
    )

    /** Period the analytics screen shows, in days. */
    private val analyticsDays = MutableStateFlow(30)

    val analytics: StateFlow<Analytics> = combine(
        store.sessions, today, analyticsDays, goals,
    ) { sessions, day, days, g ->
        computeAnalytics(sessions, day, days, dayStartHour = g.dayStartHour)
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000),
        computeAnalytics(emptyList(), today.value, 30, dayStartHour = prefs.dayStartHour),
    )

    fun setAnalyticsDays(days: Int) {
        analyticsDays.value = days
    }

    /** Marks a session as ignored so it drops out of all statistics. */
    fun ignoreSession(key: String) {
        viewModelScope.launch {
            store.setSessionIgnored(key, true)
            pushSessionFlag(key)
        }
    }

    /** Brings an ignored session back into the statistics. */
    fun restoreSession(key: String) {
        viewModelScope.launch {
            store.setSessionIgnored(key, false)
            pushSessionFlag(key)
        }
    }

    /** Tells Home Assistant about the current ignored state of one session. */
    private suspend fun pushSessionFlag(key: String) {
        if (!prefs.hasHa) return
        store.sessions.value.firstOrNull { it.key == key }?.let { haSync.pushNewSessions(listOf(it)) }
    }

    val analyticsPeriod: StateFlow<Int> = analyticsDays.asStateFlow()

    /**
     * How many weeks back the analytics tab's "All sessions" list shows: 0 is
     * the current week, 1 the previous one, and so on. Reset to the current
     * week whenever that screen leaves the composition, so the list always
     * starts at "now".
     */
    private val weeksBack = MutableStateFlow(0)

    /** The week shown in the analytics tab's "All sessions" list (only that week's sessions). */
    val weekView: StateFlow<SessionWeek> = combine(
        store.sessions, today, goals, weeksBack,
    ) { sessions, day, g, back ->
        sessionWeek(sessions, day, back, dayStartHour = g.dayStartHour)
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000),
        SessionWeek(weekStart(today.value), weekStart(today.value).plusDays(6), emptyList(), false, false),
    )

    fun showNewerWeek() {
        if (weeksBack.value > 0) weeksBack.value -= 1
    }

    fun showOlderWeek() {
        if (weekView.value.hasOlder) weeksBack.value += 1
    }

    fun resetWeek() {
        weeksBack.value = 0
    }

    val homeData: StateFlow<HomeData> = combine(
        store.sessions, store.habits, store.heads, today, goals,
    ) { sessions, habits, heads, day, g ->
        val dateStr = day.toString()
        HomeData(
            sessions = sessions,
            stats = computeStats(sessions, day, dayStartHour = g.dayStartHour),
            todayDone = habits.filter { it.date == dateStr && it.done }.map { it.habit }.toSet(),
            heads = heads,
            goals = g,
        )
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000),
        HomeData(emptyList(), Stats(), emptySet(), emptyList()),
    )

    // ------------------------------------------------------------- goals

    fun setHabitEnabled(habit: String, enabled: Boolean) {
        val current = goals.value.enabledHabits.toMutableSet()
        if (enabled) current += habit else current -= habit
        prefs.enabledHabits = current
        goals.value = goals.value.copy(enabledHabits = current)
    }

    fun setDailyBrushGoal(count: Int) {
        prefs.dailyBrushGoal = count
        goals.value = goals.value.copy(dailyBrushGoal = count.coerceIn(1, 4))
    }

    fun setMinSessionSeconds(seconds: Int) {
        prefs.minSessionSeconds = seconds
        goals.value = goals.value.copy(minSessionSeconds = seconds)
    }

    fun setDayStartHour(hour: Int) {
        val h = hour.coerceIn(0, 23)
        prefs.dayStartHour = h
        goals.value = goals.value.copy(dayStartHour = h)
        // The logical day may change immediately (e.g. switching 0 -> 4 at 01:00).
        today.value = logicalDate(java.time.ZonedDateTime.now(), h)
    }

    // ------------------------------------------------------- observable prefs

    private val _paired = MutableStateFlow(prefs.hasDevice)
    val paired: StateFlow<Boolean> = _paired.asStateFlow()

    private val _deviceName = MutableStateFlow(prefs.deviceName)
    val deviceName: StateFlow<String?> = _deviceName.asStateFlow()

    private val _showHaBanner = MutableStateFlow(!prefs.haBannerDismissed && !prefs.hasHa)
    val showHaBanner: StateFlow<Boolean> = _showHaBanner.asStateFlow()

    private val _hasHa = MutableStateFlow(prefs.hasHa)
    val hasHa: StateFlow<Boolean> = _hasHa.asStateFlow()

    val haUrl: String? get() = prefs.haUrl
    val haToken: String? get() = prefs.haToken

    private val _haState = MutableStateFlow<LoadState>(LoadState.Idle)
    val haState: StateFlow<LoadState> = _haState.asStateFlow()

    /** Serializes syncs so a button tap cannot start a second one while one runs. */
    private val syncLock = Mutex()

    private val _historyState = MutableStateFlow<HistoryState>(HistoryState.Idle)
    val historyState: StateFlow<HistoryState> = _historyState.asStateFlow()

    // ------------------------------------------------------------ pairing

    fun savePairedDevice(address: String, name: String) {
        prefs.deviceAddress = address
        prefs.deviceName = name
        prefs.pairedAt = System.currentTimeMillis()
        _deviceName.value = name
        _paired.value = true
        val ctx = getApplication<Application>()
        BleWakeup.register(ctx)
    }

    fun unpair() {
        val ctx = getApplication<Application>()
        // Drop the system bond too: a pairing left behind in Bluetooth
        // settings keeps a (possibly broken) key and blocks a fresh pairing
        // on the next connect.
        prefs.deviceAddress?.let { BleBond.requestRemove(ctx, it) }
        prefs.deviceAddress = null
        prefs.deviceName = null
        _deviceName.value = null
        _paired.value = false
        val serviceIntent = Intent(ctx, BrushService::class.java)
        ctx.stopService(serviceIntent)
        BleWakeup.unregister(ctx)
        prefs.lastDeviceState = null
        BrushBus.set(BrushState())
    }

    // ------------------------------------------------------------- habits

    fun toggleHabit(habit: String) {
        val dateStr = today.value.toString()
        val currentlyDone = homeData.value.todayDone.contains(habit)
        viewModelScope.launch {
            store.setHabit(dateStr, habit, !currentlyDone)
            if (prefs.hasHa) {
                haSync.pushHabits(listOf(HabitEntry(dateStr, habit, !currentlyDone)))
            }
        }
    }

    // ----------------------------------------------------------------- HA

    /** The last pairing link the app received by deep link or QR scan. */
    private val _pairLink = MutableStateFlow<PairLink?>(null)
    val pairLink: StateFlow<PairLink?> = _pairLink.asStateFlow()

    /**
     * Set when a pairing link arrives (e.g. from the phone camera opening the
     * QR link): the UI opens the Home Assistant settings page so the result is
     * visible instead of staying silently on the home screen.
     */
    private val _openHaSettings = MutableStateFlow(false)
    val openHaSettings: StateFlow<Boolean> = _openHaSettings.asStateFlow()

    fun consumeOpenHaSettings() {
        _openHaSettings.value = false
    }

    /** Connect from a scanned or deep-linked pairing code. */
    fun saveHaFromLink(link: PairLink) {
        _pairLink.value = link
        _openHaSettings.value = true
        saveHa(link.url, link.token)
    }

    /**
     * Stores the connection after the check passed and runs a full two-way
     * sync right away, so a fresh connection never leaves Home Assistant (or
     * the app) holding only half of the data.
     */
    fun saveHa(url: String, token: String) {
        viewModelScope.launch {
            syncLock.withLock {
                _haState.value = LoadState.Loading
                val check = HomeAssistantApi(url, token).check()
                if (check.isFailure) {
                    _haState.value = LoadState.Failed(
                        FailureReason.NETWORK, check.exceptionOrNull()?.message,
                    )
                    return@withLock
                }
                prefs.haUrl = url.trimEnd('/')
                prefs.haToken = token
                prefs.haBannerDismissed = true
                _hasHa.value = true
                _showHaBanner.value = false
                _haState.value = syncResultToState(haSync.syncAll())
            }
        }
    }

    /** Re-check the stored connection without saving anything. */
    fun testHaConnection() {
        viewModelScope.launch {
            syncLock.withLock {
                _haState.value = LoadState.Loading
                _haState.value = syncResultToState(haSync.check())
            }
        }
    }

    /** Forget the HA connection; the banner can appear again. */
    fun clearHa() {
        prefs.haUrl = null
        prefs.haToken = null
        prefs.haBannerDismissed = false
        _hasHa.value = false
        _showHaBanner.value = true
        _haState.value = LoadState.Idle
    }

    fun dismissHaBanner() {
        prefs.haBannerDismissed = true
        _showHaBanner.value = false
    }

    /** Manual full sync from the settings screen: push local data, pull the rest. */
    fun syncNow() {
        viewModelScope.launch {
            syncLock.withLock {
                _haState.value = LoadState.Loading
                _haState.value = syncResultToState(haSync.syncAll())
            }
        }
    }

    /**
     * Ask the service to walk the handle's stored sessions and fetch missing
     * ones. The count is reported when the backfill has actually finished: a
     * BLE transfer of several sessions takes longer than any fixed delay, and
     * an early count would show 0 while sessions are still arriving.
     */
    fun loadHistory() {
        val requester = BrushService.backfillRequester
        if (requester == null) {
            _historyState.value = HistoryState.ServiceNotRunning
            return
        }
        val before = store.sessions.value.size
        _historyState.value = HistoryState.Loading
        viewModelScope.launch {
            runCatchingCancellable { requester() }
            _historyState.value = HistoryState.Loaded(
                (store.sessions.value.size - before).coerceAtLeast(0),
            )
        }
    }
}
