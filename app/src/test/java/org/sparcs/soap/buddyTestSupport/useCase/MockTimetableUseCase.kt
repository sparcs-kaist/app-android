package org.sparcs.soap.buddyTestSupport.useCase

import org.sparcs.soap.app.domain.models.otl.ActivityDraft
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.TableDuplication
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableCreation
import org.sparcs.soap.app.domain.models.otl.TimetableItemChange
import org.sparcs.soap.app.domain.models.otl.TimetableSummary
import org.sparcs.soap.app.domain.usecases.otl.TimetableUseCaseProtocol
import org.sparcs.soap.app.shared.mocks.otl.mock
import org.sparcs.soap.app.shared.mocks.otl.mockList

class MockTimetableUseCase : TimetableUseCaseProtocol {

    override suspend fun saveActivity(timetableID: Int, activityID: Int?, draft: ActivityDraft) = getTableResult.getOrThrow()
    override suspend fun deleteActivity(timetableID: Int, activityID: Int) = getTableResult.getOrThrow()

    var getSemestersResult: Result<List<Semester>> = Result.success(Semester.mockList())
    var getCurrentSemesterResult: Result<Semester> = Result.success(Semester.mockList().first())
    var getTimetableListResult: Result<List<TimetableSummary>> = Result.success(emptyList())
    var getTableResult: Result<Timetable> = Result.success(Timetable.mock())
    var getMyTableResult: Result<Timetable> = Result.success(Timetable.mock())
    var addLectureResult: Result<Unit> = Result.success(Unit)
    var deleteLectureResult: Result<Unit> = Result.success(Unit)
    /** The table every edit answers with. */
    var editedTable: Timetable = Timetable.mock()
    var deleteTableResult: Result<Unit> = Result.success(Unit)
    var renameTableResult: Result<Unit> = Result.success(Unit)

    var duplicateTableResult: Result<TableDuplication> = Result.success(TableDuplication(id = 99))

    var updateItemsResult: Result<Unit> = Result.success(Unit)
    val updatedItems = mutableListOf<List<TimetableItemChange>>()

    var deleteLectureCallCount = 0
    var duplicatedTitles = mutableListOf<String>()
    var duplicatedSources = mutableListOf<Int?>()

    override suspend fun getSemesters(): List<Semester> = getSemestersResult.getOrThrow()
    override suspend fun getCurrentSemester(): Semester = getCurrentSemesterResult.getOrThrow()
    override suspend fun getTimetableList(semester: Semester): List<TimetableSummary> =
        getTimetableListResult.getOrThrow()

    override suspend fun getTable(id: Int, forceRefresh: Boolean): Timetable =
        getTableResult.getOrThrow()

    override suspend fun getMyTable(semester: Semester, forceRefresh: Boolean): Timetable =
        getMyTableResult.getOrThrow()

    override suspend fun deleteTable(id: Int) {
        deleteTableResult.getOrThrow()
    }

    override suspend fun renameTable(id: Int, title: String) {
        renameTableResult.getOrThrow()
    }

    override suspend fun createTable(semester: Semester): TimetableCreation =
        error("MockTimetableUseCase.createTable not configured")

    override suspend fun duplicateTable(semester: Semester, sourceID: Int?, title: String): TableDuplication {
        duplicatedSources.add(sourceID)
        duplicatedTitles.add(title)
        return duplicateTableResult.getOrThrow()
    }

    override suspend fun addLecture(timetableID: Int, lectureID: Int): Timetable {
        addLectureResult.getOrThrow()
        return editedTable
    }

    override suspend fun deleteLecture(timetableID: Int, lectureID: Int): Timetable {
        deleteLectureCallCount += 1
        deleteLectureResult.getOrThrow()
        return editedTable
    }

    override suspend fun updateItems(timetableID: Int, changes: List<TimetableItemChange>): Timetable {
        updatedItems.add(changes)
        updateItemsResult.getOrThrow()
        return editedTable
    }
}
