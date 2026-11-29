package org.sparcs.soap.app.domain.repositories.otl

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.error.NetworkError
import org.sparcs.soap.app.domain.models.otl.ActivityConflictException
import org.sparcs.soap.app.domain.models.otl.ActivityDraft
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableCreation
import org.sparcs.soap.app.domain.models.otl.TimetableItemChange
import org.sparcs.soap.app.domain.models.otl.TimetableSharing
import org.sparcs.soap.app.domain.models.otl.TimetableSummary
import org.sparcs.soap.app.networking.requestDTO.otl.TimetableItemsRequestDTO
import org.sparcs.soap.app.networking.responseDTO.otl.TimetableDTO
import org.sparcs.soap.app.networking.responseDTO.safeApiCall
import org.sparcs.soap.app.networking.retrofitAPI.otl.CreateTableRequest
import org.sparcs.soap.app.networking.retrofitAPI.otl.DeleteTableRequest
import org.sparcs.soap.app.networking.retrofitAPI.otl.OTLTimetableApi
import org.sparcs.soap.app.networking.retrofitAPI.otl.RenameTableRequest
import javax.inject.Inject

interface OTLTimetableRepositoryProtocol {
    /**
     * Applies [changes] all together or not at all, and returns the timetable the server
     * answered with, or `null` when the change went through but the answer couldn't be read.
     */
    suspend fun updateItems(timetableID: Int, changes: List<TimetableItemChange>): Timetable?
    suspend fun saveActivity(timetableID: Int, activityID: Int?, draft: ActivityDraft): Timetable? =
        updateItems(
            timetableID,
            listOf(if (activityID == null) TimetableItemChange.AddActivity(draft) else TimetableItemChange.UpdateActivity(activityID, draft)),
        )
    suspend fun deleteActivity(timetableID: Int, activityID: Int): Timetable? =
        updateItems(timetableID, listOf(TimetableItemChange.RemoveActivity(activityID)))

    suspend fun getTimetables(year: Int, semester: SemesterType): List<TimetableSummary>
    suspend fun getMyTimetable(year: Int, semester: SemesterType): Timetable
    suspend fun getTimetable(timetableID: Int): Timetable
    suspend fun createTable(year: Int, semester: SemesterType): TimetableCreation
    /** A new table copying [timetableID]'s lectures and activities, made by the server at once. */
    suspend fun copyTable(timetableID: Int, year: Int, semester: SemesterType): TimetableCreation
    suspend fun deleteTable(timetableID: Int)
    suspend fun renameTable(timetableID: Int, title: String)
    suspend fun addLecture(timetableID: Int, lectureID: Int): Timetable? =
        updateItems(timetableID, listOf(TimetableItemChange.AddLecture(lectureID)))
    suspend fun deleteLecture(timetableID: Int, lectureID: Int): Timetable? =
        updateItems(timetableID, listOf(TimetableItemChange.RemoveLecture(lectureID)))
    suspend fun getSemesters(): List<Semester>
    suspend fun getCurrentSemester(): Semester

    /** Which of a semester's timetables friends see. */
    suspend fun getSharing(year: Int, semester: SemesterType): TimetableSharing
    /** What friends see for a semester. */
    suspend fun getSharedTimetable(year: Int, semester: SemesterType): Timetable
    /** The semesters the user shares a timetable or enrolled lectures in, newest first. */
    suspend fun getSharedSemesters(): List<FriendTimetableTerm>
    /** The semesters the user has timetables in. */
    suspend fun getTimetableSemesters(): List<FriendTimetableTerm>
    /** Shares [timetableID] with every friend, or the enrolled lectures when it's `null`. */
    suspend fun setSharedTimetable(year: Int, semester: SemesterType, timetableID: Int?): Unit
}

class OTLTimetableRepository @Inject constructor(
    private val api: OTLTimetableApi,
    private val gson: Gson = Gson(),
) : OTLTimetableRepositoryProtocol {

    override suspend fun getTimetables(year: Int, semester: SemesterType): List<TimetableSummary> = safeApiCall(gson) {
        api.fetchTimeTables(year, semester.intValue)
    }.timetables.map { it.toModel() }

    override suspend fun getMyTimetable(year: Int, semester: SemesterType): Timetable = safeApiCall(gson) {
        api.fetchMyTimetable(year, semester.intValue)
    }.toModel(id = "$year-${semester.name}-myTable")

    override suspend fun getTimetable(timetableID: Int): Timetable = safeApiCall(gson) {
        api.fetchTimeTable(timetableID)
    }.toModel(id = timetableID.toString())

    override suspend fun updateItems(timetableID: Int, changes: List<TimetableItemChange>): Timetable? {
        val body = try {
            safeApiCall(gson) { api.updateItems(timetableID, TimetableItemsRequestDTO.of(changes)) }
        } catch (e: NetworkError.ServerError) {
            if (e.code == 409) throw ActivityConflictException()
            throw e
        }
        // The changes are applied by now, so an answer this client can't read is not a failure.
        return body.use { parseTable(it.string(), timetableID) }
    }

    private fun parseTable(json: String, timetableID: Int): Timetable? = try {
        gson.fromJson(json, TimetableDTO::class.java)
            // Gson leaves a missing list null despite the non-null type.
            ?.takeIf { @Suppress("SENSELESS_COMPARISON") (it.lectures != null) }
            ?.toModel(id = timetableID.toString())
    } catch (e: Exception) {
        null
    }

    override suspend fun createTable(year: Int, semester: SemesterType): TimetableCreation = safeApiCall(gson) {
        api.createTable(request = CreateTableRequest(year, semester.intValue))
    }

    override suspend fun copyTable(timetableID: Int, year: Int, semester: SemesterType): TimetableCreation =
        safeApiCall(gson) {
            api.createTable(CreateTableRequest(year, semester.intValue, lectureIds = null, sourceTimetableId = timetableID))
        }

    override suspend fun deleteTable(timetableID: Int) {
        safeApiCall(gson) { api.deleteTable(DeleteTableRequest(id = timetableID)) }
    }

    override suspend fun renameTable(timetableID: Int, title: String) {
        safeApiCall(gson) {
            api.renameTable(request = RenameTableRequest(timetableID, title))
        }
    }

    override suspend fun getSemesters(): List<Semester> = safeApiCall(gson) {
        api.fetchSemesters()
    }.semesters.map { it.toModel() }

    override suspend fun getCurrentSemester(): Semester = safeApiCall(gson) {
        api.fetchCurrentSemester()
    }.toModel()

    override suspend fun getSharing(year: Int, semester: SemesterType): TimetableSharing = safeApiCall(gson) {
        api.fetchSharing(year, semester.intValue)
    }.toModel()

    override suspend fun getSharedTimetable(year: Int, semester: SemesterType): Timetable = safeApiCall(gson) {
        api.fetchSharedTimetable(year, semester.intValue)
    }.toTimetable(id = "shared-$year-${semester.intValue}")

    override suspend fun getSharedSemesters(): List<FriendTimetableTerm> = safeApiCall(gson) {
        api.fetchSharedSemesters()
    }.toModel()

    override suspend fun getTimetableSemesters(): List<FriendTimetableTerm> = safeApiCall(gson) {
        api.fetchTablesBySemester()
    }.toModel()

    override suspend fun setSharedTimetable(year: Int, semester: SemesterType, timetableID: Int?) {
        // `null` is how the server is told to share the enrolled lectures, so it must be sent.
        val body = nullKeepingGson.toJson(SetSharedTimetableRequest(year, semester.intValue, timetableID))
            .toRequestBody("application/json".toMediaType())
        safeApiCall(gson) { api.setSharedTimetable(body) }.close()
    }

    private data class SetSharedTimetableRequest(val year: Int, val semester: Int, val timetableId: Int?)

    private companion object {
        val nullKeepingGson: Gson = GsonBuilder().serializeNulls().create()
    }
}
