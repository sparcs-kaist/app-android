package org.sparcs.soap.app.domain.models.otl

data class Friend(
    val id: Int,
    val name: String,
    val isFavorite: Boolean,
    /**
     * Whether the friend has a lecture or activity in progress right now;
     * `null` when the server can't tell (e.g. no semester is running).
     */
    val hasScheduleNow: Boolean?,
) {
    companion object
}
