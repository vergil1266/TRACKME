package de.trackme.app.data.imports

import de.trackme.app.data.geo.Geo
import de.trackme.app.data.geo.GeoRepository
import de.trackme.app.data.prefs.SettingsRepository
import de.trackme.app.data.repo.TrackingRepository
import de.trackme.app.domain.RawFix
import de.trackme.app.domain.RecordManager
import de.trackme.app.domain.TimeUtils
import de.trackme.app.domain.VisitTracker
import de.trackme.app.location.StepStateStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

data class DemoSummary(
    val days: Int,
    val trips: Int,
    val points: Int,
    val distanceMeters: Double,
    val countries: Int,
    val cities: Int,
)

/**
 * Deterministic sample journeys so a brand-new install can explore every
 * screen (map, records, time travel, country statistics) before the first real
 * walk. It uses the exact same import + country detection path as GPX files.
 * Clearly labelled as demo data and removable with one tap.
 */
class DemoDataLoader(
    private val repository: TrackingRepository,
    private val geoRepository: GeoRepository,
    private val records: RecordManager,
    private val settings: SettingsRepository,
    private val stepState: StepStateStore,
) {
    private data class Route(
        val name: String,
        val points: List<Pair<Double, Double>>,
        val speedMps: Double,
    )

    private data class DaySpec(
        val daysAgo: Long,
        val hour: Int,
        val route: Route,
        val steps: Int = 0,
        val startAt: Long? = null,
    )

    suspend fun load(): DemoSummary = withContext(Dispatchers.IO) {
        val today = TimeUtils.todayEpochDay()
        repository.clearAllData()
        stepState.clear()

        val specs = buildSpecs(today)
        val allFixes = ArrayList<RawFix>()
        val stepsByDay = HashMap<Long, Int>()
        var trips = 0
        for (spec in specs) {
            val fixes = buildFixes(spec, today)
            if (fixes.size < 2) continue
            val result = repository.importTrack(fixes, labelPrefix = spec.route.name)
            trips += result.tripIds.size
            allFixes.addAll(fixes)
            val day = spec.startAt?.let { TimeUtils.epochDay(it) } ?: (today - spec.daysAgo)
            if (spec.steps > 0) stepsByDay[TimeUtils.startOfDay(day)] = spec.steps
        }
        for ((dayStart, steps) in stepsByDay) {
            if (steps > 0) repository.addSteps(steps, dayStart + 20 * 60 * 60_000L)
        }

        val geo = geoRepository.ensureLoaded()
        VisitTracker(repository, geo).processAll(allFixes)
        records.refreshAll(announce = false)
        settings.setDemoLoaded(true)

        val days = repository.allDays().size
        val countries = repository.allCountries().size
        val cities = repository.allPlaces().size
        val distance = repository.allDays().sumOf { it.distanceMeters }
        DemoSummary(
            days = days,
            trips = trips,
            points = allFixes.size,
            distanceMeters = distance,
            countries = countries,
            cities = cities,
        )
    }

    private fun buildSpecs(today: Long): List<DaySpec> {
        val now = System.currentTimeMillis()
        val berlin = Route("Berlin · Regierungsviertel", berlinRoute, 1.38)
        val tempelhof = Route("Berlin · Tempelhof-Runde", tempelhofRoute, 2.65)
        val potsdam = Route("Potsdam · Sanssouci", potsdamRoute, 1.42)
        val munich = Route("München · Altstadt", munichRoute, 1.34)
        val innsbruck = Route("Innsbruck · Radrunde", innsbruckRoute, 5.35)
        val zurich = Route("Zürich · Altstadt", zurichRoute, 1.33)
        val paris = Route("Paris · Seine-Runde", parisRoute, 1.31)
        val amsterdam = Route("Amsterdam · Grachten", amsterdamRoute, 1.40)
        return listOf(
            DaySpec(0, 0, berlin, steps = 12_400, startAt = now - 4 * 60 * 60_000L),
            DaySpec(0, 0, tempelhof, startAt = now - 2 * 60 * 60_000L),
            DaySpec(1, 10, potsdam, steps = 9_800),
            DaySpec(3, 11, munich, steps = 11_250),
            DaySpec(5, 10, innsbruck, steps = 7_600),
            DaySpec(7, 15, zurich, steps = 13_200),
            DaySpec(9, 9, paris, steps = 15_800),
            DaySpec(11, 14, amsterdam, steps = 8_900),
            DaySpec(13, 18, berlin, steps = 10_200),
            DaySpec(15, 9, potsdam, steps = 9_600),
        )
    }

    private fun buildFixes(spec: DaySpec, today: Long): List<RawFix> {
        val route = spec.route
        val start = spec.startAt
            ?: (TimeUtils.startOfDay(today - spec.daysAgo) + spec.hour * 60 * 60_000L)
        val fixes = ArrayList<RawFix>()
        var timestamp = start
        var pointIndex = 0
        val stepMeters = route.speedMps * 10.0
        for (i in 0 until route.points.size - 1) {
            val a = route.points[i]
            val b = route.points[i + 1]
            val segment = Geo.distanceMeters(a.first, a.second, b.first, b.second)
            if (segment < 1) continue
            val segments = (segment / stepMeters).toInt().coerceAtLeast(1)
            for (s in 0 until segments) {
                val frac = s.toDouble() / segments
                val lat = a.first + (b.first - a.first) * frac
                val lon = a.second + (b.second - a.second) * frac
                // A few metres of realistic GPS jitter, perpendicular to the path.
                val jitter = 2.2 * sin(pointIndex * 1.7)
                val dLat = jitter / 111_320.0
                val dLon = jitter / (111_320.0 * cos(Math.toRadians(lat)))
                val wobble = 1.5 * sin(pointIndex * 0.63)
                fixes.add(
                    RawFix(
                        timestamp = timestamp,
                        lat = lat + dLat + wobble / 111_320.0,
                        lon = lon + dLon,
                        accuracy = 6f + (pointIndex % 5),
                        altitude = 34.0 + 4 * sin(pointIndex * 0.1),
                        speedMps = route.speedMps,
                        provider = "demo",
                    ),
                )
                timestamp += 10_000
                pointIndex++
            }
        }
        if (route.points.size >= 2) {
            val end = route.points.last()
            fixes.add(
                RawFix(
                    timestamp = timestamp,
                    lat = end.first,
                    lon = end.second,
                    accuracy = 7f,
                    speedMps = route.speedMps,
                    provider = "demo",
                ),
            )
        }
        return fixes
    }

    private companion object {
        val berlinRoute = listOf(
            52.5163 to 13.3777,
            52.5170 to 13.3890,
            52.5186 to 13.3995,
            52.5202 to 13.4075,
            52.5219 to 13.4132,
            52.5196 to 13.4103,
            52.5158 to 13.4022,
            52.5096 to 13.3760,
            52.5163 to 13.3777,
        )
        val tempelhofRoute = listOf(
            52.4730 to 13.4025,
            52.4785 to 13.4005,
            52.4825 to 13.4050,
            52.4805 to 13.4125,
            52.4750 to 13.4110,
            52.4705 to 13.4050,
            52.4730 to 13.4025,
        )
        val potsdamRoute = listOf(
            52.4009 to 13.0590,
            52.4040 to 13.0500,
            52.4055 to 13.0400,
            52.4030 to 13.0330,
            52.4000 to 13.0280,
            52.3960 to 13.0380,
            52.3950 to 13.0520,
            52.3980 to 13.0580,
        )
        val munichRoute = listOf(
            48.1374 to 11.5755,
            48.1400 to 11.5670,
            48.1430 to 11.5590,
            48.1460 to 11.5520,
            48.1500 to 11.5480,
            48.1520 to 11.5560,
            48.1470 to 11.5660,
            48.1400 to 11.5720,
        )
        val innsbruckRoute = listOf(
            47.2685 to 11.3930,
            47.2720 to 11.3980,
            47.2760 to 11.3950,
            47.2800 to 11.3880,
            47.2780 to 11.3800,
            47.2720 to 11.3820,
            47.2660 to 11.3880,
        )
        val zurichRoute = listOf(
            47.3770 to 8.5400,
            47.3800 to 8.5350,
            47.3825 to 8.5290,
            47.3800 to 8.5240,
            47.3760 to 8.5280,
            47.3730 to 8.5350,
            47.3740 to 8.5400,
        )
        val parisRoute = listOf(
            48.8580 to 2.2940,
            48.8600 to 2.3020,
            48.8620 to 2.3100,
            48.8640 to 2.3180,
            48.8620 to 2.3260,
            48.8580 to 2.3300,
            48.8540 to 2.3220,
            48.8550 to 2.3100,
            48.8570 to 2.3000,
        )
        val amsterdamRoute = listOf(
            52.3730 to 4.8920,
            52.3750 to 4.8970,
            52.3780 to 4.9000,
            52.3800 to 4.8950,
            52.3780 to 4.8880,
            52.3740 to 4.8850,
        )
    }
}
