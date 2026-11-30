package org.sparcs.soap.buddyPreviewSupport.friends

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.domain.models.otl.FriendTimetable
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableActivity
import org.sparcs.soap.app.features.friends.FriendTimetableViewModel
import org.sparcs.soap.app.features.friends.FriendTimetableViewModelProtocol
import org.sparcs.soap.app.shared.mocks.otl.mock

private val previewTerms = listOf(
    FriendTimetableTerm(2026, SemesterType.AUTUMN),
    FriendTimetableTerm(2026, SemesterType.SPRING),
)

class PreviewFriendTimetableViewModel(
    initialState: FriendTimetableViewModel.ViewState = FriendTimetableViewModel.ViewState.Loaded(
        FriendTimetable(
            term = previewTerms.first(),
            source = FriendTimetable.Source.Shared("Plan B"),
            timetable = Timetable.mock().copy(
                customBlocks = listOf(TimetableActivity(1, "Club", "N10", 0, 1140, 1260)),
            ),
        )
    ),
    terms: List<FriendTimetableTerm> = previewTerms,
    selectedTerm: FriendTimetableTerm? = terms.firstOrNull(),
    override val isInClass: Boolean? = true,
) : FriendTimetableViewModelProtocol {
    override val friendName: String = "Sujin Park"
    override val state: StateFlow<FriendTimetableViewModel.ViewState> = MutableStateFlow(initialState)
    override val terms: StateFlow<List<FriendTimetableTerm>> = MutableStateFlow(terms)
    override val selectedTerm: StateFlow<FriendTimetableTerm?> = MutableStateFlow(selectedTerm)
    override val isLoadingTimetable: StateFlow<Boolean> = MutableStateFlow(false)
    override val sharedLectureIDs: StateFlow<Set<Int>> = MutableStateFlow(
        (initialState as? FriendTimetableViewModel.ViewState.Loaded)?.timetable?.timetable?.lectures
            ?.take(2)?.mapTo(mutableSetOf()) { it.id }.orEmpty()
    )

    override val isFavorite: StateFlow<Boolean> = MutableStateFlow(true)
    override val alertState: StateFlow<AlertState?> = MutableStateFlow(null)

    override fun load() {}
    override fun toggleFavorite(onChanged: () -> Unit) {}
    override fun dismissAlert() {}
    override fun select(term: FriendTimetableTerm) {}
    override fun lectureOpened() {}
}
