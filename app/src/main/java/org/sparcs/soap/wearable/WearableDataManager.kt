package org.sparcs.soap.wearable

import android.content.Context
import androidx.core.content.edit
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.sparcs.soap.app.domain.helpers.TimetableSelectionStore
import org.sparcs.soap.app.domain.helpers.TimetableThemeStore
import org.sparcs.soap.app.domain.models.otl.CreditSummarySnapshot
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.Timetable
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WearableDataManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        private const val TIMETABLE_PATH = "/timetable/current"
        private const val TIMETABLE_KEY = "timetable_json"
        private const val SEMESTER_KEY = "semester_json"
        private const val LAST_SENT_PREFS = "wearable_last_sent"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val lastSent = context.getSharedPreferences(LAST_SENT_PREFS, Context.MODE_PRIVATE)

    fun pushToWatchIfSelected(
        timetable: Timetable,
        semester: Semester? = null,
        timetableID: Int? = null,
        currentSemester: Semester? = null
    ) {
        if (isWatchTimetable(TimetableSelectionStore(context), semester, timetableID, currentSemester)) {
            sendTimetableToWatch(timetable, semester)
        }
    }

    fun sendTimetableToWatch(timetable: Timetable, semester: Semester? = null) {
        val watchModel = timetable.toWatchModel(TimetableThemeStore.selectedTheme(context))
        val semesterJson = semester?.let { json.encodeToString(it.toWatchModel(context)) }
        send(json.encodeToString(watchModel), semesterJson)
    }

    /**
     * Re-sends the last payload recolored with the selected theme. The watch cannot read the phone's
     * theme, so a theme change has to be pushed; refetching the timetable is not needed for that.
     */
    fun resendWithCurrentTheme() {
        val stored = lastSent.getString(TIMETABLE_KEY, null) ?: return
        val recolored = runCatching {
            json.decodeFromString<WatchTimetable>(stored).themed(TimetableThemeStore.selectedTheme(context))
        }.getOrElse {
            Timber.e(it, "Failed to recolor the stored watch timetable")
            return
        }
        send(json.encodeToString(recolored), lastSent.getString(SEMESTER_KEY, null))
    }

    fun updateCurrentSemester(semester: Semester) {
        val request = PutDataMapRequest.create("/semester/current").apply {
            dataMap.putString("semester_json", json.encodeToString(semester.toWatchModel(context)))
            dataMap.putLong("timestamp", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context).putDataItem(request)
            .addOnFailureListener { Timber.e(it, "Failed to send current semester to watch") }
    }

    suspend fun updateCreditSummary(snapshot: CreditSummarySnapshot?) {
        val request = PutDataMapRequest.create("/credits/summary").apply {
            dataMap.putString("credit_summary_json", snapshot?.let { json.encodeToString(it) } ?: "")
            dataMap.putLong("timestamp", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context).putDataItem(request).await()
    }

    private fun send(timetableJson: String, semesterJson: String?) {
        lastSent.edit {
            putString(TIMETABLE_KEY, timetableJson)
            if (semesterJson != null) putString(SEMESTER_KEY, semesterJson)
        }

        val putDataMapReq = PutDataMapRequest.create(TIMETABLE_PATH)
        putDataMapReq.dataMap.putString(TIMETABLE_KEY, timetableJson)
        if (semesterJson != null) putDataMapReq.dataMap.putString(SEMESTER_KEY, semesterJson)
        putDataMapReq.dataMap.putLong("timestamp", System.currentTimeMillis())

        val putDataReq = putDataMapReq.asPutDataRequest()
        putDataReq.setUrgent()

        val dataClient = Wearable.getDataClient(context)
        dataClient.putDataItem(putDataReq)
            .addOnSuccessListener {
                Timber.d("Successfully sent timetable to watch")
            }
            .addOnFailureListener { e ->
                Timber.e(e, "Failed to send timetable to watch")
            }
    }
}

private fun Semester.toWatchModel(context: Context): WatchSemester {
    val label = runCatching {
        "$year ${context.getString(semesterType.rawValue)}"
    }.getOrElse {
        "$year ${semesterType.name}"
    }
    return WatchSemester(
        name = label,
        beginDateMillis = beginDate.time,
        endDateMillis = endDate.time
    )
}

/**
 * Whether a table is the one the watch shows: the current semester's remembered choice, or, before
 * the current semester is known, the choice in the semester last viewed. [timetableID] names a user
 * timetable; without it the table is [semester]'s Academic Timetable.
 */
internal fun isWatchTimetable(
    store: TimetableSelectionStore,
    semester: Semester?,
    timetableID: Int?,
    currentSemester: Semester?,
): Boolean {
    val semesterID = currentSemester?.id ?: store.selection?.semesterID ?: return false
    val choice = store.timetableID(semesterID)
    return if (timetableID != null) choice == timetableID else choice == null && semester?.id == semesterID
}
