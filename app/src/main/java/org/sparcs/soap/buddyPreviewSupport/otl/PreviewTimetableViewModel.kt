package org.sparcs.soap.buddyPreviewSupport.otl

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.domain.models.otl.ActivityDraft
import org.sparcs.soap.app.domain.models.otl.Lecture
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableSummary
import org.sparcs.soap.app.features.timetable.TimetableViewModelProtocol
import org.sparcs.soap.app.shared.mocks.otl.mock
import org.sparcs.soap.app.shared.mocks.otl.mockList

class PreviewTimetableViewModel(
    initialTimetable: Timetable? = Timetable.mock(),
    initialSemester: Semester? = Semester.mockList()[9],
) : TimetableViewModelProtocol {
    override suspend fun refreshActivityTable(timetableID: Int): Timetable = _selectedTimetable.value ?: Timetable.mock()
    override suspend fun saveActivity(timetableID: Int, activityID: Int?, draft: ActivityDraft): Timetable = refreshActivityTable(timetableID)
    override suspend fun deleteActivity(timetableID: Int, activityID: Int): Timetable = refreshActivityTable(timetableID)
    override val isLoading = MutableStateFlow(false)

    private val _semesters = MutableStateFlow(Semester.mockList())
    override val semesters: StateFlow<List<Semester>> = _semesters.asStateFlow()

    private val _selectedSemester = MutableStateFlow(initialSemester)
    override val selectedSemester: StateFlow<Semester?> = _selectedSemester.asStateFlow()

    private val _selectedTimetable = MutableStateFlow(initialTimetable)
    override val selectedTimetable: StateFlow<Timetable?> = _selectedTimetable.asStateFlow()

    private val _timetableList = MutableStateFlow(TimetableSummary.mockList())
    override val timetableList: StateFlow<List<TimetableSummary>> = _timetableList.asStateFlow()

    private val _selectedTimetableID = MutableStateFlow<Int?>(1)
    override val selectedTimetableID: StateFlow<Int?> = _selectedTimetableID.asStateFlow()

    private val _candidateLecture = MutableStateFlow<Lecture?>(null)
    override val candidateLecture: StateFlow<Lecture?> = _candidateLecture.asStateFlow()

    private val _isCandidateOverlapping = MutableStateFlow(false)
    override val isCandidateOverlapping: StateFlow<Boolean> = _isCandidateOverlapping.asStateFlow()
    
    private val _overlappingLectures = MutableStateFlow<List<Lecture>>(emptyList())
    override val overlappingLectures: StateFlow<List<Lecture>> = _overlappingLectures.asStateFlow()
    
    private val _isEditable = MutableStateFlow(true)
    override val isEditable: StateFlow<Boolean> = _isEditable.asStateFlow()

    private val _timetableName = MutableStateFlow("Academic Timetable")
    override val timetableName: StateFlow<String> = _timetableName.asStateFlow()

    private val _isDuplicatingTable = MutableStateFlow(false)
    override val isDuplicatingTable: StateFlow<Boolean> = _isDuplicatingTable.asStateFlow()

    override var alertState: AlertState? by mutableStateOf(null)
    override var isAlertPresented: Boolean by mutableStateOf(false)

    override fun setCandidateLecture(lecture: Lecture?) {
        _candidateLecture.value = lecture
    }

    override fun fetchData() {}
    override suspend fun selectPreviousSemester() {}
    override suspend fun selectNextSemester() {}

    override fun selectTimetable(id: Int) {
        _selectedTimetableID.value = id
    }

    override fun createTable() {}
    override fun duplicateTable() {}
    override fun deleteTable() {}
    override fun renameTable(title: String) {}

    override fun addLecture(lecture: Lecture) {
        val current = _selectedTimetable.value
        if (current != null) {
            _selectedTimetable.value = current.copy(lectures = current.lectures + lecture)
        }
    }

    override fun deleteLecture(lecture: Lecture) {
        val current = _selectedTimetable.value
        if (current != null) {
            _selectedTimetable.value = current.copy(lectures = current.lectures.filter { it.id != lecture.id })
        }
    }

    override fun removeOverlappingLectures(newLecture: Lecture) {}
}
