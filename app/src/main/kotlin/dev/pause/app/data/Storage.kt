package dev.pause.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import dev.pause.app.*
import kotlinx.coroutines.flow.first
import java.time.LocalDate

@Entity(tableName = "days")
data class DailyRow(
    @PrimaryKey val date: Long,
    @Embedded val day: Day,
    val observedSeconds: Int,
    val sourceMask: Int,
    val previousCorrection: Int?,
    val reminded: Boolean,
) {
    fun record() = Record(day, observedSeconds, sourceMask, previousCorrection, reminded)
}

@Dao
interface Days {
    @Query("SELECT * FROM days ORDER BY date") suspend fun all(): List<DailyRow>
    @Upsert suspend fun put(row: DailyRow)
    @Query("DELETE FROM days") suspend fun clear()
}

@Database(entities = [DailyRow::class], version = 1)
abstract class PauseDatabase : RoomDatabase() {
    abstract fun days(): Days
}

private val Context.preferences by preferencesDataStore("settings")

class Storage(private val context: Context) {
    private val days = Room.databaseBuilder(context, PauseDatabase::class.java, "history.db").build().days()
    private val flags = context.preferences

    suspend fun history() = days.all().associate { LocalDate.ofEpochDay(it.date) to it.record() }
    suspend fun persist(date: LocalDate, r: Record) = days.put(DailyRow(date.toEpochDay(),
        r.day, r.observedSeconds, r.sourceMask, r.previousCorrection, r.reminded))

    suspend fun erase() {
        // Revoke processing first. Finish a pending wipe after a process restart.
        flags.edit { it.clear(); it[booleanPreferencesKey("erase")] = true }
        days.clear()
        flags.edit { it.clear() }
    }

    suspend fun load(): Counter {
        val p = flags.data.first()
        fun flag(name: String) = p[booleanPreferencesKey(name)] ?: false
        fun number(name: String, default: Int) = p[intPreferencesKey(name)] ?: default
        if (flag("erase")) { erase(); return Counter() }
        val chosen = sources(number("sources", Counter().sources.mask()))
        return Counter(
            sources = chosen,
            tracking = flag("tracking") && flag("consent"),
            setup = flag("setup"), consent = flag("consent"), reducedMotion = flag("motion"),
            approved = sources(number("approved", 0)).intersect(chosen) - Source.Chrome,
            badge = Badge(Corner.entries.getOrNull(number("corner", 1)) ?: Corner.TopRight,
                number("size", 16).coerceIn(12, 24), number("opacity", 90).coerceIn(40, 100)),
            limits = Limits(
                mode = Mode.entries.getOrNull(number("mode", 0)) ?: Mode.Count,
                goal = number("goal", 20).coerceIn(0, 10000),
                breakMinutes = number("break", 0).coerceIn(0, 120),
                quiet = flag("quiet"), start = number("start", 1320).coerceIn(0, 1439),
                end = number("end", 420).coerceIn(0, 1439)
            )
        )
    }

    suspend fun save(c: Counter) {
        flags.edit { p ->
            fun flag(name: String, v: Boolean) { p[booleanPreferencesKey(name)] = v }
            fun number(name: String, v: Int) { p[intPreferencesKey(name)] = v }
            flag("setup", c.setup)
            flag("consent", c.consent)
            flag("tracking", c.tracking)
            flag("motion", c.reducedMotion)
            number("approved", c.approved.mask())
            number("sources", c.sources.mask())
            number("corner", c.badge.corner.ordinal)
            number("size", c.badge.size)
            number("opacity", c.badge.opacity)
            number("mode", c.limits.mode.ordinal)
            number("goal", c.limits.goal)
            number("break", c.limits.breakMinutes)
            flag("quiet", c.limits.quiet)
            number("start", c.limits.start)
            number("end", c.limits.end)
        }
    }
}
