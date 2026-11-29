package org.sparcs.soap.app.domain.helpers

import android.content.Context
import org.sparcs.soap.app.domain.models.otl.Semester

/**
 * The app's timetable choices, independent of widget and watch preferences: the semester last
 * viewed with its timetable, and, for every semester, the timetable last chosen there.
 */
class TimetableSelectionStore(context: Context) {
    private val preferences = context.getSharedPreferences("timetable_selection", Context.MODE_PRIVATE)

    data class Selection(val semesterID: String, val timetableID: Int?)

    init { migrate() }

    /** The semester last viewed and the timetable shown there. */
    val selection: Selection?
        get() = runCatching {
            val semesterID = preferences.getString(LAST_SEMESTER_KEY, null) ?: return null
            val timetableID = preferences.getInt(LAST_TIMETABLE_KEY, ACADEMIC).takeIf { it >= 0 }
            Selection(semesterID, timetableID)
        }.getOrNull()

    /**
     * The timetable last chosen in the semester with [semesterID], or `null` for the Academic
     * Timetable, which is also what a semester without a saved choice shows.
     */
    fun timetableID(semesterID: String): Int? = runCatching {
        preferences.getInt(semesterKey(semesterID), ACADEMIC).takeIf { it >= 0 }
    }.getOrNull()

    /** Remembers [timetableID] (`null` for the Academic Timetable) as [semester]'s choice and as the last selection. */
    fun save(semester: Semester, timetableID: Int?) {
        preferences.edit()
            .putString(LAST_SEMESTER_KEY, semester.id)
            .putInt(LAST_TIMETABLE_KEY, timetableID ?: ACADEMIC)
            .putInt(semesterKey(semester.id), timetableID ?: ACADEMIC)
            .apply()
    }

    fun clear() = preferences.edit().clear().apply()

    /** Builds before per-semester memory saved one selection; it becomes its semester's choice. */
    private fun migrate() {
        if (preferences.getBoolean(MIGRATED_KEY, false)) return
        val editor = preferences.edit().putBoolean(MIGRATED_KEY, true)
        selection?.let { saved ->
            if (!preferences.contains(semesterKey(saved.semesterID))) {
                editor.putInt(semesterKey(saved.semesterID), saved.timetableID ?: ACADEMIC)
            }
        }
        editor.apply()
    }

    private fun semesterKey(semesterID: String) = "$SEMESTER_TIMETABLE_PREFIX$semesterID"

    private companion object {
        const val ACADEMIC = -1
        const val LAST_SEMESTER_KEY = "semester_id"
        const val LAST_TIMETABLE_KEY = "timetable_id"
        const val SEMESTER_TIMETABLE_PREFIX = "timetable_for_"
        const val MIGRATED_KEY = "per_semester_migrated"
    }
}
