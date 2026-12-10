package de.trackme.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.trackme.app.TrackMeApp
import de.trackme.app.data.db.DaySummary
import de.trackme.app.data.db.PersonalRecord
import de.trackme.app.data.db.PlaceVisit
import de.trackme.app.data.db.TrackPoint
import de.trackme.app.data.db.Trip
import de.trackme.app.data.db.VisitedCountry
import de.trackme.app.data.export.ExportResult
import de.trackme.app.data.geo.GeoData
import de.trackme.app.data.imports.DemoSummary
import de.trackme.app.data.imports.ImportSummary
import de.trackme.app.data.prefs.AppSettings
import de.trackme.app.domain.TimeUtils
import de.trackme.app.location.LiveTracking
import de.trackme.app.location.Permissions
import de.trackme.app.location.TrackingController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppTotals(
    val distanceMeters: Double = 0.0,
    val steps: Int = 0,
    val movingMillis: Long = 0,
    val maxSpeedMps: Double = 0.0,
    val trips: Int = 0,
    val countries: Int = 0,
    val recordCount: Int = 0,
    val activeDays: Int = 0,
    val places: Int = 0,
)

data class DayDetailData(
    val summary: DaySummary?,
    val trips: List<Trip>,
    val points: List<TrackPoint>,
    val countries: List<String> = emptyList(),
    val places: List<String> = emptyList(),
)

enum class ExportFormat { JSON, GPX }

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as TrackMeApp).container
    private val repository = container.repository

    val settings: StateFlow<AppSettings?> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _today = MutableStateFlow(TimeUtils.todayEpochDay())
    val today: StateFlow<Long> = _today

    val todaySummary: StateFlow<DaySummary?> = _today
        .flatMapLatest { repository.observeDay(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val days: StateFlow<List<DaySummary>> = repository.observeDays()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trips: StateFlow<List<Trip>> = repository.observeTrips()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val countries: StateFlow<List<VisitedCountry>> = repository.observeCountries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val places: StateFlow<List<PlaceVisit>> = repository.observePlaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val records: StateFlow<List<PersonalRecord>> = repository.observeCurrentRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recordHistory: StateFlow<List<PersonalRecord>> = repository.observeRecordHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val geo: StateFlow<GeoData?> = container.geo.data

    val pointCount: StateFlow<Long> = repository.observePointCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val live = LiveTracking.state

    val visitedIsos: StateFlow<Set<String>> = countries
        .map { list -> list.map { it.iso2 }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val totals: StateFlow<AppTotals> = combine(days, trips, countries, records, places) { d, t, c, r, p ->
        AppTotals(
            distanceMeters = d.sumOf { it.distanceMeters },
            steps = d.sumOf { it.steps },
            movingMillis = d.sumOf { it.movingMillis },
            maxSpeedMps = d.maxOfOrNull { it.maxSpeedMps } ?: 0.0,
            trips = t.count { it.distanceMeters > 20 },
            countries = c.size,
            recordCount = r.size,
            activeDays = d.count { it.distanceMeters > 10 || it.steps > 100 },
            places = p.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppTotals())

    private val _busy = MutableStateFlow<String?>(null)
    val busy: StateFlow<String?> = _busy

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _newRecord = MutableStateFlow<PersonalRecord?>(null)
    val newRecord: StateFlow<PersonalRecord?> = _newRecord

    private val _lastExport = MutableStateFlow<ExportResult?>(null)
    val lastExport: StateFlow<ExportResult?> = _lastExport

    init {
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                val day = TimeUtils.todayEpochDay()
                if (_today.value != day) _today.value = day
            }
        }
        viewModelScope.launch {
            container.geo.ensureLoaded()
            withContext(Dispatchers.IO) { container.records.refreshAll(announce = false) }
        }
        viewModelScope.launch {
            container.records.newRecords.collect { _newRecord.value = it }
        }
    }

    fun consumeRecord() {
        _newRecord.value = null
    }

    fun message(text: String) {
        _messages.tryEmit(text)
    }

    fun startTracking() {
        val context = getApplication<Application>()
        if (!Permissions.hasFineLocation(context)) {
            message("Standortberechtigung fehlt – bitte in den Einstellungen erteilen.")
            return
        }
        container.settings.let { settings ->
            viewModelScope.launch { settings.setTrackingEnabled(true) }
        }
        TrackingController.start(context)
    }

    fun stopTracking() {
        TrackingController.stop(getApplication())
    }

    fun restartTracking() {
        TrackingController.restart(getApplication())
    }

    fun setOnboardingDone(done: Boolean) {
        viewModelScope.launch { container.settings.setOnboardingDone(done) }
    }

    fun setStepGoal(goal: Int) {
        viewModelScope.launch { container.settings.setStepGoal(goal) }
    }

    fun setAdaptiveBattery(enabled: Boolean) {
        viewModelScope.launch { container.settings.setAdaptiveBattery(enabled) }
    }

    fun setMaxAccuracy(meters: Int) {
        viewModelScope.launch { container.settings.setMaxAccuracy(meters) }
    }

    fun setLanguage(language: String) {
        viewModelScope.launch { container.settings.setLanguage(language) }
    }

    fun setBackgroundAsked() {
        viewModelScope.launch { container.settings.setBackgroundAsked(true) }
    }

    fun refreshRecords() {
        viewModelScope.launch(Dispatchers.IO) {
            container.records.refreshAll(announce = true)
            message("Rekorde geprüft")
        }
    }

    fun loadDemo(onDone: (Result<DemoSummary>) -> Unit) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            if (LiveTracking.state.value.tracking) {
                TrackingController.stop(context)
                delay(1500)
            }
            _busy.value = "Demodaten werden erzeugt …"
            val result = runCatching { container.demo.load() }
            _busy.value = null
            result.onSuccess { _today.value = TimeUtils.todayEpochDay() }
            onDone(result)
        }
    }

    fun importGpx(uri: Uri, onDone: (Result<ImportSummary>) -> Unit) {
        viewModelScope.launch {
            _busy.value = "GPX wird importiert …"
            val result = runCatching { container.gpxImporter.import(uri) }
            _busy.value = null
            result.onSuccess { _today.value = TimeUtils.todayEpochDay() }
            onDone(result)
        }
    }

    fun export(format: ExportFormat, share: Boolean, onDone: (Result<ExportResult>) -> Unit) {
        viewModelScope.launch {
            _busy.value = "Export wird geschrieben …"
            val result = runCatching {
                if (format == ExportFormat.JSON) container.exporter.exportJson() else container.exporter.exportGpx()
            }
            _busy.value = null
            result.onSuccess { export ->
                _lastExport.value = export
                container.settings.setLastExportAt(System.currentTimeMillis())
                if (share) {
                    runCatching { container.exporter.share(export) }
                        .onFailure { message("Teilen nicht möglich – Datei liegt in ${export.file.absolutePath}") }
                } else {
                    message("Gespeichert: ${export.file.name} (${container.exporter.fileSize(export)})")
                }
            }
            onDone(result)
        }
    }

    fun deleteEverything(onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _busy.value = "Alle Daten werden gelöscht …"
            if (LiveTracking.state.value.tracking) {
                TrackingController.stop(getApplication())
                delay(800)
            }
            val result = runCatching {
                repository.clearAllData()
                container.settings.setDemoLoaded(false)
                container.settings.setStepBaseline(-1, 0)
                container.geo.let { }
                withContext(Dispatchers.IO) { container.records.refreshAll(announce = false) }
                Unit
            }
            _busy.value = null
            _today.value = TimeUtils.todayEpochDay()
            onDone(result)
        }
    }

    suspend fun dayDetail(epochDay: Long): DayDetailData = withContext(Dispatchers.IO) {
        val from = TimeUtils.startOfDay(epochDay)
        val to = TimeUtils.endOfDay(epochDay)
        val tripsForDay = repository.allTrips().filter { it.startedAt in from..to }
        val points = repository.allPointsBetween(from, to)
        val summary = repository.rawDay(epochDay)
        val placeNames = container.repository.allPlaces()
            .filter { it.epochDay == epochDay }
            .map { it.name }
        DayDetailData(summary, tripsForDay, points, emptyList(), placeNames)
    }

    suspend fun timeTravelPoints(epochDay: Long): List<TrackPoint> = withContext(Dispatchers.IO) {
        repository.allPointsBetween(TimeUtils.startOfDay(epochDay), TimeUtils.endOfDay(epochDay))
    }

    suspend fun getDaySummary(epochDay: Long): DaySummary? = withContext(Dispatchers.IO) {
        repository.rawDay(epochDay)
    }
}
